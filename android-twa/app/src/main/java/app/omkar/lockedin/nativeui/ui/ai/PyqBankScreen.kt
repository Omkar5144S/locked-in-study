package app.omkar.lockedin.nativeui.ui.ai

import app.omkar.lockedin.nativeui.haptics.hapticClickable
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog
import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.R

import android.Manifest
import android.app.TimePickerDialog
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import app.omkar.lockedin.Application
import app.omkar.lockedin.nativeui.data.MistakeErrorClass
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.data.AttemptContext
import app.omkar.lockedin.nativeui.data.DailyPyqScheduler
import app.omkar.lockedin.nativeui.data.FormulaBankLogic
import app.omkar.lockedin.nativeui.data.HintLadderLogic
import app.omkar.lockedin.nativeui.data.PhotoQuestionFlow
import app.omkar.lockedin.nativeui.data.SingleQuestionDraft
import app.omkar.lockedin.nativeui.ocr.DocumentImportPipeline
import app.omkar.lockedin.nativeui.ocr.OcrResult
import app.omkar.lockedin.nativeui.data.SpeedAccuracyDotLogic
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.data.WhyWrongLogic
import app.omkar.lockedin.nativeui.data.PyqAttemptStat
import app.omkar.lockedin.nativeui.data.PyqBankLogic
import app.omkar.lockedin.nativeui.data.PyqBankStore
import app.omkar.lockedin.nativeui.data.PyqQuestion
import app.omkar.lockedin.nativeui.data.PyqWrongCardSeeder
import app.omkar.lockedin.nativeui.data.PyqChapterAccuracy
import app.omkar.lockedin.nativeui.data.chapterAccuracyWithRepoFallback
import app.omkar.lockedin.nativeui.data.RevisionDeck
import app.omkar.lockedin.nativeui.ui.theme.AmberDim
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.EmeraldDim
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalSpacing
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

private enum class PyqMode(val label: String) {
    SMART_10("Smart 10"),
    BROWSE("Browse"),
    PRACTICE("Practice"),
    TIMED("Timed"),
    CHALLENGE("Challenge"),
    ANALYTICS("Analytics")
}

private enum class BrowseStep { SUBJECTS, CHAPTERS, QUESTIONS }

