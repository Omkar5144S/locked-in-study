package app.omkar.lockedin.nativeui.ui.cbt

import app.omkar.lockedin.nativeui.haptics.hapticClickable
import app.omkar.lockedin.core.design.VividTokens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog

import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.AcademicStreams
import app.omkar.lockedin.nativeui.data.CbtBlueprintId
import app.omkar.lockedin.nativeui.data.CbtHistoryEntry
import app.omkar.lockedin.nativeui.data.CbtQuestionStatus
import app.omkar.lockedin.nativeui.data.CbtSessionState
import app.omkar.lockedin.nativeui.data.CbtSessionStore
import app.omkar.lockedin.nativeui.data.PyqBankStore
import app.omkar.lockedin.nativeui.data.PyqQuestion
import app.omkar.lockedin.nativeui.ui.ai.FormattedMarkdownAnswer
import app.omkar.lockedin.nativeui.ui.ai.InlineMarkdownLatexText
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LockedInTypography
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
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

private val OPTION_LETTERS = listOf("A", "B", "C", "D")

@Composable
fun CbtScreen(
    onDismiss: () -> Unit,
    onSessionLogged: () -> Unit = {},
    onOpenMistakeRevision: () -> Unit = {},
    initialBlueprint: CbtBlueprintId? = null,
    initialSubject: String? = null,
    initialChapter: String? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(true) }
    var pyqBank by remember { mutableStateOf<List<PyqQuestion>>(emptyList()) }
    var history by remember { mutableStateOf<List<CbtHistoryEntry>>(emptyList()) }
    var resumableSession by remember { mutableStateOf<CbtSessionState?>(null) }
    var activeSession by remember { mutableStateOf<CbtSessionState?>(null) }

    var selectedBlueprint by remember { mutableStateOf(initialBlueprint ?: CbtBlueprintId.JEE_MAIN_75) }
    var selectedSubject by remember { mutableStateOf(initialSubject ?: "All") }
    var selectedChapter by remember { mutableStateOf(initialChapter ?: "All") }
    var showSubmitConfirm by remember { mutableStateOf(false) }
    var showAllPalette by remember { mutableStateOf(false) }

    // Load PYQ bank, active process-death session, and history off main thread
    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            val prefs = context.getSharedPreferences("lockedin_prefs", Context.MODE_PRIVATE)
            val stream = AcademicStreams.getSelectedStream(prefs)
            val defaultBp = initialBlueprint ?: CbtBlueprintId.defaultForStream(stream.id)
            val classConfig = app.omkar.lockedin.nativeui.data.ClassLevelFilter.readConfig(context)
            val questions = app.omkar.lockedin.nativeui.data.ClassLevelFilter.filterQuestions(
                runCatching { PyqBankStore.loadBundled(context) }.getOrDefault(emptyList()),
                classConfig
            )
            val active = CbtSessionStore.loadActiveSession(context)
            val hist = CbtSessionStore.loadHistory(context)
            QuadData(defaultBp, questions, active, hist)
        }
        selectedBlueprint = loaded.defaultBlueprint
        pyqBank = loaded.questions
        history = loaded.history
        val active = loaded.activeSession
        if (active != null && !active.isSubmitted && active.isExpired()) {
            val (submitted, _) = withContext(Dispatchers.IO) {
                CbtSessionStore.submitSessionIdempotent(context, active)
            }
            history = withContext(Dispatchers.IO) { CbtSessionStore.loadHistory(context) }
            activeSession = submitted
            onSessionLogged()
        } else if (initialChapter != null || initialBlueprint != null) {
            activeSession = CbtSessionStore.buildSessionFromQuestions(
                blueprint = selectedBlueprint,
                questions = loaded.questions,
                subjectFilter = initialSubject,
                chapterFilter = initialChapter,
                seed = System.currentTimeMillis(),
                nowElapsedMs = SystemClock.elapsedRealtime()
            )
            resumableSession = active
        } else {
            resumableSession = active
        }
        isLoading = false
    }

    val currentSession = activeSession
    var remainingSeconds by remember(currentSession?.sessionId) {
        mutableIntStateOf(currentSession?.remainingSeconds() ?: 0)
    }

    // Countdown + per-question active timer + periodic process-death checkpoint
    LaunchedEffect(currentSession?.sessionId, currentSession?.isSubmitted) {
        val s0 = activeSession ?: return@LaunchedEffect
        var ticksSinceSave = 0
        while (true) {
            val cur = activeSession ?: break
            if (cur.isSubmitted) break
            delay(1000L)
            val now = SystemClock.elapsedRealtime()
            val rem = cur.remainingSeconds(now)
            remainingSeconds = rem
            if (rem <= 0) {
                val (submitted, _) = withContext(Dispatchers.IO) {
                    CbtSessionStore.submitSessionIdempotent(context, cur, now)
                }
                val updatedHistory = withContext(Dispatchers.IO) { CbtSessionStore.loadHistory(context) }
                activeSession = submitted
                history = updatedHistory
                val cbtSummary = CbtSessionStore.computeSummary(submitted)
                if (cbtSummary.attempted > 0) {
                    app.omkar.lockedin.nativeui.data.EconomyAndPetStore.awardPyqProgress(context, cbtSummary.attempted, cbtSummary.accuracyPercent ?: 0)
                    app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playSuccess(context)
                    app.omkar.lockedin.nativeui.habits.AchievementEngine.onMockCompleted(context, cbtSummary.accuracyPercent ?: 0)
                }
                onSessionLogged()
                break
            } else {
                val ticked = CbtSessionStore.tickActiveQuestion(cur, 1)
                activeSession = ticked
                ticksSinceSave++
                if (ticksSinceSave >= 10) {
                    ticksSinceSave = 0
                    withContext(Dispatchers.IO) {
                        CbtSessionStore.saveActiveSession(context, ticked, now)
                    }
                }
            }
        }
    }

    // Save active session on dispose if still in progress
    DisposableEffect(currentSession?.sessionId) {
        onDispose {
            val cur = activeSession
            if (cur != null && !cur.isSubmitted) {
                val now = SystemClock.elapsedRealtime()
                scope.launch(Dispatchers.IO) {
                    CbtSessionStore.saveActiveSession(context, cur, now)
                }
            }
        }
    }

    val doSubmit: () -> Unit = {
        val cur = activeSession
        if (cur != null) {
            val wasSubmitted = cur.isSubmitted
            scope.launch {
                val (submitted, _) = withContext(Dispatchers.IO) {
                    CbtSessionStore.submitSessionIdempotent(context, cur)
                }
                val updatedHist = withContext(Dispatchers.IO) { CbtSessionStore.loadHistory(context) }
                activeSession = submitted
                history = updatedHist
                resumableSession = null
                if (!wasSubmitted) {
                    val cbtSummary = CbtSessionStore.computeSummary(submitted)
                    if (cbtSummary.attempted > 0) {
                        app.omkar.lockedin.nativeui.data.EconomyAndPetStore.awardPyqProgress(context, cbtSummary.attempted, cbtSummary.accuracyPercent ?: 0)
                        app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playSuccess(context)
                        app.omkar.lockedin.nativeui.habits.AchievementEngine.onMockCompleted(context, cbtSummary.accuracyPercent ?: 0)
                    }
                    onSessionLogged()
                }
            }
        }
    }

    val handleDismiss: () -> Unit = {
        val cur = activeSession
        if (cur != null && !cur.isSubmitted) {
            val now = SystemClock.elapsedRealtime()
            scope.launch(Dispatchers.IO) {
                CbtSessionStore.saveActiveSession(context, cur, now)
            }
        }
        onDismiss()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = ObsidianBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = 14.dp, end = 14.dp, top = Dimens.space2, bottom = Dimens.space3)
        ) {
            // Header bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Quiz, contentDescription = null, tint = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright) // decorative
                    Column {
                        Text(
                            text = "Exam Arena • CBT 2.0",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                currentSession == null -> "Real PYQ & Blueprint Simulator"
                                currentSession.isSubmitted -> "Autopsy & Repair Plan"
                                else -> currentSession.blueprintId.label
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (currentSession?.isSubmitted == true) EmeraldFocus else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    if (currentSession != null && !currentSession.isSubmitted) {
                        val hrs = remainingSeconds / 3600
                        val mins = (remainingSeconds % 3600) / 60
                        val secs = remainingSeconds % 60
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(if (remainingSeconds < 600) CrimsonAlert.copy(alpha = 0.2f) else SlateElevated)
                                .border(
                                    1.dp,
                                    if (remainingSeconds < 600) CrimsonAlert else SlateBorder,
                                    RoundedCornerShape(Dimens.radiusSm)
                                )
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.space1)
                        ) {
                            Icon(
                                Icons.Rounded.Timer,
                                contentDescription = null, // decorative
                                tint = if (remainingSeconds < 600) CrimsonAlert else AmberStreak,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "%02d:%02d:%02d".format(hrs, mins, secs),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (remainingSeconds < 600) CrimsonAlert else TextPrimary
                            )
                        }
                        Button(
                            onClick = { showSubmitConfirm = true },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldFocus),
                            shape = RoundedCornerShape(Dimens.radiusSm)
                        ) {
                            Text(stringResource(R.string.pyq_submit), color = ObsidianBg, fontWeight = FontWeight.Bold, style = LockedInTypography.bodySmall)
                        }
                    }
                    IconButton(onClick = handleDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close CBT", tint = TextPrimary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when {
                isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright)
                    }
                }
                currentSession == null -> {
                    CbtLauncherLobby(
                        pyqBank = pyqBank,
                        resumableSession = resumableSession,
                        history = history,
                        selectedBlueprint = selectedBlueprint,
                        selectedSubject = selectedSubject,
                        selectedChapter = selectedChapter,
                        onSelectBlueprint = { selectedBlueprint = it },
                        onSelectSubject = {
                            selectedSubject = it
                            selectedChapter = "All"
                        },
                        onSelectChapter = { selectedChapter = it },
                        onResume = {
                            resumableSession?.let { activeSession = it }
                        },
                        onDiscardResume = {
                            resumableSession = null
                            scope.launch(Dispatchers.IO) { CbtSessionStore.clearActiveSession(context) }
                        },
                        onStartTest = {
                            val newSession = CbtSessionStore.buildSessionFromQuestions(
                                blueprint = selectedBlueprint,
                                questions = pyqBank,
                                subjectFilter = selectedSubject,
                                chapterFilter = selectedChapter,
                                seed = System.currentTimeMillis(),
                                nowElapsedMs = SystemClock.elapsedRealtime()
                            )
                            activeSession = newSession
                            resumableSession = null
                            scope.launch(Dispatchers.IO) {
                                CbtSessionStore.saveActiveSession(context, newSession, SystemClock.elapsedRealtime())
                            }
                        }
                    )
                }
                currentSession.isSubmitted -> {
                    CbtAutopsyView(
                        session = currentSession,
                        history = history,
                        onSelfGrade = { qNum, correct ->
                            activeSession = CbtSessionStore.setSelfGrade(currentSession, qNum, correct)
                        },
                        onToggleSillyMistake = { qNum ->
                            activeSession = CbtSessionStore.toggleSillyMistake(currentSession, qNum)
                        },
                        onToggleConfident = { qNum ->
                            activeSession = CbtSessionStore.toggleConfident(currentSession, qNum)
                        },
                        onLaunchRepairDrill = { bp, chapter ->
                            val drill = CbtSessionStore.buildSessionFromQuestions(
                                blueprint = bp,
                                questions = pyqBank,
                                chapterFilter = chapter,
                                seed = System.currentTimeMillis(),
                                nowElapsedMs = SystemClock.elapsedRealtime()
                            )
                            activeSession = drill
                        },
                        onOpenMistakeRevision = {
                            onDismiss()
                            onOpenMistakeRevision()
                        },
                        onStartNewTest = { activeSession = null },
                        onDone = onDismiss
                    )
                }
                else -> {
                    CbtActiveRunner(
                        session = currentSession,
                        showAllPalette = showAllPalette,
                        onToggleShowAllPalette = { showAllPalette = !showAllPalette },
                        onUpdateSession = { activeSession = it }
                    )
                }
            }
        }
    }

    if (showSubmitConfirm && currentSession != null) {
        val summary = CbtSessionStore.computeSummary(currentSession)
        GlassAlertDialog(
            onDismissRequest = { showSubmitConfirm = false },
            title = { Text(stringResource(R.string.cbt_submit_mock_q)) },
            text = {
                Text(
                    "Attempted: ${summary.attempted} / ${summary.totalQuestions}\n" +
                        "Marked for Review: ${summary.marked}\n" +
                        "Keyed questions auto-grade (+4/-1); wrongs log to Mistake Log & Revision Deck."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSubmitConfirm = false
                        doSubmit()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldFocus)
                ) {
                    Text(stringResource(R.string.cbt_submit_test), color = ObsidianBg, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitConfirm = false }) {
                    Text(stringResource(R.string.cbt_continue_test))
                }
            }
        )
    }
}