@Composable
fun PyqBankScreen(
    modifier: Modifier = Modifier,
    openDailyTrigger: Int = 0,
    initialSubject: String? = null,
    initialChapter: String? = null,
    initialQuestionId: String? = null,
    onInitialQuestionHandled: () -> Unit = {},
    initialShareImageUri: String? = null,
    onInitialShareImageHandled: () -> Unit = {},
    initialSharePdfUri: String? = null,
    onInitialSharePdfHandled: () -> Unit = {},
    onLaunchCbtArena: (subject: String?, chapter: String?) -> Unit = { _, _ -> },
    onLaunchRevisionDeck: (RevisionDeck) -> Unit = {}
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    var questions by remember(context) { mutableStateOf<List<PyqQuestion>>(emptyList()) }
    var stats by remember(context) { mutableStateOf<Map<String, PyqAttemptStat>>(emptyMap()) }
    var roomAccuracies by remember(context) { mutableStateOf<List<PyqChapterAccuracy>>(emptyList()) }
    var bookmarks by remember(context) { mutableStateOf<Set<String>>(emptySet()) }
    var dailyStreak by remember(context) { mutableIntStateOf(0) }
    var dailyAnsweredToday by remember(context) { mutableStateOf(false) }
    var reminderEnabled by remember(context) { mutableStateOf(false) }
    var reminderHour by remember(context) { mutableIntStateOf(8) }
    var reminderMinute by remember(context) { mutableIntStateOf(0) }
    var roomChapterTimes by remember(context) { mutableStateOf<List<Pair<Pair<String, String>, Long>>>(emptyList()) }
    val appContainer = remember(context) {
        (context.applicationContext as? Application)?.getContainer()
    }

    LaunchedEffect(Unit) {
        val local = withContext(Dispatchers.IO) {
            listOf(
                runCatching { PyqBankStore.loadBundled(context) }.getOrDefault(emptyList()),
                PyqBankStore.getStats(context),
                PyqBankStore.getBookmarks(context),
                PyqBankStore.getDailyStreak(context),
                PyqBankStore.isDailyAnsweredToday(context),
                PyqBankStore.isDailyReminderEnabled(context),
                PyqBankStore.getDailyReminderHour(context),
                PyqBankStore.getDailyReminderMinute(context)
            )
        }
        @Suppress("UNCHECKED_CAST")
        questions = local[0] as List<PyqQuestion>
        @Suppress("UNCHECKED_CAST")
        stats = local[1] as Map<String, PyqAttemptStat>
        @Suppress("UNCHECKED_CAST")
        bookmarks = local[2] as Set<String>
        dailyStreak = local[3] as Int
        dailyAnsweredToday = local[4] as Boolean
        reminderEnabled = local[5] as Boolean
        reminderHour = local[6] as Int
        reminderMinute = local[7] as Int

        PyqBankStore.syncCustomFromFirestore(context)
        val refreshed = withContext(Dispatchers.IO) {
            runCatching { PyqBankStore.loadBundled(context) }.getOrDefault(questions)
        }
        questions = refreshed
    }
    LaunchedEffect(questions, stats) {
        roomAccuracies = withContext(Dispatchers.IO) { chapterAccuracyWithRepoFallback(context, questions) }
        roomChapterTimes = withContext(Dispatchers.IO) {
            runCatching {
                appContainer?.pyqAttemptRepository?.getAll().orEmpty().map { attempt ->
                    (attempt.subject to attempt.chapter) to attempt.timeMs
                }
            }.getOrDefault(emptyList())
        }
    }

    val dayOfYear = remember { Calendar.getInstance().get(Calendar.DAY_OF_YEAR) }
    val dailyQuestion = remember(questions, dayOfYear) {
        PyqBankLogic.dailyQuestion(questions, dayOfYear)
    }

    var mode by remember { mutableStateOf(PyqMode.SMART_10) }
    var showPyqImporter by remember { mutableStateOf(false) }

    // Browse + Smart Search state
    var browseStep by remember { mutableStateOf(BrowseStep.SUBJECTS) }
    var selectedSubject by remember(initialSubject) { mutableStateOf(initialSubject.orEmpty()) }
    var selectedChapter by remember(initialChapter) { mutableStateOf(initialChapter.orEmpty()) }
    var searchQuery by remember { mutableStateOf("") }
    var difficultyFilter by remember { mutableStateOf("All") }
    var examFilter by remember { mutableStateOf("All") }
    var trapTagFilter by remember { mutableStateOf("All") }
    var bookmarkedOnly by remember { mutableStateOf(false) }

    LaunchedEffect(initialSubject, initialChapter) {
        if (!initialChapter.isNullOrBlank()) {
            selectedSubject = initialSubject.orEmpty()
            selectedChapter = initialChapter
            browseStep = BrowseStep.QUESTIONS
            mode = PyqMode.BROWSE
        } else if (!initialSubject.isNullOrBlank()) {
            selectedSubject = initialSubject
            browseStep = BrowseStep.CHAPTERS
            mode = PyqMode.BROWSE
        }
    }

    // Practice state
    var practiceQueue by remember(questions) { mutableStateOf(questions) }
    var practiceIndex by remember { mutableIntStateOf(0) }
    var practiceStreak by remember { mutableIntStateOf(0) }
    var selectedOpt by remember { mutableStateOf<Int?>(null) }
    var showSolution by remember { mutableStateOf(false) }

    LaunchedEffect(initialQuestionId, questions) {
        val targetId = initialQuestionId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        if (questions.isEmpty()) return@LaunchedEffect
        val matchIdx = questions.indexOfFirst { it.id == targetId }
        if (matchIdx >= 0) {
            val match = questions[matchIdx]
            selectedSubject = match.subject
            selectedChapter = match.chapter
            val sameChapter = questions.filter { it.subject == match.subject && it.chapter == match.chapter }
                .ifEmpty { questions }
            practiceQueue = sameChapter
            practiceIndex = sameChapter.indexOfFirst { it.id == targetId }.coerceAtLeast(0)
            selectedOpt = null
            showSolution = false
            mode = PyqMode.PRACTICE
        }
        onInitialQuestionHandled()
    }
    // Phase 2: per-question timing (in-memory only, no visible timer).
    // null => elapsed not measured (e.g. process death); recorded as timeMs = -1.
    var practiceQuestionShownAtMs by remember { mutableStateOf<Long?>(null) }
    // Milestone C9/C10/C13 state.
    var practiceAnswerTimeMs by remember { mutableStateOf<Long?>(null) }
    var practiceTaggedClass by remember { mutableStateOf<MistakeErrorClass?>(null) }
    var practiceAttemptJob by remember { mutableStateOf<Job?>(null) }
    val practiceScope = rememberCoroutineScope()
    val hintCache = remember { mutableStateMapOf<String, String>() }
    var hasByokKey by remember { mutableStateOf(false) }

    // Q3: Photo -> OCR -> PyqAutoClassifier -> editable confirm -> custom_pyq_json
    var pendingPhotoFile by remember { mutableStateOf<java.io.File?>(null) }
    var photoOcrLoading by remember { mutableStateOf(false) }
    var photoOcrError by remember { mutableStateOf<String?>(null) }
    var photoDraft by remember { mutableStateOf<SingleQuestionDraft?>(null) }
    var showCameraRationale by remember { mutableStateOf(false) }
    var pendingPdfShareUri by remember { mutableStateOf<String?>(null) }

    // T4: Open DocumentImportSheet directly with the shared PDF URI.
    LaunchedEffect(initialSharePdfUri) {
        val uri = initialSharePdfUri
        if (!uri.isNullOrBlank()) {
            pendingPdfShareUri = uri
            showPyqImporter = true
        }
    }

    // T4: Run OCR on the shared image URI and open PhotoQuestionFlow's draft dialog.
    LaunchedEffect(initialShareImageUri) {
        val uri = initialShareImageUri
        if (uri.isNullOrBlank()) return@LaunchedEffect
        photoOcrLoading = true
        photoOcrError = null
        practiceScope.launch {
            val ocr = withContext(Dispatchers.IO) {
                runCatching {
                    val file = DocumentImportPipeline.processImageForOcr(context, uri) ?: return@runCatching null
                    DocumentImportPipeline.runMlKitOcr(context, file)
                }.getOrNull()
            }
            photoOcrLoading = false
            when (ocr) {
                is OcrResult.Success -> {
                    photoDraft = PhotoQuestionFlow.draftFromOcrText(
                        rawText = ocr.normalizedText,
                        examLabel = StudyHistoryStore.getExamLabel(context).ifBlank { "JEE Main" }
                    )
                }
                else -> photoOcrError = "Couldn't read the question — try again"
            }
            onInitialShareImageHandled()
        }
    }

    val takePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingPhotoFile ?: return@rememberLauncherForActivityResult
        if (!success || !file.exists() || file.length() == 0L) {
            runCatching { file.delete() }
            pendingPhotoFile = null
            return@rememberLauncherForActivityResult
        }
        photoOcrLoading = true
        photoOcrError = null
        practiceScope.launch {
            val ocr = try {
                withContext(Dispatchers.IO) {
                    DocumentImportPipeline.runMlKitOcr(context, file)
                }
            } finally {
                runCatching { file.delete() }
                pendingPhotoFile = null
            }
            photoOcrLoading = false
            when (ocr) {
                is OcrResult.Success -> {
                    photoDraft = PhotoQuestionFlow.draftFromOcrText(
                        rawText = ocr.normalizedText,
                        examLabel = StudyHistoryStore.getExamLabel(context).ifBlank { "JEE Main" }
                    )
                }
                OcrResult.Empty, is OcrResult.Unavailable -> {
                    photoOcrError = "Couldn't read the question — try again"
                }
            }
        }
    }

    fun launchPhotoCamera() {
        runCatching {
            val (file, uri) = DocumentImportPipeline.createCameraCaptureUri(context)
            pendingPhotoFile = file
            takePhotoLauncher.launch(uri)
        }.onFailure {
            photoOcrError = "Couldn't open camera — try again"
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchPhotoCamera()
        } else {
            showCameraRationale = true
        }
    }

    fun onSnapQuestionClick() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            launchPhotoCamera()
        } else {
            cameraPermLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(mode, practiceIndex, practiceQueue) {
        practiceQuestionShownAtMs = if (mode == PyqMode.PRACTICE) {
            System.currentTimeMillis()
        } else {
            null
        }
        practiceAnswerTimeMs = null
        practiceTaggedClass = null
        practiceAttemptJob = null
        hasByokKey = withContext(Dispatchers.IO) {
            runCatching { appContainer?.aiKeyStore?.hasAnyKey() == true }.getOrDefault(false)
        }
    }

    // Notification permission launcher for Android 13+
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            reminderEnabled = true
            PyqBankStore.setDailyReminderEnabled(context, true)
            DailyPyqScheduler.scheduleDaily(context, reminderHour, reminderMinute)
        }
    }

    val openDailyPractice: () -> Unit = {
        dailyQuestion?.let { dq ->
            practiceQueue = listOf(dq) + questions.filterNot { it.id == dq.id }
            practiceIndex = 0
            selectedOpt = null
            showSolution = false
            mode = PyqMode.PRACTICE
        }
    }

    LaunchedEffect(openDailyTrigger) {
        if (openDailyTrigger > 0 && dailyQuestion != null) {
            openDailyPractice()
        }
    }

    val openTimePicker: () -> Unit = {
        TimePickerDialog(
            context,
            { _, hour, minute ->
                reminderHour = hour
                reminderMinute = minute
                PyqBankStore.setDailyReminderTime(context, hour, minute)
                if (reminderEnabled) {
                    DailyPyqScheduler.scheduleDaily(context, hour, minute)
                }
            },
            reminderHour,
            reminderMinute,
            false
        ).show()
    }

    val toggleReminder: () -> Unit = {
        if (reminderEnabled) {
            reminderEnabled = false
            PyqBankStore.setDailyReminderEnabled(context, false)
            DailyPyqScheduler.cancelDaily(context)
        } else {
            val needsPerm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (needsPerm) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                reminderEnabled = true
                PyqBankStore.setDailyReminderEnabled(context, true)
                DailyPyqScheduler.scheduleDaily(context, reminderHour, reminderMinute)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Daily Question Banner
        DailyQuestionBanner(
            dailyQuestion = dailyQuestion,
            dailyStreak = dailyStreak,
            answeredToday = dailyAnsweredToday,
            reminderEnabled = reminderEnabled,
            reminderTimeLabel = String.format(Locale.US, "%02d:%02d", reminderHour, reminderMinute),
            onSolveDaily = openDailyPractice,
            onToggleReminder = toggleReminder,
            onPickTime = openTimePicker
        )

        // Mode Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(spacing.s)
        ) {
            PyqMode.entries.forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { mode = m },
                    label = { Text(m.label) }
                )
            }
            FilterChip(
                selected = showPyqImporter,
                onClick = { showPyqImporter = true },
                label = { Text("Import PYQ", maxLines = 1, softWrap = false) }
            )
            FilterChip(
                selected = false,
                onClick = {
                    onLaunchCbtArena(
                        selectedSubject.ifBlank { null },
                        selectedChapter.ifBlank { null }
                    )
                },
                label = { Text("CBT Arena", maxLines = 1, softWrap = false) }
            )
            IconButton(onClick = { onSnapQuestionClick() }) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = "Snap question",
                    tint = TextPrimary
                )
            }
        }

        when (mode) {
            PyqMode.SMART_10 -> SmartTenPyqView(
                questions = questions,
                stats = stats,
                roomAccuracies = roomAccuracies,
                bookmarks = bookmarks,
                dayOfYear = dayOfYear,
                onToggleBookmark = { qId -> bookmarks = PyqBankStore.toggleBookmark(context, qId) },
                onStartSmartDrill = { smartList ->
                    if (smartList.isNotEmpty()) {
                        practiceQueue = smartList
                        practiceIndex = 0
                        selectedOpt = null
                        showSolution = false
                        mode = PyqMode.PRACTICE
                    }
                },
                onOpenQuestion = { q, smartList ->
                    val idx = smartList.indexOfFirst { it.id == q.id }.coerceAtLeast(0)
                    practiceQueue = smartList
                    practiceIndex = idx
                    selectedOpt = null
                    showSolution = false
                    mode = PyqMode.PRACTICE
                },
                onLaunchCbtDrill = {
                    onLaunchCbtArena(null, null)
                },
                modifier = Modifier.weight(1f)
            )

            PyqMode.BROWSE -> BrowsePyqView(
                questions = questions,
                stats = stats,
                bookmarks = bookmarks,
                step = browseStep,
                selectedSubject = selectedSubject,
                selectedChapter = selectedChapter,
                searchQuery = searchQuery,
                difficultyFilter = difficultyFilter,
                examFilter = examFilter,
                trapTagFilter = trapTagFilter,
                bookmarkedOnly = bookmarkedOnly,
                onSearchQueryChange = { searchQuery = it },
                onDifficultyChange = { difficultyFilter = it },
                onExamChange = { examFilter = it },
                onTrapTagChange = { trapTagFilter = it },
                onToggleBookmarkedOnly = { bookmarkedOnly = !bookmarkedOnly },
                onToggleBookmark = { qId -> bookmarks = PyqBankStore.toggleBookmark(context, qId) },
                onSelectSubject = { subj ->
                    selectedSubject = subj
                    browseStep = BrowseStep.CHAPTERS
                },
                onSelectChapter = { chap ->
                    selectedChapter = chap
                    browseStep = BrowseStep.QUESTIONS
                },
                onBack = {
                    when (browseStep) {
                        BrowseStep.QUESTIONS -> {
                            selectedChapter = ""
                            browseStep = BrowseStep.CHAPTERS
                        }
                        BrowseStep.CHAPTERS -> {
                            selectedSubject = ""
                            browseStep = BrowseStep.SUBJECTS
                        }
                        BrowseStep.SUBJECTS -> Unit
                    }
                },
                onOpenQuestion = { q, chapterList ->
                    val idx = chapterList.indexOfFirst { it.id == q.id }.coerceAtLeast(0)
                    practiceQueue = chapterList
                    practiceIndex = idx
                    selectedOpt = null
                    showSolution = false
                    mode = PyqMode.PRACTICE
                },
                modifier = Modifier.weight(1f)
            )

            PyqMode.PRACTICE -> PracticePyqView(
                queue = practiceQueue,
                index = practiceIndex,
                streak = practiceStreak,
                selectedOption = selectedOpt,
                showSolution = showSolution,
                isBookmarked = practiceQueue.getOrNull(practiceIndex)?.id in bookmarks,
                onToggleBookmark = {
                    practiceQueue.getOrNull(practiceIndex)?.let { q ->
                        bookmarks = PyqBankStore.toggleBookmark(context, q.id)
                    }
                },
                isDailyQuestion = practiceQueue.getOrNull(practiceIndex)?.id == dailyQuestion?.id,
                answerTimeMs = practiceAnswerTimeMs,
                taggedErrorClass = practiceTaggedClass,
                hasByokKey = hasByokKey,
                hintCache = hintCache,
                onTagWrong = { chip ->
                    val q = practiceQueue.getOrNull(practiceIndex)
                    if (q != null) {
                        practiceTaggedClass = chip
                        val attemptJob = practiceAttemptJob
                        practiceScope.launch {
                            attemptJob?.join()
                            withContext(Dispatchers.IO) {
                                val targets = WhyWrongLogic.targetsFor(chip)
                                val appCtx = context.applicationContext
                                runCatching {
                                    appContainer?.pyqAttemptRepository?.updateLatestWrongErrorClass(
                                        q.id,
                                        targets.roomErrorClass
                                    )
                                }
                                runCatching {
                                    StudyHistoryStore.updateLatestMistakeErrorClass(
                                        appCtx,
                                        q.subject,
                                        targets.flaggedErrorClass
                                    )
                                }
                                // Milestone D3: bank the formula for FORGOT_FORMULA tags.
                                runCatching {
                                    FormulaBankLogic.draftFor(q, chip, System.currentTimeMillis())
                                        ?.let { draft ->
                                            appContainer?.formulaBankRepository?.addIfMissing(draft)
                                        }
                                }
                            }
                        }
                    }
                },
                onSelectOption = { optIdx ->
                    if (selectedOpt != null) return@PracticePyqView
                    val q = practiceQueue.getOrNull(practiceIndex) ?: return@PracticePyqView
                    val shownAt = practiceQuestionShownAtMs
                    val timeMs = if (shownAt != null) {
                        (System.currentTimeMillis() - shownAt).coerceAtLeast(0L)
                    } else {
                        -1L
                    }
                    selectedOpt = optIdx
                    practiceAnswerTimeMs = timeMs
                    practiceTaggedClass = null
                    val isCorrect = optIdx == q.ans
                    val isDaily = q.id == dailyQuestion?.id
                    practiceQuestionShownAtMs = null
                    practiceStreak = if (isCorrect) practiceStreak + 1 else 0
                    if (isDaily) dailyAnsweredToday = true
                    val appCtx = context.applicationContext
                    practiceAttemptJob = CoroutineScope(Dispatchers.IO).launch {
                        val correct = PyqBankStore.recordAttempt(appCtx, q, optIdx)
                        val updatedStats = PyqBankStore.getStats(appCtx)
                        val updatedDailyStreak = if (isDaily) PyqBankStore.recordDailyAnswered(appCtx) else null
                        withContext(Dispatchers.Main) {
                            stats = updatedStats
                            if (updatedDailyStreak != null) dailyStreak = updatedDailyStreak
                        }
                        recordPyqAttemptToRoom(
                            context = appCtx,
                            question = q,
                            correct = correct,
                            timeMs = timeMs,
                            errorClass = if (correct) null else MistakeErrorClass.CONCEPT.name,
                            sourceScreen = if (isDaily) "DailySet" else "PracticeMode"
                        )
                        // v3.5.45 G1: Record 16-bit distractor failureModeMask outcome into Mistake DNA.
                        runCatching {
                            val dnaDao = appContainer?.database?.mistakeDnaDao() ?: return@runCatching
                            app.omkar.lockedin.nativeui.mistake.MistakeDnaPipeline.recordMcqOutcome(
                                dao = dnaDao,
                                questionId = q.id,
                                conceptId = q.chapter,
                                stemText = q.q,
                                selectedOptionIndex = optIdx,
                                correctOptionIndex = q.ans,
                                distractorFailureMasks = q.distractorMasks,
                                expectedTrapMask = q.expectedTrapMask
                            )
                        }
                    }
                },
                onToggleSolution = { showSolution = !showSolution },
                onNext = {
                    if (practiceQueue.isNotEmpty()) {
                        practiceIndex = (practiceIndex + 1) % practiceQueue.size
                        selectedOpt = null
                        showSolution = false
                    }
                },
                onPrev = {
                    if (practiceQueue.isNotEmpty()) {
                        practiceIndex = if (practiceIndex > 0) practiceIndex - 1 else practiceQueue.lastIndex
                        selectedOpt = null
                        showSolution = false
                    }
                },
                modifier = Modifier.weight(1f)
            )

            PyqMode.TIMED -> TimedPyqView(
                allQuestions = questions,
                onFinished = {
                    stats = PyqBankStore.getStats(context)
                },
                modifier = Modifier.weight(1f)
            )

            PyqMode.CHALLENGE -> ChallengePyqView(
                questions = questions,
                modifier = Modifier.weight(1f)
            )

            PyqMode.ANALYTICS -> PyqAnalyticsView(
                questions = questions,
                stats = stats,
                roomAccuracies = roomAccuracies,
                roomChapterTimes = roomChapterTimes,
                onReviseChapters = { weakChapters ->
                    val deck = PyqBankLogic.buildRevisionDeckForChapters(questions, weakChapters)
                    onLaunchRevisionDeck(deck)
                },
                modifier = Modifier.weight(1f)
            )
        }

        if (showPyqImporter) {
            app.omkar.lockedin.nativeui.ocr.DocumentImportSheet(
                purpose = app.omkar.lockedin.nativeui.ocr.DocumentImportPurpose.PYQ_BANK,
                defaultSubject = selectedSubject.ifBlank { "Physics" },
                onDismiss = {
                    showPyqImporter = false
                    pendingPdfShareUri = null
                    onInitialSharePdfHandled()
                },
                onPyqCommitted = {
                    questions = runCatching { PyqBankStore.loadBundled(context) }.getOrDefault(questions)
                },
                initialShareUri = pendingPdfShareUri,
                initialShareIsPdf = !pendingPdfShareUri.isNullOrBlank()
            )
        }

        if (showCameraRationale) {
            GlassAlertDialog(
                onDismissRequest = { showCameraRationale = false },
                title = { Text("Camera permission needed") },
                text = { Text("Allow camera access to snap a question and scan it with OCR.") },
                confirmButton = {
                    Button(onClick = {
                        showCameraRationale = false
                        cameraPermLauncher.launch(Manifest.permission.CAMERA)
                    }) { Text("Allow") }
                },
                dismissButton = {
                    TextButton(onClick = { showCameraRationale = false }) { Text("Cancel") }
                }
            )
        }

        if (photoOcrLoading) {
            GlassAlertDialog(
                onDismissRequest = {},
                title = { Text("Reading question…") },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.m)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text("Running on-device OCR")
                    }
                },
                confirmButton = {}
            )
        }

        photoOcrError?.let { msg ->
            GlassAlertDialog(
                onDismissRequest = { photoOcrError = null },
                title = { Text("OCR Failed") },
                text = { Text(msg) },
                confirmButton = {
                    Button(onClick = {
                        photoOcrError = null
                        onSnapQuestionClick()
                    }) { Text("Retry") }
                },
                dismissButton = {
                    TextButton(onClick = { photoOcrError = null }) { Text("Close") }
                }
            )
        }

        photoDraft?.let { initialDraft ->
            PhotoQuestionConfirmDialog(
                initialDraft = initialDraft,
                onDismiss = { photoDraft = null },
                onConfirm = { edited ->
                    photoDraft = null
                    practiceScope.launch {
                        val updated = withContext(Dispatchers.IO) {
                            val prefs = context.getSharedPreferences("pyq_bank_prefs", Context.MODE_PRIVATE)
                            val existing = prefs.getString(PhotoQuestionFlow.PREF_KEY_CUSTOM_PYQ, "[]").orEmpty()
                            val nextJson = PhotoQuestionFlow.appendToCustomPyqJson(existing, edited)
                            prefs.edit().putString(PhotoQuestionFlow.PREF_KEY_CUSTOM_PYQ, nextJson).apply()
                            runCatching { PyqBankStore.loadBundled(context) }.getOrDefault(questions)
                        }
                        questions = updated
                        Toast.makeText(context, "Question added", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }
    }
}

@Composable
private fun PhotoQuestionConfirmDialog(
    initialDraft: SingleQuestionDraft,
    onDismiss: () -> Unit,
    onConfirm: (SingleQuestionDraft) -> Unit
) {
    var question by remember(initialDraft.id) { mutableStateOf(initialDraft.question) }
    var optA by remember(initialDraft.id) { mutableStateOf(initialDraft.options.getOrElse(0) { "" }) }
    var optB by remember(initialDraft.id) { mutableStateOf(initialDraft.options.getOrElse(1) { "" }) }
    var optC by remember(initialDraft.id) { mutableStateOf(initialDraft.options.getOrElse(2) { "" }) }
    var optD by remember(initialDraft.id) { mutableStateOf(initialDraft.options.getOrElse(3) { "" }) }
    var correctIdx by remember(initialDraft.id) { mutableIntStateOf(initialDraft.correctIndex.coerceIn(0, 3)) }
    var subject by remember(initialDraft.id) { mutableStateOf(initialDraft.subject) }
    var chapter by remember(initialDraft.id) { mutableStateOf(initialDraft.chapter) }
    var difficulty by remember(initialDraft.id) { mutableStateOf(initialDraft.difficulty) }
    val labels = listOf("A", "B", "C", "D")

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Confirm snapped question") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Question") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = optA, onValueChange = { optA = it }, label = { Text("Option A") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = optB, onValueChange = { optB = it }, label = { Text("Option B") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = optC, onValueChange = { optC = it }, label = { Text("Option C") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = optD, onValueChange = { optD = it }, label = { Text("Option D") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Answer:", style = MaterialTheme.typography.labelMedium)
                    labels.forEachIndexed { idx, lbl ->
                        FilterChip(
                            selected = correctIdx == idx,
                            onClick = { correctIdx = idx },
                            label = { Text(lbl) }
                        )
                    }
                }
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = chapter, onValueChange = { chapter = it }, label = { Text("Chapter") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = difficulty, onValueChange = { difficulty = it }, label = { Text("Difficulty") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                enabled = question.isNotBlank(),
                onClick = {
                    onConfirm(
                        initialDraft.copy(
                            question = question.trim(),
                            options = listOf(optA, optB, optC, optD),
                            correctIndex = correctIdx,
                            subject = subject.trim(),
                            chapter = chapter.trim(),
                            difficulty = difficulty.trim()
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun DailyQuestionBanner(
    dailyQuestion: PyqQuestion?,
    dailyStreak: Int,
    answeredToday: Boolean,
    reminderEnabled: Boolean,
    reminderTimeLabel: String,
    onSolveDaily: () -> Unit,
    onToggleReminder: () -> Unit,
    onPickTime: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = LocalLockedInPalette.current.surface1,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (answeredToday) EmeraldFocus.copy(alpha = 0.5f) else LocalLockedInPalette.current.primary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Today's PYQ",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = LocalLockedInPalette.current.primaryBright,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(AmberDim.copy(alpha = 0.45f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AmberStreak, modifier = Modifier.size(14.dp)) // decorative
                    Spacer(Modifier.width(4.dp))
                    Text("Daily PYQ · ${dailyStreak}d", style = MaterialTheme.typography.labelSmall, color = AmberStreak, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = onToggleReminder, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Rounded.Notifications,
                        contentDescription = "Toggle daily reminder",
                        tint = if (reminderEnabled) EmeraldFocus else TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    reminderTimeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (reminderEnabled) TextPrimary else TextMuted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(SlateElevated)
                        .clickable(onClick = onPickTime)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            if (dailyQuestion != null) {
                Text(
                    "${dailyQuestion.subject} • ${dailyQuestion.chapter} (${dailyQuestion.difficulty})",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (answeredToday) "Completed today" else "Tap to keep your daily streak",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (answeredToday) EmeraldFocus else TextMuted
                    )
                    Button(
                        onClick = onSolveDaily,
                        colors = ButtonDefaults.buttonColors(containerColor = if (answeredToday) SlateElevated else LocalLockedInPalette.current.primary),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp)) // decorative
                        Spacer(Modifier.width(4.dp))
                        Text(if (answeredToday) "Review" else "Solve Now", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartTenPyqView(
    questions: List<PyqQuestion>,
    stats: Map<String, PyqAttemptStat>,
    roomAccuracies: List<PyqChapterAccuracy>,
    bookmarks: Set<String>,
    dayOfYear: Int,
    onToggleBookmark: (String) -> Unit,
    onStartSmartDrill: (List<PyqQuestion>) -> Unit,
    onOpenQuestion: (PyqQuestion, List<PyqQuestion>) -> Unit,
    onLaunchCbtDrill: () -> Unit,
    modifier: Modifier = Modifier
) {
    val smartSet = remember(questions, stats, dayOfYear) {
        PyqBankLogic.dailyAdaptiveWeakSet(questions, stats, count = 10, dayOfYear = dayOfYear)
    }
    val weakCount = remember(questions, stats) {
        PyqBankLogic.weakestChapters(roomAccuracies, limit = 3).size
    }
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "smart_10_hero") {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = LocalLockedInPalette.current.surface1,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, LocalLockedInPalette.current.primary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Adaptive Daily 10Q Smart Set",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = if (weakCount > 0) {
                            "Prioritized from your weakest chapters & unattempted PYQs (offline)."
                        } else {
                            "Balanced 10Q starter set across Physics, Chemistry & Maths (offline)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        app.omkar.lockedin.nativeui.ui.theme.PremiumGradientButton(
                            text = "Start 10Q Set",
                            onClick = { onStartSmartDrill(smartSet) },
                            enabled = smartSet.isNotEmpty(),
                            topColor = LocalLockedInPalette.current.primary,
                            bottomColor = LocalLockedInPalette.current.primary.copy(alpha = 0.8f),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = onLaunchCbtDrill) {
                            Text("CBT Drill")
                        }
                    }
                }
            }
        }
        items(smartSet, key = { "smart_${it.id}" }) { item ->
            val isBookmarked = item.id in bookmarks
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = LocalLockedInPalette.current.surface1,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SlateBorder, RoundedCornerShape(12.dp))
                    .hapticClickable { onOpenQuestion(item, smartSet) }
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "${item.subject} • ${item.chapter} • ${item.difficulty.uppercase(Locale.ROOT)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalLockedInPalette.current.primaryBright
                        )
                        InlineMarkdownLatexText(text = item.q)
                        if (item.tags.isNotEmpty()) {
                            Text(
                                text = item.tags.take(3).joinToString(" · ") { "#$it" },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                    }
                    IconButton(onClick = { onToggleBookmark(item.id) }) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmark,
                            contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark question",
                            tint = if (isBookmarked) AmberStreak else TextMuted.copy(alpha = 0.4f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowsePyqView(
    questions: List<PyqQuestion>,
    stats: Map<String, PyqAttemptStat>,
    bookmarks: Set<String>,
    step: BrowseStep,
    selectedSubject: String,
    selectedChapter: String,
    searchQuery: String,
    difficultyFilter: String,
    examFilter: String,
    trapTagFilter: String,
    bookmarkedOnly: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onDifficultyChange: (String) -> Unit,
    onExamChange: (String) -> Unit,
    onTrapTagChange: (String) -> Unit,
    onToggleBookmarkedOnly: () -> Unit,
    onToggleBookmark: (String) -> Unit,
    onSelectSubject: (String) -> Unit,
    onSelectChapter: (String) -> Unit,
    onBack: () -> Unit,
    onOpenQuestion: (PyqQuestion, List<PyqQuestion>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    val classConfig = remember(context) {
        app.omkar.lockedin.nativeui.data.ClassLevelFilter.readConfig(context)
    }
    val scopedQuestions = remember(questions, classConfig) {
        app.omkar.lockedin.nativeui.data.ClassLevelFilter.filterQuestions(questions, classConfig)
    }
    val hasActiveFilter = searchQuery.isNotBlank() || difficultyFilter != "All" ||
        examFilter != "All" || trapTagFilter != "All" || bookmarkedOnly
    val exams = remember(scopedQuestions) { listOf("All") + PyqBankLogic.extractExams(scopedQuestions) }
    val trapTags = remember(scopedQuestions) { listOf("All") + PyqBankLogic.extractTrapTags(scopedQuestions, limit = 12) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            singleLine = true,
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextMuted) }, // decorative
            placeholder = { Text("Search PYQs, chapters, traps, tags...", style = MaterialTheme.typography.bodySmall) },
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = bookmarkedOnly,
                onClick = onToggleBookmarkedOnly,
                label = { Text("Bookmarks (${bookmarks.size})", style = MaterialTheme.typography.labelSmall) }
            )
            listOf("All", "easy", "medium", "hard").forEach { diff ->
                FilterChip(
                    selected = difficultyFilter == diff,
                    onClick = { onDifficultyChange(diff) },
                    label = { Text(diff.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall) }
                )
            }
            exams.forEach { ex ->
                if (ex != "All") {
                    FilterChip(
                        selected = examFilter == ex,
                        onClick = { onExamChange(if (examFilter == ex) "All" else ex) },
                        label = { Text(ex, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            trapTags.forEach { tag ->
                if (tag != "All") {
                    FilterChip(
                        selected = trapTagFilter == tag,
                        onClick = { onTrapTagChange(if (trapTagFilter == tag) "All" else tag) },
                        label = { Text("#$tag", style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        if (hasActiveFilter) {
            val filtered = remember(
                scopedQuestions, bookmarks, searchQuery, selectedSubject, selectedChapter,
                difficultyFilter, examFilter, trapTagFilter, bookmarkedOnly
            ) {
                PyqBankLogic.filterQuestions(
                    questions = scopedQuestions,
                    bookmarks = bookmarks,
                    query = searchQuery,
                    subject = selectedSubject.ifBlank { "All" },
                    chapter = selectedChapter.ifBlank { "All" },
                    difficulty = difficultyFilter,
                    examOrYear = examFilter,
                    trapTag = trapTagFilter,
                    bookmarkedOnly = bookmarkedOnly
                )
            }
            Text(
                text = "${filtered.size} matching questions",
                style = MaterialTheme.typography.labelSmall,
                color = LocalLockedInPalette.current.primaryBright
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered, key = { "flt_${it.id}" }) { item ->
                    val isBookmarked = item.id in bookmarks
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = LocalLockedInPalette.current.surface1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SlateBorder, RoundedCornerShape(12.dp))
                            .hapticClickable { onOpenQuestion(item, filtered) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "${item.subject} • ${item.chapter} • ${item.exam}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LocalLockedInPalette.current.primaryBright
                                )
                                InlineMarkdownLatexText(text = item.q)
                            }
                            IconButton(onClick = { onToggleBookmark(item.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Bookmark,
                                    contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark question",
                                    tint = if (isBookmarked) AmberStreak else TextMuted.copy(alpha = 0.4f)
                                )
                            }
                        }
                    }
                }
            }
            return@Column
        }

        if (step != BrowseStep.SUBJECTS) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text(stringResource(R.string.pyq_back), color = LocalLockedInPalette.current.primaryBright) }
                Text(
                    when (step) {
                        BrowseStep.CHAPTERS -> selectedSubject
                        BrowseStep.QUESTIONS -> "$selectedSubject • $selectedChapter"
                        BrowseStep.SUBJECTS -> ""
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        when (step) {
            BrowseStep.SUBJECTS -> {
                val subjects = remember(scopedQuestions) {
                    listOf("Physics", "Chemistry", "Maths", "Biology").filter { subj ->
                        scopedQuestions.any { it.subject.equals(subj, ignoreCase = true) }
                    } + scopedQuestions.map { it.subject }.distinct().filterNot {
                        it in listOf("Physics", "Chemistry", "Maths", "Biology")
                    }
                }
                val subjectCounts = remember(scopedQuestions, stats) {
                    scopedQuestions.groupBy { it.subject }.mapValues { (_, list) ->
                        list.size to list.count { (stats[it.id]?.attempted ?: 0) > 0 }
                    }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(subjects, key = { it }) { subj ->
                        val (total, attempted) = subjectCounts[subj] ?: (0 to 0)
                        BrowseCardRow(
                            title = subj,
                            subtitle = "$total questions • $attempted attempted",
                            onClick = { onSelectSubject(subj) }
                        )
                    }
                }
            }

            BrowseStep.CHAPTERS -> {
                val subjList = remember(scopedQuestions, selectedSubject) {
                    scopedQuestions.filter { it.subject == selectedSubject }
                }
                val subjectSlug = when (selectedSubject.trim().lowercase()) {
                    "physics", "phy" -> "physics"
                    "chemistry", "chem" -> "chemistry"
                    "maths", "math", "mathematics" -> "maths"
                    "biology", "bio" -> "biology"
                    else -> ""
                }
                val examId = if (selectedSubject.equals("Biology", ignoreCase = true)) {
                    "neet"
                } else {
                    app.omkar.lockedin.data.ChapterClassCatalog.examIdForLabel(StudyHistoryStore.getExamLabel(context))
                }
                val catalogChapters = remember(examId, subjectSlug, classConfig) {
                    app.omkar.lockedin.data.ChapterClassCatalog.chaptersForExam(examId)
                        .filter { it.subjectId == subjectSlug }
                        .filter { app.omkar.lockedin.nativeui.data.ClassLevelFilter.isVisible(it.classLevel, classConfig) }
                        .map { it.name }
                }
                val chapters = remember(subjList, catalogChapters) {
                    (subjList.map { it.chapter } + catalogChapters).distinct().sorted()
                }
                val chapterCounts = remember(subjList, stats) {
                    subjList.groupBy { it.chapter }.mapValues { (_, list) ->
                        list.size to list.count { (stats[it.id]?.attempted ?: 0) > 0 }
                    }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(chapters, key = { "${selectedSubject}_$it" }) { chap ->
                        val (total, attempted) = chapterCounts[chap] ?: (0 to 0)
                        BrowseCardRow(
                            title = chap,
                            subtitle = if (total == 0) "No PYQs yet — upload via Photo→Question"
                            else "$total questions • $attempted attempted",
                            onClick = { onSelectChapter(chap) }
                        )
                    }
                }
            }

            BrowseStep.QUESTIONS -> {
                val qList = remember(scopedQuestions, selectedSubject, selectedChapter) {
                    scopedQuestions.filter { it.subject == selectedSubject && it.chapter == selectedChapter }
                }
                if (qList.isEmpty()) {
                    app.omkar.lockedin.nativeui.ui.state.EmptyState(
                        title = "All quiet in this chapter",
                        body = "No saved PYQs here yet. Snap a question with Photo→Question to start drilling.",
                        actionLabel = "Back to chapters",
                        onAction = { onSelectChapter("") },
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(qList, key = { it.id }) { item ->
                        val st = stats[item.id]
                        val statusText = when {
                            st == null || st.attempted == 0 -> item.difficulty.uppercase(Locale.ROOT)
                            st.correct > 0 -> "${item.difficulty.uppercase(Locale.ROOT)} • Solved"
                            else -> "${item.difficulty.uppercase(Locale.ROOT)} • Needs review"
                        }
                        BrowseCardRow(
                            title = item.q,
                            subtitle = "${item.exam} • $statusText",
                            onClick = { onOpenQuestion(item, qList) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowseCardRow(title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = LocalLockedInPalette.current.surface1,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, SlateBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.Medium, maxLines = 3)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
    }
}

@Composable
private fun PracticePyqView(
    queue: List<PyqQuestion>,
    index: Int,
    streak: Int,
    selectedOption: Int?,
    showSolution: Boolean,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    isDailyQuestion: Boolean,
    answerTimeMs: Long?,
    taggedErrorClass: MistakeErrorClass?,
    hasByokKey: Boolean,
    hintCache: MutableMap<String, String>,
    onTagWrong: (MistakeErrorClass) -> Unit,
    onSelectOption: (Int) -> Unit,
    onToggleSolution: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    modifier: Modifier = Modifier
) {
    val q = queue.getOrNull(index)
    if (q == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.pyq_no_questions), color = TextSecondary)
        }
        return
    }
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    val container = remember(context) { (context.applicationContext as? Application)?.getContainer() }
    val hintScope = rememberCoroutineScope()
    // Milestone C13: explicit, per-question hint ladder state.
    var hintVisible by remember(q.id) { mutableStateOf(false) }
    var hintLevel by remember(q.id) { mutableStateOf(HintLadderLogic.Level.L1) }
    var hintSkipNote by remember(q.id) { mutableStateOf<String?>(null) }
    var hintText by remember(q.id) { mutableStateOf<String?>(null) }
    var hintLoading by remember(q.id) { mutableStateOf(false) }
    // Milestone E8: AI-graded written answer state.
    var showGradeDialog by remember(q.id) { mutableStateOf(false) }
    var gradeDraft by remember(q.id) { mutableStateOf("") }
    var gradeLoading by remember(q.id) { mutableStateOf(false) }
    var gradeResultText by remember(q.id) { mutableStateOf<String?>(null) }

    val speedTier = SpeedAccuracyDotLogic.tierFor(answerTimeMs ?: -1L)
    val speedColor = SpeedAccuracyDotLogic.colorFor(speedTier)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header metadata + streak
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "${q.subject} • ${q.chapter}",
                    style = MaterialTheme.typography.labelMedium,
                    color = LocalLockedInPalette.current.primaryBright,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                // C10: speed-vs-accuracy dot (<10s green, 10-30s amber, >30s red).
                if (speedColor != null && speedTier != null) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(speedColor)
                            .semantics { contentDescription = "Answer speed: ${speedTier.label}" }
                    )
                }
            }
            Text(
                if (isDailyQuestion) "DAILY • ${index + 1}/${queue.size}" else "${index + 1}/${queue.size} • Streak $streak",
                style = MaterialTheme.typography.labelSmall,
                color = if (streak > 0) AmberStreak else TextSecondary,
                fontWeight = FontWeight.SemiBold
            )
        }

        // Question card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = LocalLockedInPalette.current.surface1,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, SlateBorder, RoundedCornerShape(14.dp))
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${q.exam} • ${q.difficulty.replaceFirstChar { it.uppercase() }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    var showTimeline by remember(q.id) { mutableStateOf(false) }
                    TextButton(onClick = { showTimeline = true }) {
                        Text("History", style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = onToggleBookmark, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmark,
                            contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark question",
                            tint = if (isBookmarked) AmberStreak else TextMuted.copy(alpha = 0.4f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (showTimeline) {
                        AttemptTimelineDialog(
                            questionId = q.id,
                            onDismiss = { showTimeline = false }
                        )
                    }
                }
            }
            InlineMarkdownLatexText(text = q.q)
            // v3.5.45 G3: Just-in-Time Mistake DNA tripwire micro-chip (zero-recomposition phase isolation).
            val tripwireTracker = remember(queue.size) {
                app.omkar.lockedin.nativeui.mistake.TripwireSessionTracker()
            }
            val tripwireDecision by androidx.compose.runtime.produceState<app.omkar.lockedin.nativeui.mistake.TripwireDecision?>(
                initialValue = null,
                key1 = q.id
            ) {
                value = if (q.expectedTrapMask == 0) {
                    null
                } else {
                    runCatching {
                        val dnaDao = container?.database?.mistakeDnaDao() ?: return@runCatching null
                        app.omkar.lockedin.nativeui.mistake.MistakeDnaPipeline.evaluateTripwireFromLog(
                            dao = dnaDao,
                            tracker = tripwireTracker,
                            expectedTrapMask = q.expectedTrapMask
                        )
                    }.getOrNull()
                }
            }
            tripwireDecision?.takeIf { it.shouldShow }?.let { decision ->
                app.omkar.lockedin.nativeui.mistake.TripwireMicroChip(decision = decision)
            }
            // Milestone H11: Prerequisite Reminder chip (F11) — non-blocking gap nudge.
            val prereqGap by androidx.compose.runtime.produceState<app.omkar.lockedin.nativeui.data.PrereqReminderLogic.PrereqGap?>(
                initialValue = null,
                key1 = q.id
            ) {
                value = withContext(Dispatchers.IO) {
                    val prefs = context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
                    val enabled = prefs.getBoolean(app.omkar.lockedin.nativeui.data.PrereqReminderLogic.PREF_ENABLED, true)
                    val edges = app.omkar.lockedin.nativeui.data.ConceptGraphLogic.loadEdges(context)
                    if (edges.isEmpty()) return@withContext null
                    val lockedInApp = context.applicationContext as? Application
                    val chapterStats = lockedInApp?.getContainer()?.database?.chapterStatsDao()?.getAll().orEmpty()
                    val accuracyMap = chapterStats.associate { stat ->
                        val key = stat.chapter.lowercase(Locale.US).replace(' ', '_')
                        val acc = if (stat.totalCount > 0) stat.correctCount.toFloat() / stat.totalCount.toFloat() else 0f
                        key to acc
                    }
                    val chapterKey = q.chapter.lowercase(Locale.US).replace(' ', '_')
                    app.omkar.lockedin.nativeui.data.PrereqReminderLogic.checkGap(
                        enabled = enabled,
                        chapterId = chapterKey,
                        edges = edges,
                        accuracyByChapter = accuracyMap,
                        attemptsLast7DaysByChapter = emptyMap()
                    )
                }
            }
            prereqGap?.let { gap ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AmberDim,
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    Text(
                        text = gap.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberStreak,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            }
        }

        // Milestone C13: adaptive hint ladder (BYOK only; hidden when no key saved).
        if (hasByokKey) {
            val currentHint = hintText
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    enabled = !hintLoading,
                    onClick = {
                        if (hintVisible && hintLevel == HintLadderLogic.Level.L3) {
                            hintVisible = false
                        } else {
                            val escalationHistory = app.omkar.lockedin.nativeui.data.HintEscalationLogic.load(context)
                            val target = if (!hintVisible) {
                                val startLevel = app.omkar.lockedin.nativeui.data.HintEscalationLogic.initialLevel(escalationHistory, q.id)
                                hintSkipNote = app.omkar.lockedin.nativeui.data.HintEscalationLogic.skipNote(startLevel)
                                startLevel
                            } else {
                                hintSkipNote = null
                                val escalatedHistory = app.omkar.lockedin.nativeui.data.HintEscalationLogic.recordEscalation(escalationHistory, q.id, hintLevel)
                                app.omkar.lockedin.nativeui.data.HintEscalationLogic.save(context, escalatedHistory)
                                HintLadderLogic.escalate(
                                    HintLadderLogic.LadderState(q.id, hintLevel, revealed = true)
                                ).level
                            }
                            hintLevel = target
                            hintVisible = true
                            val shownHistory = app.omkar.lockedin.nativeui.data.HintEscalationLogic.recordShown(
                                app.omkar.lockedin.nativeui.data.HintEscalationLogic.load(context), q.id, target
                            )
                            app.omkar.lockedin.nativeui.data.HintEscalationLogic.save(context, shownHistory)
                            val cached = HintLadderLogic.parseCached(hintCache, q.id, target)
                            if (cached != null) {
                                hintText = cached
                            } else {
                                hintLoading = true
                                hintText = ""
                                hintScope.launch {
                                    val byok = app.omkar.lockedin.nativeui.ai.ByokVault.getConfigAsync(context)
                                    val sysCtx = runCatching {
                                        withContext(Dispatchers.IO) { container?.studentContextRepository?.asSystemContext().orEmpty() }
                                    }.getOrDefault("")
                                    val prompt = HintLadderLogic.userPrompt(q.q, q.opts, target)
                                    val sysPrompt = HintLadderLogic.systemPrompt(sysCtx)
                                    var streamedAny = false
                                    if (byok.isConfigured) {
                                        val acc = StringBuilder()
                                        runCatching {
                                            app.omkar.lockedin.nativeui.ai.AiRestClient.streamFlow(
                                                config = byok,
                                                systemPrompt = sysPrompt,
                                                userPrompt = prompt,
                                                maxOutputTokens = 320
                                            ).collect { chunk ->
                                                acc.append(chunk)
                                                streamedAny = true
                                                hintText = acc.toString()
                                            }
                                        }
                                        if (streamedAny && acc.isNotBlank()) {
                                            HintLadderLogic.storeCache(hintCache, q.id, target, acc.toString())
                                        }
                                    }
                                    if (!streamedAny) {
                                        val aiText = withContext(Dispatchers.IO) {
                                            runCatching {
                                                val keyStore = container?.aiKeyStore
                                                val provider = keyStore?.activeProvider()
                                                val client = container?.byokClient
                                                if (provider == null || client == null) return@runCatching null
                                                client.call(
                                                    provider = provider,
                                                    prompt = prompt,
                                                    systemContext = sysPrompt
                                                ).getOrNull()
                                            }.getOrNull()
                                        }
                                        if (!aiText.isNullOrBlank()) {
                                            HintLadderLogic.storeCache(hintCache, q.id, target, aiText)
                                            hintText = aiText
                                        } else {
                                            hintText = HintLadderLogic.fallback(target, q.solution)
                                        }
                                    }
                                    hintLoading = false
                                }
                            }
                        }
                    }
                ) {
                    Text(
                        when {
                            !hintVisible -> "Hint"
                            hintLevel == HintLadderLogic.Level.L3 -> "Hide hints"
                            else -> "Next hint"
                        }
                    )
                }
                if (hintVisible && currentHint != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SlateElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, LocalLockedInPalette.current.primaryDim.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Hint ${hintLevel.tag}",
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalLockedInPalette.current.primaryBright,
                                fontWeight = FontWeight.Bold
                            )
                            hintSkipNote?.let { note ->
                                Text(note, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            SenseiMarkdownText(markdown = currentHint, textColor = TextPrimary)
                        }
                    }
                }
                val isWrongAttempt = selectedOption != null && selectedOption != q.ans
                val showGradeTrigger = (isWrongAttempt || (hintVisible && hintLevel == HintLadderLogic.Level.L3)) &&
                    (container?.aiKeyStore?.hasAnyKey() == true)
                if (showGradeTrigger) {
                    TextButton(onClick = { showGradeDialog = true }) {
                        Text("Grade my answer", style = MaterialTheme.typography.labelSmall, color = LocalLockedInPalette.current.primaryBright)
                    }
                }
                if (showGradeDialog) {
                    GlassAlertDialog(
                        onDismissRequest = { showGradeDialog = false },
                        title = { Text("Grade my answer") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = gradeDraft,
                                    onValueChange = { gradeDraft = it },
                                    label = { Text("Your explanation") },
                                    minLines = 3
                                )
                                if (gradeLoading && gradeResultText.isNullOrBlank()) {
                                    Text("Grading...", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                } else {
                                    gradeResultText?.let {
                                        SenseiMarkdownText(markdown = it, textColor = TextPrimary)
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(
                                enabled = gradeDraft.isNotBlank() && !gradeLoading,
                                onClick = {
                                    gradeLoading = true
                                    gradeResultText = ""
                                    hintScope.launch {
                                        val byok = app.omkar.lockedin.nativeui.ai.ByokVault.getConfigAsync(context)
                                        val sysCtx = runCatching {
                                            withContext(Dispatchers.IO) { container?.studentContextRepository?.asSystemContext().orEmpty() }
                                        }.getOrDefault("")
                                        var streamedAny = false
                                        if (byok.isConfigured) {
                                            val acc = StringBuilder()
                                            runCatching {
                                                app.omkar.lockedin.nativeui.ai.AiRestClient.streamFlow(
                                                    config = byok,
                                                    systemPrompt = sysCtx.ifBlank { "Grade the student's JEE/NEET answer concisely out of 5 with specific feedback." },
                                                    userPrompt = app.omkar.lockedin.nativeui.data.GradeAnswerLogic.prompt(q.q, q.solution, gradeDraft),
                                                    maxOutputTokens = 400
                                                ).collect { chunk ->
                                                    acc.append(chunk)
                                                    streamedAny = true
                                                    gradeResultText = acc.toString()
                                                }
                                            }
                                        }
                                        if (!streamedAny) {
                                            val res = withContext(Dispatchers.IO) {
                                                container?.byokClient?.callGradeAnswer(q.q, q.solution, gradeDraft, sysCtx)
                                            }
                                            val ai = res?.getOrNull()
                                            gradeResultText = if (!ai.isNullOrBlank()) {
                                                ai
                                            } else {
                                                val fb = app.omkar.lockedin.nativeui.data.GradeAnswerLogic.localFallbackGrade(q.solution, gradeDraft)
                                                "Score: ${fb.score}/5 (offline)\n${fb.feedback}"
                                            }
                                        }
                                        gradeLoading = false
                                    }
                                }
                            ) { Text("Grade") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showGradeDialog = false }) { Text("Close") }
                        }
                    )
                }
            }
        }

        // Options
        q.opts.forEachIndexed { optIdx, optText ->
            val answered = selectedOption != null
            val isCorrectOpt = optIdx == q.ans
            val isSelected = optIdx == selectedOption
            val borderColor = when {
                !answered -> SlateBorder
                isCorrectOpt -> EmeraldFocus
                isSelected -> CrimsonAlert
                else -> SlateBorder
            }
            val bgColor = when {
                !answered -> LocalLockedInPalette.current.surface1
                isCorrectOpt -> EmeraldDim.copy(alpha = 0.45f)
                isSelected -> CrimsonAlert.copy(alpha = 0.2f)
                else -> LocalLockedInPalette.current.surface1
            }
            val label = ('A' + optIdx)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(bgColor)
                    .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                    .clickable(enabled = !answered) { onSelectOption(optIdx) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("$label.", style = MaterialTheme.typography.labelLarge, color = LocalLockedInPalette.current.primaryBright, fontWeight = FontWeight.Bold)
                Text(optText, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                if (answered && isCorrectOpt) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Correct", tint = EmeraldFocus, modifier = Modifier.size(18.dp))
                } else if (answered && isSelected) {
                    Icon(Icons.Rounded.Close, contentDescription = "Incorrect", tint = CrimsonAlert, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Post-answer feedback: trap + mistake book notice + solution on demand
        if (selectedOption != null) {
            if (selectedOption != q.ans) {
                Text(
                    "Added to Mistake Book",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrimsonAlert,
                    fontWeight = FontWeight.SemiBold
                )
                // Milestone C9: 1-tap "Why wrong?" chips update Room + flagged mistake class.
                Text(
                    "Why wrong?",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WhyWrongLogic.chips.forEach { chip ->
                        FilterChip(
                            selected = taggedErrorClass == chip,
                            onClick = { onTagWrong(chip) },
                            label = {
                                Text(
                                    chip.label,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
            }
            if (q.trap.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AmberDim.copy(alpha = 0.35f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AmberStreak.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.pyq_common_trap), style = MaterialTheme.typography.labelSmall, color = AmberStreak, fontWeight = FontWeight.Bold)
                        Text(q.trap, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    }
                }
            }
            OutlinedButton(onClick = onToggleSolution, modifier = Modifier.fillMaxWidth()) {
                Text(if (showSolution) "Hide Solution" else "Show Solution")
            }
            if (showSolution && q.solution.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SlateElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SlateBorder, RoundedCornerShape(12.dp))
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.pyq_worked_solution), style = MaterialTheme.typography.labelSmall, color = LocalLockedInPalette.current.primaryBright, fontWeight = FontWeight.Bold)
                        Text(q.solution, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton(onClick = onPrev) { Text(stringResource(R.string.pyq_previous)) }
            Button(onClick = onNext) { Text(stringResource(R.string.pyq_next_question)) }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun TimedPyqView(
    allQuestions: List<PyqQuestion>,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    var testSeed by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    var activeTest by remember { mutableStateOf<List<PyqQuestion>>(emptyList()) }
    val answers = remember { mutableStateMapOf<Int, Int>() }
    // Phase 2: per-question elapsed ms keyed by question index; -1 if unmeasured.
    val answerTimeMs = remember { mutableStateMapOf<Int, Long>() }
    var currentQuestionShownAtMs by remember { mutableStateOf<Long?>(null) }
    var currentIdx by remember { mutableIntStateOf(0) }
    var remainingSec by remember { mutableIntStateOf(30 * 60) }
    var submitted by remember { mutableStateOf(false) }

    LaunchedEffect(currentIdx, activeTest, submitted) {
        currentQuestionShownAtMs = if (activeTest.isNotEmpty() && !submitted) {
            System.currentTimeMillis()
        } else {
            null
        }
    }

    val submitTest: () -> Unit = {
        if (!submitted && activeTest.isNotEmpty()) {
            submitted = true
            var answered = 0
            var correct = 0
            val wrongPairs = ArrayList<Pair<PyqQuestion, AttemptContext>>()
            val appCtx = context.applicationContext
            val selectedItems = activeTest.mapIndexedNotNull { idx, q ->
                val chosen = answers[idx] ?: return@mapIndexedNotNull null
                val isCorrect = chosen == q.ans
                answered++
                if (isCorrect) correct++
                val timeMs = answerTimeMs[idx] ?: -1L
                val errorClass = if (isCorrect) null else MistakeErrorClass.CONCEPT.name
                if (!isCorrect) {
                    wrongPairs += q to AttemptContext(
                        timeMs = timeMs,
                        errorClass = errorClass,
                        sourceScreen = "TimedTest"
                    )
                }
                Triple(q, chosen, timeMs to errorClass)
            }
            CoroutineScope(Dispatchers.IO).launch {
                selectedItems.forEach { (q, chosen, meta) ->
                    val isCorrect = PyqBankStore.recordAttempt(appCtx, q, chosen)
                    recordPyqAttemptToRoom(
                        context = appCtx,
                        question = q,
                        correct = isCorrect,
                        timeMs = meta.first,
                        errorClass = meta.second,
                        sourceScreen = "TimedTest",
                        seedWrongCard = false
                    )
                    runCatching {
                        val lockedInApp = appCtx as? Application ?: return@runCatching
                        app.omkar.lockedin.nativeui.mistake.MistakeDnaPipeline.recordMcqOutcome(
                            dao = lockedInApp.getContainer().database.mistakeDnaDao(),
                            questionId = q.id,
                            conceptId = q.chapter,
                            stemText = q.q,
                            selectedOptionIndex = chosen,
                            correctOptionIndex = q.ans,
                            distractorFailureMasks = q.distractorMasks,
                            expectedTrapMask = q.expectedTrapMask
                        )
                    }
                }
            }
            seedWrongPyqCardsToRoom(context, wrongPairs)
            if (answered > 0) {
                val acc = (correct * 100) / answered
                app.omkar.lockedin.nativeui.data.EconomyAndPetStore.awardPyqProgress(context, answered, acc)
            }
            onFinished()
        }
    }

    LaunchedEffect(testSeed, submitted, activeTest.size) {
        if (activeTest.isEmpty() || submitted) return@LaunchedEffect
        while (!submitted && remainingSec > 0) {
            delay(1000L)
            remainingSec--
        }
        if (!submitted && remainingSec <= 0) {
            submitTest()
        }
    }

    if (activeTest.isEmpty()) {
        Column(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Rounded.Timer, contentDescription = null, tint = LocalLockedInPalette.current.primaryBright, modifier = Modifier.size(40.dp)) // decorative
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.pyq_timed_sprint), style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "20 questions • 30 minutes • No feedback until submit",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(Modifier.height(16.dp))
            Button(onClick = {
                val seed = System.currentTimeMillis()
                testSeed = seed
                activeTest = PyqBankLogic.timedSelection(allQuestions, count = 20, seed = seed)
                answers.clear()
                answerTimeMs.clear()
                currentQuestionShownAtMs = System.currentTimeMillis()
                currentIdx = 0
                remainingSec = 30 * 60
                submitted = false
            }) {
                Text(stringResource(R.string.pyq_start_30_min))
            }
        }
        return
    }

    if (submitted) {
        val correctCount = activeTest.indices.count { answers[it] == activeTest[it].ans }
        val attemptedCount = answers.size
        LazyColumn(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = LocalLockedInPalette.current.surface1,
                    modifier = Modifier.fillMaxWidth().border(1.dp, LocalLockedInPalette.current.primary, RoundedCornerShape(14.dp))
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.pyq_test_summary), style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text(
                            "Score: $correctCount / ${activeTest.size}  •  Attempted: $attemptedCount",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldFocus
                        )
                        Text(
                            "Wrong answers have been added to your Mistake Book.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Button(onClick = { activeTest = emptyList() }) { Text(stringResource(R.string.pyq_new_timed_test)) }
                    }
                }
            }
            items(count = activeTest.size, key = { idx -> activeTest[idx].id }) { idx ->
                val q = activeTest[idx]
                val chosen = answers[idx]
                val isCorrect = chosen == q.ans
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = LocalLockedInPalette.current.surface1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, if (isCorrect) EmeraldFocus else CrimsonAlert, RoundedCornerShape(12.dp))
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.pyq_q_subject_chapter, idx + 1, q.subject, q.chapter), style = MaterialTheme.typography.labelSmall, color = LocalLockedInPalette.current.primaryBright)
                        Text(q.q, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        Text(
                            "Your answer: ${chosen?.let { q.opts.getOrNull(it) } ?: "Skipped"}  |  Correct: ${q.opts.getOrNull(q.ans).orEmpty()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isCorrect) EmeraldFocus else CrimsonAlert
                        )
                        if (q.trap.isNotBlank()) {
                            Text(stringResource(R.string.pyq_trap_fmt, q.trap), style = MaterialTheme.typography.labelSmall, color = AmberStreak)
                        }
                        if (q.solution.isNotBlank()) {
                            Text(stringResource(R.string.pyq_solution_fmt, q.solution), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
        }
        return
    }

    val q = activeTest[currentIdx]
    val mins = remainingSec / 60
    val secs = remainingSec % 60
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                String.format(Locale.US, "Time left %02d:%02d", mins, secs),
                style = MaterialTheme.typography.titleSmall,
                color = if (remainingSec < 180) CrimsonAlert else AmberStreak,
                fontWeight = FontWeight.Bold
            )
            Text(stringResource(R.string.pyq_q_progress, currentIdx + 1, activeTest.size), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Button(onClick = submitTest) { Text(stringResource(R.string.pyq_submit)) }
        }

        // Compact palette
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            activeTest.indices.forEach { idx ->
                val isCurrent = idx == currentIdx
                val isAnswered = answers.containsKey(idx)
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            when {
                                isCurrent -> LocalLockedInPalette.current.primary
                                isAnswered -> EmeraldDim
                                else -> SlateElevated
                            }
                        )
                        .hapticClickable { currentIdx = idx },
                    contentAlignment = Alignment.Center
                ) {
                    Text("${idx + 1}", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = LocalLockedInPalette.current.surface1,
            modifier = Modifier.fillMaxWidth().border(1.dp, SlateBorder, RoundedCornerShape(14.dp))
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${q.subject} • ${q.chapter}", style = MaterialTheme.typography.labelSmall, color = LocalLockedInPalette.current.primaryBright)
                Text(q.q, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            }
        }

        q.opts.forEachIndexed { optIdx, optText ->
            val isSelected = answers[currentIdx] == optIdx
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) LocalLockedInPalette.current.primaryDim.copy(alpha = 0.5f) else LocalLockedInPalette.current.surface1)
                    .border(1.dp, if (isSelected) LocalLockedInPalette.current.primary else SlateBorder, RoundedCornerShape(12.dp))
                    .hapticClickable {
                        answers[currentIdx] = optIdx
                        val shownAt = currentQuestionShownAtMs
                        answerTimeMs[currentIdx] = if (shownAt != null) {
                            (System.currentTimeMillis() - shownAt).coerceAtLeast(0L)
                        } else {
                            -1L
                        }
                    }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("${'A' + optIdx}.", style = MaterialTheme.typography.labelLarge, color = LocalLockedInPalette.current.primaryBright, fontWeight = FontWeight.Bold)
                Text(optText, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton(
                onClick = { if (currentIdx > 0) currentIdx-- },
                enabled = currentIdx > 0
            ) { Text(stringResource(R.string.pyq_previous)) }
            Button(
                onClick = { if (currentIdx < activeTest.lastIndex) currentIdx++ },
                enabled = currentIdx < activeTest.lastIndex
            ) { Text(stringResource(R.string.pyq_next)) }
        }
    }
}

@Composable
private fun PyqAnalyticsView(
    questions: List<PyqQuestion>,
    stats: Map<String, PyqAttemptStat>,
    roomAccuracies: List<PyqChapterAccuracy>,
    roomChapterTimes: List<Pair<Pair<String, String>, Long>>,
    onReviseChapters: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val accuracies = roomAccuracies
    val weakest = remember(accuracies) { PyqBankLogic.weakestChapters(accuracies, limit = 5) }
    // C10: chapter-average speed dot from Room attempt times.
    val chapterAvgTimes = remember(roomChapterTimes) {
        SpeedAccuracyDotLogic.averageTimeByChapter(roomChapterTimes)
    }
    val totalAttempted = stats.values.sumOf { it.attempted }
    val totalCorrect = stats.values.sumOf { it.correct }
    val overallPct = if (totalAttempted > 0) (totalCorrect * 100) / totalAttempted else 0

    if (accuracies.isEmpty()) {
        Column(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Rounded.BarChart, contentDescription = null, tint = LocalLockedInPalette.current.primaryBright, modifier = Modifier.size(40.dp)) // decorative
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.pyq_no_attempts), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                "Solve questions in Practice or Timed mode to see chapter accuracy and weak areas.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = { onReviseChapters(emptyList()) }) {
                Text(stringResource(R.string.pyq_start_practice))
            }
        }
        return
    }

    LazyColumn(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = LocalLockedInPalette.current.surface1,
                modifier = Modifier.fillMaxWidth().border(1.dp, SlateBorder, RoundedCornerShape(14.dp))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.pyq_overall_accuracy), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Text(
                        "$overallPct% ($totalCorrect / $totalAttempted attempts)",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (weakest.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = LocalLockedInPalette.current.surface1,
                    modifier = Modifier.fillMaxWidth().border(1.dp, AmberStreak.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.pyq_weakest_chapters, weakest.size), style = MaterialTheme.typography.titleSmall, color = AmberStreak, fontWeight = FontWeight.Bold)
                            Button(
                                onClick = { onReviseChapters(weakest.map { it.chapter }) },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.Style, contentDescription = null, modifier = Modifier.size(16.dp)) // decorative
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.pyq_revise_these))
                            }
                        }
                        weakest.forEach { item ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${item.chapter} (${item.subject})", style = MaterialTheme.typography.bodySmall, color = TextPrimary, modifier = Modifier.weight(1f))
                                Text("${item.accuracyPercent}% (${item.correct}/${item.attempted})", style = MaterialTheme.typography.labelSmall, color = CrimsonAlert)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(stringResource(R.string.pyq_accuracy_by_chapter), style = MaterialTheme.typography.titleSmall, color = TextSecondary, fontWeight = FontWeight.SemiBold)
        }

        items(accuracies, key = { "${it.subject}_${it.chapter}" }) { item ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = LocalLockedInPalette.current.surface1,
                modifier = Modifier.fillMaxWidth().border(1.dp, SlateBorder, RoundedCornerShape(10.dp))
            ) {
                Row(
                    Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(item.chapter, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.Medium)
                        Text(item.subject, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    val avgTimeMs = chapterAvgTimes[item.subject to item.chapter]
                    val avgTier = avgTimeMs?.let { SpeedAccuracyDotLogic.tierFor(it) }
                    val avgColor = SpeedAccuracyDotLogic.colorFor(avgTier)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (avgColor != null && avgTimeMs != null && avgTier != null) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(avgColor)
                                    .semantics {
                                        contentDescription = "Chapter speed: ${avgTier.label} (${avgTimeMs / 1000}s avg)"
                                    }
                            )
                            Text(
                                "${avgTimeMs / 1000}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = avgColor
                            )
                        }
                        Text(
                            "${item.accuracyPercent}% (${item.correct}/${item.attempted})",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (item.accuracyPercent >= 70) EmeraldFocus else if (item.accuracyPercent >= 40) AmberStreak else CrimsonAlert,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/**
 * Phase 2: persists one PYQ attempt into Room (PyqAttemptEntity + ChapterStatsEntity)
 * off the main thread. Side-effect only; legacy SP stats_json is still written by
 * PyqBankStore.recordAttempt. [timeMs] = -1 means elapsed time was not measured.
 * Phase 4a: a wrong answer is also seeded as a deduped card in the `pyq_wrong`
 * revision deck.
 */
private fun recordPyqAttemptToRoom(
    context: Context,
    question: PyqQuestion,
    correct: Boolean,
    timeMs: Long,
    errorClass: String?,
    sourceScreen: String,
    seedWrongCard: Boolean = true
) {
    val app = context.applicationContext as? Application ?: return
    val container = app.getContainer()
    container.applicationScope.launch(Dispatchers.IO) {
        runCatching {
            container.pyqAttemptRepository.recordAttempt(
                questionId = question.id,
                subject = question.subject,
                chapter = question.chapter,
                correct = correct,
                timeMs = timeMs,
                errorClass = errorClass,
                sourceScreen = sourceScreen
            )
            // C5 trigger: attempt recorded -> refresh cached student context.
            runCatching { container.studentContextRepository.refresh() }
        }
        if (seedWrongCard && !correct) {
            runCatching {
                PyqWrongCardSeeder.seedWrongPyqs(
                    ctx = context,
                    wrongPairs = listOf(
                        question to AttemptContext(
                            timeMs = timeMs,
                            errorClass = errorClass,
                            sourceScreen = sourceScreen
                        )
                    )
                )
            }
        }
    }
}

/** Phase 5: seeds a whole timed submit's wrong answers with one deck write. */
private fun seedWrongPyqCardsToRoom(
    context: Context,
    wrongPairs: List<Pair<PyqQuestion, AttemptContext>>
) {
    if (wrongPairs.isEmpty()) return
    val app = context.applicationContext as? Application ?: return
    val container = app.getContainer()
    container.applicationScope.launch(Dispatchers.IO) {
        runCatching { PyqWrongCardSeeder.seedWrongPyqs(context, wrongPairs) }
    }
}

/** Milestone H6: Practice Challenge Mode (F6) — no Room writes, no streak impact. */
@Composable
private fun ChallengePyqView(
    questions: List<PyqQuestion>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    val shuffled = remember(questions) { questions.shuffled().take(15) }
    var idx by remember { mutableIntStateOf(0) }
    var secondsLeft by remember(idx) {
        mutableIntStateOf(app.omkar.lockedin.nativeui.data.ChallengeModeLogic.DEFAULT_SECONDS_PER_QUESTION)
    }
    var startedAtMs by remember(idx) { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
    var result by remember(idx) {
        mutableStateOf<app.omkar.lockedin.nativeui.data.ChallengeModeLogic.ChallengeResult?>(null)
    }
    var correctTotal by remember { mutableIntStateOf(0) }
    var answeredTotal by remember { mutableIntStateOf(0) }

    val q = shuffled.getOrNull(idx)
    LaunchedEffect(idx, result) {
        if (q != null && result == null) {
            while (secondsLeft > 0) {
                delay(1000L)
                secondsLeft -= 1
            }
            if (result == null) {
                val r = app.omkar.lockedin.nativeui.data.ChallengeModeLogic.evaluate(
                    questionId = q.id,
                    selectedOption = -1,
                    correctOption = q.ans,
                    elapsedMs = System.currentTimeMillis() - startedAtMs
                )
                result = r
                answeredTotal += 1
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = AmberDim,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = app.omkar.lockedin.nativeui.data.ChallengeModeLogic.BANNER_COPY,
                style = MaterialTheme.typography.labelMedium,
                color = AmberStreak,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(10.dp)
            )
        }
        if (q == null) {
            Text(
                text = if (shuffled.isEmpty()) "No questions available." else "Challenge complete: $correctTotal / $answeredTotal",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            if (shuffled.isNotEmpty()) {
                Button(onClick = {
                    idx = 0
                    correctTotal = 0
                    answeredTotal = 0
                }) { Text("Run Again") }
            }
            return@Column
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Q${idx + 1}/${shuffled.size} · ${q.chapter}", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Text(
                text = "${secondsLeft}s",
                style = MaterialTheme.typography.labelLarge,
                color = if (secondsLeft <= 10) CrimsonAlert else EmeraldFocus,
                fontWeight = FontWeight.Bold
            )
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = LocalLockedInPalette.current.surface1,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, SlateBorder, RoundedCornerShape(12.dp))
        ) {
            Box(Modifier.padding(14.dp)) {
                InlineMarkdownLatexText(text = q.q)
            // Milestone H11: Prerequisite Reminder chip (F11) — non-blocking gap nudge.
            val prereqGap by androidx.compose.runtime.produceState<app.omkar.lockedin.nativeui.data.PrereqReminderLogic.PrereqGap?>(
                initialValue = null,
                key1 = q.id
            ) {
                value = withContext(Dispatchers.IO) {
                    val prefs = context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
                    val enabled = prefs.getBoolean(app.omkar.lockedin.nativeui.data.PrereqReminderLogic.PREF_ENABLED, true)
                    val edges = app.omkar.lockedin.nativeui.data.ConceptGraphLogic.loadEdges(context)
                    if (edges.isEmpty()) return@withContext null
                    val lockedInApp = context.applicationContext as? Application
                    val chapterStats = lockedInApp?.getContainer()?.database?.chapterStatsDao()?.getAll().orEmpty()
                    val accuracyMap = chapterStats.associate { stat ->
                        val key = stat.chapter.lowercase(Locale.US).replace(' ', '_')
                        val acc = if (stat.totalCount > 0) stat.correctCount.toFloat() / stat.totalCount.toFloat() else 0f
                        key to acc
                    }
                    val chapterKey = q.chapter.lowercase(Locale.US).replace(' ', '_')
                    app.omkar.lockedin.nativeui.data.PrereqReminderLogic.checkGap(
                        enabled = enabled,
                        chapterId = chapterKey,
                        edges = edges,
                        accuracyByChapter = accuracyMap,
                        attemptsLast7DaysByChapter = emptyMap()
                    )
                }
            }
            prereqGap?.let { gap ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AmberDim,
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    Text(
                        text = gap.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberStreak,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            }
        }
        q.opts.forEachIndexed { optIdx, opt ->
            val r = result
            val borderColor = when {
                r == null -> SlateBorder
                optIdx == q.ans -> EmeraldFocus
                optIdx == r.selectedOption -> CrimsonAlert
                else -> SlateBorder
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SlateElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                    .clickable(enabled = r == null) {
                        val eval = app.omkar.lockedin.nativeui.data.ChallengeModeLogic.evaluate(
                            questionId = q.id,
                            selectedOption = optIdx,
                            correctOption = q.ans,
                            elapsedMs = System.currentTimeMillis() - startedAtMs
                        )
                        result = eval
                        answeredTotal += 1
                        if (eval.isCorrect) correctTotal += 1
                    }
            ) {
                Box(Modifier.padding(12.dp)) {
                    InlineMarkdownLatexText(text = opt)
                }
            }
        }
        result?.let { r ->
            Text(
                text = if (r.isCorrect) "Correct! (${r.elapsedMs / 1000L}s) · Not recorded" else "Missed (${r.elapsedMs / 1000L}s) · Not recorded",
                style = MaterialTheme.typography.bodySmall,
                color = if (r.isCorrect) EmeraldFocus else CrimsonAlert,
                fontWeight = FontWeight.SemiBold
            )
            Button(
                onClick = { idx += 1 },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (idx + 1 < shuffled.size) "Next Question" else "See Score") }
        }
    }
}

/** Milestone H5: Attempt Timeline dialog (F5). */
@Composable
internal fun AttemptTimelineDialog(
    questionId: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val spacing = LocalSpacing.current
    var summary by remember(questionId) {
        mutableStateOf<app.omkar.lockedin.nativeui.data.AttemptTimelineLogic.TimelineSummary?>(null)
    }
    LaunchedEffect(questionId) {
        summary = withContext(Dispatchers.IO) {
            val lockedInApp = context.applicationContext as? Application
            val attempts = lockedInApp?.getContainer()?.database?.pyqAttemptEntityDao()?.getByQuestionId(questionId).orEmpty()
            app.omkar.lockedin.nativeui.data.AttemptTimelineLogic.build(questionId, attempts)
        }
    }
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Attempt Timeline") },
        text = {
            val s = summary
            if (s == null) {
                Text("Loading attempts...")
            } else if (s.rows.isEmpty()) {
                Text("No attempts recorded yet for this question.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    s.headline?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = AmberStreak, fontWeight = FontWeight.SemiBold)
                    }
                    s.rows.take(10).forEach { row ->
                        val age = app.omkar.lockedin.nativeui.data.AttemptTimelineLogic.formatAge(System.currentTimeMillis() - row.timestampMs)
                        val status = if (row.correct) "Correct" else "Wrong"
                        val secs = row.durationMs / 1000L
                        val tag = row.mistakeTag?.let { " · $it" }.orEmpty()
                        Text(
                            text = "$status · ${secs}s (${row.speedBand}) · $age$tag",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (row.correct) EmeraldFocus else CrimsonAlert
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