private data class QuadData(
    val defaultBlueprint: CbtBlueprintId,
    val questions: List<PyqQuestion>,
    val activeSession: CbtSessionState?,
    val history: List<CbtHistoryEntry>
)

@Composable
private fun CbtLauncherLobby(
    pyqBank: List<PyqQuestion>,
    resumableSession: CbtSessionState?,
    history: List<CbtHistoryEntry>,
    selectedBlueprint: CbtBlueprintId,
    selectedSubject: String,
    selectedChapter: String,
    onSelectBlueprint: (CbtBlueprintId) -> Unit,
    onSelectSubject: (String) -> Unit,
    onSelectChapter: (String) -> Unit,
    onResume: () -> Unit,
    onDiscardResume: () -> Unit,
    onStartTest: () -> Unit
) {
    val subjects = remember(pyqBank) {
        listOf("All") + pyqBank.map { it.subject }.distinct().sorted()
    }
    val chapters = remember(pyqBank, selectedSubject) {
        val pool = if (selectedSubject == "All") pyqBank else pyqBank.filter { it.subject.equals(selectedSubject, true) }
        listOf("All") + pool.map { it.chapter }.distinct().sorted()
    }
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Dimens.space4),
        verticalArrangement = Arrangement.spacedBy(Dimens.space3)
    ) {
        if (resumableSession != null && !resumableSession.isSubmitted) {
            item(key = "resume_card") {
                val remMin = (resumableSession.remainingSeconds() / 60).coerceAtLeast(0)
                val attempted = resumableSession.questions.count { it.selectedOption != null }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusLg))
                        .background(LocalLockedInPalette.current.surface)
                        .border(1.5.dp, AmberStreak, RoundedCornerShape(Dimens.radiusLg))
                        .padding(Dimens.space4),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Resume In-Progress Test",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = AmberStreak
                    )
                    Text(
                        text = "${resumableSession.title} • $attempted/${resumableSession.questions.size} answered • ${remMin}m left",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onResume,
                            colors = ButtonDefaults.buttonColors(containerColor = AmberStreak),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = ObsidianBg, modifier = Modifier.size(16.dp)) // decorative
                            Spacer(Modifier.width(4.dp))
                            Text("Resume", color = ObsidianBg, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = onDiscardResume) {
                            Text("Discard", color = TextSecondary)
                        }
                    }
                }
            }
        }

        item(key = "blueprint_picker") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusLg))
                    .background(LocalLockedInPalette.current.surface)
                    .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusLg))
                    .padding(Dimens.space4),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Select Exam Blueprint",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "${pyqBank.size} banked + imported PYQs ready offline. Missing slots fall back to OMR.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CbtBlueprintId.entries.forEach { bp ->
                        FilterChip(
                            selected = selectedBlueprint == bp,
                            onClick = { onSelectBlueprint(bp) },
                            label = { Text(bp.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                if (selectedBlueprint in listOf(CbtBlueprintId.DRILL_15, CbtBlueprintId.DRILL_30, CbtBlueprintId.DRILL_60)) {
                    Text(
                        text = "Subject Filter",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        subjects.forEach { subj ->
                            FilterChip(
                                selected = selectedSubject == subj,
                                onClick = { onSelectSubject(subj) },
                                label = { Text(subj, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    if (chapters.size > 1) {
                        Text(
                            text = "Chapter Filter",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            chapters.take(24).forEach { chap ->
                                FilterChip(
                                    selected = selectedChapter == chap,
                                    onClick = { onSelectChapter(chap) },
                                    label = { Text(chap, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onStartTest,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LocalLockedInPalette.current.primary),
                    shape = RoundedCornerShape(Dimens.radiusMd)
                ) {
                    Text("Start ${selectedBlueprint.shortLabel}", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (history.isNotEmpty()) {
            item(key = "trend_chart") {
                CbtTrendChartCard(history = history)
            }
            item(key = "history_title") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright, modifier = Modifier.size(18.dp)) // decorative
                    Text(
                        text = "Past Mock Tests (${history.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }
            }
            items(history.take(15), key = { "hist_${it.sessionId}" }) { item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusMd))
                        .background(LocalLockedInPalette.current.surface)
                        .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusMd))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = dateFmt.format(Date(item.timestampMs)),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    val scoreText = item.score?.let { "$it/${item.maxScore ?: 0}" } ?: "Ungraded"
                    val accText = item.accuracyPercent?.let { "$it%" } ?: "—"
                    Text(
                        text = "Score: $scoreText • Acc: $accText • ${item.attempted}/${item.totalQuestions} Qs • ${item.avgSecondsPerQuestion}s/Q",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldFocus
                    )
                    if (!item.weakestChapter.isNullOrBlank()) {
                        Text(
                            text = "Weakest: ${item.weakestChapter}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberStreak
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CbtActiveRunner(
    session: CbtSessionState,
    showAllPalette: Boolean,
    onToggleShowAllPalette: () -> Unit,
    onUpdateSession: (CbtSessionState) -> Unit
) {
    val activeQ = session.questions.getOrElse(session.currentQuestion - 1) { session.questions.first() }
    val cbtContext = LocalContext.current
    val tripwireTracker = remember(session.sessionId) {
        app.omkar.lockedin.nativeui.mistake.TripwireSessionTracker()
    }
    val tripwireDecision by androidx.compose.runtime.produceState<app.omkar.lockedin.nativeui.mistake.TripwireDecision?>(
        initialValue = null,
        key1 = activeQ.number,
        key2 = activeQ.expectedTrapMask
    ) {
        value = if (activeQ.expectedTrapMask == 0) {
            null
        } else {
            runCatching {
                val lockedInApp = cbtContext.applicationContext as? app.omkar.lockedin.Application ?: return@runCatching null
                app.omkar.lockedin.nativeui.mistake.MistakeDnaPipeline.evaluateTripwireFromLog(
                    dao = lockedInApp.getContainer().database.mistakeDnaDao(),
                    tracker = tripwireTracker,
                    expectedTrapMask = activeQ.expectedTrapMask
                )
            }.getOrNull()
        }
    }
    val sectionBounds = remember(session.sessionId, session.questions.size) {
        val list = mutableListOf<Triple<String, Int, Int>>()
        var startIdx = 0
        while (startIdx < session.questions.size) {
            val sec = session.questions[startIdx].sectionName
            var endIdx = startIdx
            while (endIdx + 1 < session.questions.size && session.questions[endIdx + 1].sectionName == sec) {
                endIdx++
            }
            list.add(Triple(sec, session.questions[startIdx].number, session.questions[endIdx].number))
            startIdx = endIdx + 1
        }
        list
    }

    // Section tabs with section timers
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
    ) {
        sectionBounds.forEach { (secName, startQ, endQ) ->
            val isActive = activeQ.sectionName == secName
            val secTime = session.sectionActiveSeconds[secName] ?: 0
            val secMin = secTime / 60
            val secSec = secTime % 60
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(if (isActive) app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryDim else SlateElevated)
                    .border(1.dp, if (isActive) app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright else SlateBorder, RoundedCornerShape(Dimens.radiusSm))
                    .hapticClickable { onUpdateSession(CbtSessionStore.selectQuestion(session, startQ)) }
                    .padding(horizontal = 10.dp, vertical = Dimens.space2),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$secName ($startQ-$endQ) • %02d:%02d".format(secMin, secSec),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright else TextSecondary,
                    maxLines = 1
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Dimens.space3)
    ) {
        // Active Question Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.radiusLg))
                .background(LocalLockedInPalette.current.surface)
                .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusLg))
                .padding(Dimens.space4),
            verticalArrangement = Arrangement.spacedBy(Dimens.space3)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Q${activeQ.number} of ${session.questions.size}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "${activeQ.subjectName} • ${activeQ.chapter} · ${activeQ.activeSeconds}s",
                    style = MaterialTheme.typography.labelSmall,
                    color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (activeQ.hasRichQuestion) {
                FormattedMarkdownAnswer(markdown = activeQ.prompt)
                tripwireDecision?.takeIf { it.shouldShow }?.let { decision ->
                    app.omkar.lockedin.nativeui.mistake.TripwireMicroChip(decision = decision)
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    activeQ.options.forEachIndexed { idx, optText ->
                        val letter = OPTION_LETTERS.getOrElse(idx) { "${idx + 1}" }
                        val selected = activeQ.selectedOption == letter
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(if (selected) EmeraldFocus.copy(alpha = 0.2f) else SlateElevated)
                                .border(
                                    1.5.dp,
                                    if (selected) EmeraldFocus else SlateBorder,
                                    RoundedCornerShape(Dimens.radiusSm)
                                )
                                .hapticClickable {
                                    val next = if (selected) null else letter
                                    onUpdateSession(CbtSessionStore.selectOption(session, activeQ.number, next))
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "$letter.",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) EmeraldFocus else app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright
                            )
                            InlineMarkdownLatexText(
                                text = optText,
                                textColor = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "OMR slot for Q${activeQ.number} (no banked question for this slot):",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OPTION_LETTERS.forEach { opt ->
                        val selected = activeQ.selectedOption == opt
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(if (selected) EmeraldFocus.copy(alpha = 0.22f) else SlateElevated)
                                .border(
                                    1.5.dp,
                                    if (selected) EmeraldFocus else SlateBorder,
                                    RoundedCornerShape(Dimens.radiusSm)
                                )
                                .hapticClickable {
                                    val next = if (selected) null else opt
                                    onUpdateSession(CbtSessionStore.selectOption(session, activeQ.number, next))
                                }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = opt,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) EmeraldFocus else TextPrimary
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
            ) {
                OutlinedButton(
                    onClick = {
                        onUpdateSession(CbtSessionStore.selectOption(session, activeQ.number, null))
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Text(stringResource(R.string.ai_clear), color = TextSecondary, style = LockedInTypography.bodySmall)
                }
                OutlinedButton(
                    onClick = {
                        val toggled = CbtSessionStore.toggleMarkForReview(session, activeQ.number)
                        val nextQ = if (activeQ.number < session.questions.size) activeQ.number + 1 else 1
                        onUpdateSession(CbtSessionStore.selectQuestion(toggled, nextQ))
                    },
                    modifier = Modifier.weight(1.3f),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Icon(
                        Icons.Rounded.Bookmark,
                        contentDescription = null, // decorative
                        tint = AmberStreak,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        if (activeQ.markedForReview) "Unmark" else "Mark & Next",
                        color = AmberStreak,
                        style = LockedInTypography.bodySmall
                    )
                }
                Button(
                    onClick = {
                        val nextQ = if (activeQ.number < session.questions.size) activeQ.number + 1 else 1
                        onUpdateSession(CbtSessionStore.selectQuestion(session, nextQ))
                    },
                    modifier = Modifier.weight(1.2f),
                    colors = ButtonDefaults.buttonColors(containerColor = LocalLockedInPalette.current.primary),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Text(stringResource(R.string.cbt_save_and_next), style = LockedInTypography.bodySmall, fontWeight = FontWeight.Bold)
                }
            }
        }

        // NTA Question Palette (section-scoped by default for 200Q NEET speed on Vivo Y33s)
        val paletteQuestions = remember(session.questions, activeQ.sectionName, showAllPalette) {
            if (showAllPalette || session.questions.size <= 75) {
                session.questions
            } else {
                session.questions.filter { it.sectionName == activeQ.sectionName }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.radiusLg))
                .background(LocalLockedInPalette.current.surface)
                .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusLg))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Question Palette (1–${session.questions.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                if (session.questions.size > 75) {
                    TextButton(onClick = onToggleShowAllPalette) {
                        Text(if (showAllPalette) "Section Only" else "Show All", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(Dimens.space1)
            ) {
                CbtQuestionStatus.entries.forEach { st ->
                    val c = statusColor(st)
                    val count = session.questions.count { it.status == st }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.space1)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(Dimens.radiusXs))
                                .background(c)
                        )
                        Text("${st.label}: $count", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                paletteQuestions.forEach { q ->
                    val bg = statusColor(q.status)
                    val isCur = q.number == session.currentQuestion
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(Dimens.radiusXs))
                            .background(bg.copy(alpha = if (q.status == CbtQuestionStatus.NOT_VISITED) 0.45f else 0.85f))
                            .border(
                                width = if (isCur) 2.dp else 1.dp,
                                color = if (isCur) Color.White else SlateBorder,
                                shape = RoundedCornerShape(Dimens.radiusXs)
                            )
                            .hapticClickable { onUpdateSession(CbtSessionStore.selectQuestion(session, q.number)) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${q.number}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

private fun statusColor(status: CbtQuestionStatus): Color = when (status) {
    CbtQuestionStatus.NOT_VISITED -> SlateElevated
    CbtQuestionStatus.NOT_ANSWERED -> CrimsonAlert
    CbtQuestionStatus.ANSWERED -> EmeraldFocus
    CbtQuestionStatus.MARKED_FOR_REVIEW -> AmberStreak
    CbtQuestionStatus.ANSWERED_AND_MARKED -> VividTokens.current.accentPrimary
}
