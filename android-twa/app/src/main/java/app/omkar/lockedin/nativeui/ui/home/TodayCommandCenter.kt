package app.omkar.lockedin.nativeui.ui.home

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.premiumPressScale
import app.omkar.lockedin.nativeui.ui.theme.staggeredFadeUp
import androidx.compose.ui.unit.sp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ai.AiRestClient
import app.omkar.lockedin.nativeui.ai.ByokVault
import app.omkar.lockedin.nativeui.ai.TutorMode
import app.omkar.lockedin.nativeui.data.ConceptOfTheDay
import app.omkar.lockedin.nativeui.data.ConceptOfTheDayEntry
import app.omkar.lockedin.nativeui.data.DailyMissionEngine
import app.omkar.lockedin.nativeui.data.FlashcardItem
import app.omkar.lockedin.nativeui.data.PyqBankStore
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.data.ExamModeLogic
import app.omkar.lockedin.nativeui.data.FocusGoalLogic
import app.omkar.lockedin.nativeui.data.ReadinessPredictor
import app.omkar.lockedin.nativeui.data.RecallBeforeTodayLogic
import app.omkar.lockedin.nativeui.data.RetentionLogic
import app.omkar.lockedin.nativeui.data.ReviewScheduler
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.data.TodaySnapshot
import app.omkar.lockedin.nativeui.data.StreakFreezeLogic
import app.omkar.lockedin.nativeui.data.WeakChapterNudgeLogic
import app.omkar.lockedin.core.design.VividTokens
import app.omkar.lockedin.nativeui.ui.insights.readinessColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.momentumPress
import java.util.Calendar
import java.util.Locale

/**
 * R1 Today command center. Additive on top of the existing Focus timer; every
 * mission routes back into an existing Focus/Study/Notes surface. Landscape
 * uses a two-column card row so long days never turn into a scroll fight.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayCommandCenter(
    today: TodaySnapshot,
    isLandscape: Boolean = false,
    reducedMotion: Boolean = false,
    onOpenMission: (DailyMissionEngine.Mission) -> Unit,
    onOpenSearch: () -> Unit = {},
    onOpenStudyLens: (TodaySnapshot.RecentNote) -> Unit = {},
    onOpenInsights: () -> Unit = {},
    onOpenMock: () -> Unit = {},
    onOpenRevisitChapter: (String, String) -> Unit = { _, _ -> },
    onDrillPattern: (String, String) -> Unit = { _, _ -> },
    onDismissPattern: () -> Unit = {},
    onStartBacklogChapter: (String, String) -> Unit = { _, _ -> },
    onDismissBacklog: () -> Unit = {},
    hasByokKey: Boolean = false,
    onExplainChapter: (String, String) -> Unit = { _, _ -> },
    onOpenNotesForSubject: (String) -> Unit = { _ -> },
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val palette = LocalLockedInPalette.current
    // C3: Vivid token overlay for Today accents (dark-first, WCAG AA checked).
    val vivid = VividTokens.current
    val isHindi = Locale.getDefault().language.startsWith("hi")
    val cardShape = RoundedCornerShape(Dimens.radiusMd)
    var recallState by remember { mutableStateOf(RecallBeforeTodayLogic.PromptState()) }
    var recallDismissed by remember { mutableStateOf(false) }
    var warmupIds by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val repo = (ctx.applicationContext as? app.omkar.lockedin.Application)
                    ?.getContainer()?.pyqAttemptRepository ?: return@runCatching emptyList()
                val samples = repo.getAll().map {
                    app.omkar.lockedin.nativeui.data.WarmupLogic.AttemptSample(
                        questionId = it.questionId,
                        correct = it.correct,
                        timestampMs = it.timestampMs
                    )
                }
                app.omkar.lockedin.nativeui.data.WarmupLogic.pickWarmupQuestionIds(
                    attempts = samples,
                    duePyqWrongIds = emptySet()
                )
            }.getOrDefault(emptyList())
        }
        warmupIds = loaded
    }

    LaunchedEffect(today.dueCards, recallDismissed) {
        if (recallDismissed || today.dueCards <= 0) {
            recallState = RecallBeforeTodayLogic.dismiss(recallState)
            return@LaunchedEffect
        }
        val enabled = RecallBeforeTodayLogic.isEnabled(ctx)
        if (!enabled) {
            recallState = RecallBeforeTodayLogic.dismiss(recallState)
            return@LaunchedEffect
        }
        val firstDue = withContext(Dispatchers.IO) {
            runCatching {
                RevisionDeckStore.loadAllDecks(ctx)
                    .asSequence()
                    .flatMap { deck -> ReviewScheduler.dueCards(deck.cards).asSequence() }
                    .firstOrNull()
            }.getOrNull()
        }
        recallState = RecallBeforeTodayLogic.initialState(enabled, today.dueCards, firstDue)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(SlateElevated.copy(alpha = 0.72f))
            .border(1.dp, SlateBorder.copy(alpha = 0.55f), cardShape)
            .padding(if (isLandscape) 12.dp else 14.dp)
    ) {
        // Milestone H2: Exam Day Companion (F2)
        val dayMode = app.omkar.lockedin.nativeui.data.ExamDayLogic.modeFor(today.daysToExam)
        if (dayMode == app.omkar.lockedin.nativeui.data.ExamDayLogic.DayState.EXAM_DAY) {
            var breathingRunning by remember { mutableStateOf(false) }
            var breathingSecondsLeft by remember {
                mutableIntStateOf(app.omkar.lockedin.nativeui.data.ExamDayLogic.BREATHING_MINUTES * 60)
            }
            LaunchedEffect(breathingRunning) {
                while (breathingRunning && breathingSecondsLeft > 0) {
                    kotlinx.coroutines.delay(1000L)
                    breathingSecondsLeft -= 1
                }
                if (breathingSecondsLeft <= 0) breathingRunning = false
            }
            Text(
                text = app.omkar.lockedin.nativeui.data.ExamDayLogic.HEADLINE_EXAM_DAY,
                style = MaterialTheme.typography.headlineSmall,
                color = EmeraldFocus,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = app.omkar.lockedin.nativeui.data.ExamDayLogic.RULE_NO_NEW_CONTENT,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
            Spacer(Modifier.height(10.dp))
            val mins = breathingSecondsLeft / 60
            val secs = breathingSecondsLeft % 60
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(EmeraldFocus.copy(alpha = 0.12f))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Breathing Timer",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "%d:%02d remaining · 4s in, 4s out".format(mins, secs),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Button(onClick = {
                    if (breathingSecondsLeft <= 0) {
                        breathingSecondsLeft = app.omkar.lockedin.nativeui.data.ExamDayLogic.BREATHING_MINUTES * 60
                    }
                    breathingRunning = !breathingRunning
                }) {
                    Text(if (breathingRunning) "Pause" else "Start")
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onOpenInsights,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Open Formula Bank quick-list")
            }
            return@Column
        }
        if (dayMode == app.omkar.lockedin.nativeui.data.ExamDayLogic.DayState.POST_EXAM_WEEK) {
            val prefs = remember(ctx) {
                ctx.getSharedPreferences(app.omkar.lockedin.nativeui.data.StudyHistoryStore.PREFS_NAME, android.content.Context.MODE_PRIVATE)
            }
            val feedbackKey = remember(today.examLabel) {
                app.omkar.lockedin.nativeui.data.ExamDayLogic.feedbackPrefKey(today.examLabel)
            }
            var savedRating by remember { mutableIntStateOf(prefs.getInt(feedbackKey, 0)) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright.copy(alpha = 0.12f))
                    .border(1.dp, app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright.copy(alpha = 0.35f), RoundedCornerShape(Dimens.radiusSm))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = app.omkar.lockedin.nativeui.data.ExamDayLogic.HEADLINE_POST_EXAM,
                    style = MaterialTheme.typography.labelLarge,
                    color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (savedRating > 0) "Feedback saved ($savedRating/5). Take a breather." else app.omkar.lockedin.nativeui.data.ExamDayLogic.PROMPT_FEEDBACK,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..5).forEach { rating ->
                        OutlinedButton(onClick = {
                            val clamped = app.omkar.lockedin.nativeui.data.ExamDayLogic.clampRating(rating)
                            savedRating = clamped
                            prefs.edit().putInt(feedbackKey, clamped).apply()
                        }) { Text("$rating") }
                    }
                }
            }
        }
        val promptCard = recallState.card
        // Milestone L9 & L10: Proactive Sensei Weekly Plan + Cross-day Pattern card.
        var senseiPlanVisible by remember { mutableStateOf(true) }
        val senseiPlan = remember(ctx, today.dueCards, today.daysToExam, today.streakDays, senseiPlanVisible) {
            if (!senseiPlanVisible) null else {
                val input = app.omkar.lockedin.nativeui.data.StudentContextLogic.Input(
                    weakChapters = emptyList(),
                    streak = app.omkar.lockedin.nativeui.data.StudentContextLogic.Streak(today.streakDays, today.streakDays),
                    daysToExam = today.daysToExam
                )
                app.omkar.lockedin.nativeui.data.ProactiveSenseiLogic.loadOrGenerate(
                    context = ctx,
                    input = input,
                    dueCardsCount = today.dueCards
                )
            }
        }
        if (senseiPlan != null && senseiPlan.items.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(SlateElevated.copy(alpha = 0.85f))
                    .border(1.dp, EmeraldFocus.copy(alpha = 0.35f), RoundedCornerShape(Dimens.radiusSm))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "This week: ${senseiPlan.items.joinToString(", ") { it.title }}",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        app.omkar.lockedin.nativeui.data.ProactiveSenseiLogic.dismissCurrentWeek(ctx)
                        senseiPlanVisible = false
                    }) {
                        Text("Dismiss", style = MaterialTheme.typography.labelSmall)
                    }
                }
                senseiPlan.items.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            if (item.reason.isNotBlank()) {
                                Text(item.reason, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                        TextButton(onClick = {
                            if (item.type == "review" || item.type == "exam_countdown") onOpenInsights()
                            else onOpenInsights()
                        }) {
                            Text(item.cta, style = MaterialTheme.typography.labelMedium, color = EmeraldFocus)
                        }
                    }
                }
            }
        }

        var patternDismissedToday by remember(ctx) {
            mutableStateOf(app.omkar.lockedin.nativeui.data.PatternDetectorLogic.isDismissedToday(ctx))
        }
        val detectedPattern = remember(ctx, today.streakDays, patternDismissedToday) {
            if (patternDismissedToday || !app.omkar.lockedin.nativeui.data.SenseiPreferences.load(ctx).patternsEnabled) {
                null
            } else {
                val dailyMap = app.omkar.lockedin.nativeui.data.StudyHistoryStore.getDailyMinutesMap(ctx)
                val lastActive = dailyMap.entries.filter { it.value > 0 }.maxOfOrNull { it.key }
                val daysSince = if (lastActive != null) {
                    val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                    val lastMs = runCatching { fmt.parse(lastActive)?.time }.getOrNull()
                    if (lastMs != null) ((System.currentTimeMillis() - lastMs) / 86_400_000L).toInt().coerceAtLeast(0) else 0
                } else 0
                val input = app.omkar.lockedin.nativeui.data.PatternDetectorInput(
                    streakLostDaysAgo = if (today.streakDays == 0 && daysSince >= 2) daysSince else 0
                )
                app.omkar.lockedin.nativeui.data.PatternDetectorLogic.detectHighestPriority(input)
            }
        }
        if (detectedPattern != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(AmberStreak.copy(alpha = 0.12f))
                    .border(1.dp, AmberStreak.copy(alpha = 0.35f), RoundedCornerShape(Dimens.radiusSm))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = detectedPattern.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    app.omkar.lockedin.nativeui.data.PatternDetectorLogic.dismissToday(ctx)
                    patternDismissedToday = true
                }) {
                    Text("Got it", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // Milestone H4: Burnout Meter (F4) — daily check-in + 3-day high-burnout trend card.
        val burnoutPrefs = remember(ctx) {
            ctx.getSharedPreferences(app.omkar.lockedin.nativeui.data.StudyHistoryStore.PREFS_NAME, android.content.Context.MODE_PRIVATE)
        }
        val todayKeyBurnout = remember { app.omkar.lockedin.nativeui.data.StudyHistoryStore.todayKey() }
        val burnoutKey = remember(todayKeyBurnout) { app.omkar.lockedin.nativeui.data.BurnoutMeterLogic.prefKeyFor(todayKeyBurnout) }
        val burnoutDismissKey = remember(todayKeyBurnout) { "${burnoutKey}_dismissed" }
        var burnoutSaved by remember { mutableIntStateOf(burnoutPrefs.getInt(burnoutKey, -1)) }
        var burnoutDismissed by remember { mutableStateOf(burnoutPrefs.getBoolean(burnoutDismissKey, false)) }
        var manuallyFried by remember { mutableStateOf(app.omkar.lockedin.nativeui.data.BurnoutMeterLogic.isManuallyFried(burnoutPrefs)) }
        var showBreakMusicSheet by remember { mutableStateOf(false) }
        val recentBurnoutScores = remember(burnoutSaved) {
            val cal = java.util.Calendar.getInstance()
            val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            (2 downTo 0).mapNotNull { daysAgo ->
                val c = (cal.clone() as java.util.Calendar).apply { add(java.util.Calendar.DAY_OF_YEAR, -daysAgo) }
                val score = burnoutPrefs.getInt(app.omkar.lockedin.nativeui.data.BurnoutMeterLogic.prefKeyFor(fmt.format(c.time)), -1)
                if (score >= 0) score else null
            }
        }
        val burnoutReport = remember(recentBurnoutScores) {
            app.omkar.lockedin.nativeui.data.BurnoutMeterLogic.computeReport(recentBurnoutScores)
        }
        if (burnoutSaved < 0 && !burnoutDismissed) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(palette.surface2.copy(alpha = 0.9f))
                    .border(1.dp, palette.border.copy(alpha = 0.7f), RoundedCornerShape(Dimens.radiusSm))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = app.omkar.lockedin.nativeui.data.BurnoutMeterLogic.PROMPT_TITLE,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(onClick = {
                        burnoutDismissed = true
                        burnoutPrefs.edit().putBoolean(burnoutDismissKey, true).apply()
                    }) { Text("Dismiss", style = MaterialTheme.typography.labelSmall) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(2, 4, 6, 8, 10).forEach { score ->
                        OutlinedButton(
                            onClick = {
                                val clamped = app.omkar.lockedin.nativeui.data.BurnoutMeterLogic.clampScore(score)
                                burnoutSaved = clamped
                                burnoutPrefs.edit().putInt(burnoutKey, clamped).apply()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("$score", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val next = !manuallyFried
                            manuallyFried = next
                            app.omkar.lockedin.nativeui.data.BurnoutMeterLogic.setManuallyFried(burnoutPrefs, next)
                            if (next) {
                                burnoutSaved = 9
                                burnoutPrefs.edit().putInt(burnoutKey, 9).apply()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(app.omkar.lockedin.nativeui.data.BurnoutMeterLogic.FRIED_LABEL, style = MaterialTheme.typography.labelSmall)
                    }
                    Button(
                        onClick = { showBreakMusicSheet = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(app.omkar.lockedin.nativeui.data.BurnoutMeterLogic.TAKE_BREAK_LABEL, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        } else if (burnoutReport.showWarning || manuallyFried) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(palette.error.copy(alpha = 0.12f))
                    .border(1.dp, palette.error.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusSm))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (manuallyFried) "Break mode active — timers softened. Take it easy." else app.omkar.lockedin.nativeui.data.BurnoutMeterLogic.WARNING_COPY,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.error,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showBreakMusicSheet = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(app.omkar.lockedin.nativeui.data.BurnoutMeterLogic.TAKE_BREAK_LABEL, style = MaterialTheme.typography.labelSmall)
                    }
                    if (manuallyFried) {
                        OutlinedButton(
                            onClick = {
                                manuallyFried = false
                                app.omkar.lockedin.nativeui.data.BurnoutMeterLogic.setManuallyFried(burnoutPrefs, false)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("I'm back", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        if (showBreakMusicSheet) {
            app.omkar.lockedin.nativeui.ui.audio.MusicShortcutsDialog(
                onDismiss = { showBreakMusicSheet = false }
            )
        }
        if (recallState.visible && promptCard != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(palette.primary.copy(alpha = 0.12f))
                    .border(1.dp, palette.primaryBright.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusSm))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Quick Recall · ${promptCard.subject}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primaryBright,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(onClick = {
                        recallDismissed = true
                        recallState = RecallBeforeTodayLogic.dismiss(recallState)
                    }) {
                        Text("Skip", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Text(
                    text = promptCard.front,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (recallState.revealed) {
                    Text(
                        text = promptCard.back.ifBlank { "(No answer saved yet)" },
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldFocus,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            recallDismissed = true
                            recallState = RecallBeforeTodayLogic.dismiss(recallState)
                        }) { Text("Got it") }
                        OutlinedButton(onClick = {
                            recallDismissed = true
                            recallState = RecallBeforeTodayLogic.dismiss(recallState)
                            val reviewMission = today.missions.firstOrNull {
                                it.type == DailyMissionEngine.MissionType.REVIEW
                            }
                            if (reviewMission != null) {
                                onOpenMission(reviewMission)
                            } else {
                                onOpenInsights()
                            }
                        }) { Text("Missed") }
                    }
                } else {
                    OutlinedButton(onClick = {
                        recallState = RecallBeforeTodayLogic.reveal(recallState)
                    }) { Text("Reveal") }
                }
            }
        }
        if (warmupIds.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusMd))
                    .background(SlateElevated)
                    .border(1.dp, SlateBorder.copy(alpha = 0.55f), RoundedCornerShape(Dimens.radiusMd))
                    .semantics { role = Role.Button }
                    .clickable(role = Role.Button, onClickLabel = "Start warmup questions") {
                        onOpenMission(
                            DailyMissionEngine.Mission(
                                id = "warmup_pyq_3",
                                type = DailyMissionEngine.MissionType.PYQ_PRACTICE,
                                title = "${warmupIds.size}-question warmup — 2 min",
                                titleHi = "${warmupIds.size}-प्रश्न वार्मअप — 2 मिनट",
                                reason = "Wrong attempts from the last 30 days",
                                reasonHi = "पिछले 30 दिनों के गलत प्रयास",
                                estimateMinutes = 2,
                                score = 95,
                                target = warmupIds.joinToString(",")
                            )
                        )
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isHindi) "${warmupIds.size}-प्रश्न वार्मअप — 2 मिनट" else "${warmupIds.size}-question warmup — 2 min",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isHindi) "पिछले 30 दिनों के गलत प्रश्नों से" else "From wrong attempts in the last 30 days",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                Text(
                    text = if (isHindi) "शुरू करें →" else "Start →",
                    style = MaterialTheme.typography.labelMedium,
                    color = vivid.deepFocus,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        val dynamicGreeting = remember(today.streakDays, today.daysToExam, today.minutesToday) {
            app.omkar.lockedin.nativeui.data.DynamicGreetingLogic.computeGreeting(
                hourOfDay = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY),
                streakDays = today.streakDays,
                daysToExam = today.daysToExam,
                minutesToday = today.minutesToday
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dynamicGreeting.uppercase(),
                    style = app.omkar.lockedin.nativeui.ui.theme.AuroraTypographyTokens.OverlineStyle,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.today_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(vivid.warmingStreak.copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                app.omkar.lockedin.nativeui.ui.theme.AnimatedCounter(
                    value = today.streakDays,
                    format = { "${it}d" },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = vivid.warmingStreak
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .border(1.dp, EmeraldFocus.copy(alpha = 0.5f), RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = today.examHeadline,
                style = MaterialTheme.typography.labelSmall,
                color = EmeraldFocus,
                fontWeight = FontWeight.Medium
            )
        }
        Spacer(Modifier.height(8.dp))
        // v3.3.0.4 Group 3: Compact Body tile (wellness streak separate from study streak).
        var bodyRefreshTick by remember { mutableIntStateOf(0) }
        var wellnessStreak by remember { mutableIntStateOf(0) }
        var todayBodyXp by remember { mutableStateOf<Int?>(null) }
        var showBodyCheckInSheet by remember { mutableStateOf(false) }
        var showBodyDetailSheet by remember { mutableStateOf(false) }
        LaunchedEffect(bodyRefreshTick) {
            wellnessStreak = app.omkar.lockedin.nativeui.data.BodyRepository.computeWellnessStreak(ctx)
            todayBodyXp = app.omkar.lockedin.nativeui.data.BodyRepository.getByDate(
                ctx,
                app.omkar.lockedin.nativeui.data.BodyLogic.todayDateKey()
            )?.xpAwarded
        }
        val wellnessColor = if (wellnessStreak >= 3) EmeraldFocus else TextSecondary
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.radiusSm))
                .background(SlateElevated)
                .semantics { role = Role.Button }
                .clickable(role = Role.Button, onClickLabel = "Open wellness details") { showBodyDetailSheet = true }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = wellnessColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.body_wellness_streak, wellnessStreak),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = wellnessColor
                )
                todayBodyXp?.let { xp ->
                    Text(
                        text = "· " + stringResource(R.string.body_today_xp, xp),
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldFocus,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            if (todayBodyXp == null) {
                Text(
                    text = stringResource(R.string.body_checkin_cta),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .semantics { role = Role.Button }
                        .clickable(role = Role.Button, onClickLabel = "Open body check-in") { showBodyCheckInSheet = true }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        if (showBodyCheckInSheet) {
            app.omkar.lockedin.nativeui.ui.body.BodyCheckInSheet(
                onDismiss = { showBodyCheckInSheet = false },
                onSaved = { _, _ -> bodyRefreshTick++ }
            )
        }
        if (showBodyDetailSheet) {
            app.omkar.lockedin.nativeui.ui.body.BodyDetailSheet(
                onDismiss = { showBodyDetailSheet = false },
                onDataChanged = { bodyRefreshTick++ }
            )
        }
        // Milestone D1: Exam Mode auto-degrade countdown + daily mock reminder.
        if (ExamModeLogic.isExamModeActive(today.daysToExam)) {
            Text(
                text = ExamModeLogic.countdownHeadline(today.daysToExam, today.examLabel),
                style = MaterialTheme.typography.labelMedium,
                color = vivid.error,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 2.dp)
            )
            if (today.showMockReminder) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(vivid.error.copy(alpha = 0.12f))
                        .border(1.dp, vivid.error.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusSm))
                        .clickable(onClick = onOpenMock)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Mock test today?",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Start",
                        style = MaterialTheme.typography.labelMedium,
                        color = vivid.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        // Milestone D2: chapter revisit nudge (top 3, oldest first).
        if (today.revisitSuggestions.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright.copy(alpha = 0.10f))
                    .border(1.dp, app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright.copy(alpha = 0.35f), RoundedCornerShape(Dimens.radiusSm))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.today_revisit_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                today.revisitSuggestions.forEach { suggestion ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { role = Role.Button }
                            .clickable(role = Role.Button, onClickLabel = "Revisit chapter") { onOpenRevisitChapter(suggestion.subject, suggestion.chapter) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(
                                R.string.today_revisit_row,
                                suggestion.chapter,
                                suggestion.daysAgo
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = stringResource(R.string.today_revisit_action),
                            style = MaterialTheme.typography.labelSmall,
                            color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        // Milestone D5: weekly mistake-pattern drill card.
        today.patternSuggestion?.let { pattern ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(AmberStreak.copy(alpha = 0.10f))
                    .border(1.dp, AmberStreak.copy(alpha = 0.40f), RoundedCornerShape(Dimens.radiusSm))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(
                        R.string.pattern_spotter_summary,
                        pattern.count,
                        pattern.subject
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = stringResource(R.string.pattern_spotter_later),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        modifier = Modifier
                            .clickable(onClick = onDismissPattern)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    Text(
                        text = stringResource(R.string.pattern_spotter_drill),
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberStreak,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .semantics { role = Role.Button }
                            .clickable(role = Role.Button, onClickLabel = "Drill error pattern") { onDrillPattern(pattern.subject, pattern.chapter) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
        // Milestone D11: Sunday Backlog Buster card.
        if (today.backlogBusterChapters.isNotEmpty()) {
            val weakest = today.backlogBusterChapters.first()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright.copy(alpha = 0.10f))
                    .border(1.dp, app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright.copy(alpha = 0.40f), RoundedCornerShape(Dimens.radiusSm))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.backlog_buster_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = today.backlogBusterChapters.joinToString(", ") { it.chapter },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.backlog_buster_later),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        modifier = Modifier
                            .clickable(onClick = onDismissBacklog)
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                    Text(
                        text = stringResource(
                            R.string.backlog_buster_start,
                            weakest.chapter
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .semantics { role = Role.Button }
                            .clickable(role = Role.Button, onClickLabel = "Start backlog chapter") { onStartBacklogChapter(weakest.subject, weakest.chapter) }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }
            }
        }
        // Milestone D12: weekly focus goal progress (adaptive target).
        if (today.weeklyGoalTargetMinutes > 0) {
            val pct = FocusGoalLogic.progressPercent(
                today.weeklyGoalStudiedMinutes,
                today.weeklyGoalTargetMinutes
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(SlateElevated.copy(alpha = 0.6f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.focus_goal_week_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = stringResource(
                            R.string.focus_goal_progress,
                            FocusGoalLogic.formatHours(today.weeklyGoalStudiedMinutes),
                            FocusGoalLogic.formatHours(today.weeklyGoalTargetMinutes),
                            pct
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldFocus,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                LinearProgressIndicator(
                    progress = { pct / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = EmeraldFocus,
                    trackColor = SlateBorder.copy(alpha = 0.3f)
                )
            }
        }
        RetentionLogic.streakVisibilityLine(today.streakDays)?.let { line ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = line,
                    style = MaterialTheme.typography.labelSmall,
                    color = vivid.warmingStreak,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Share",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .semantics {
                            role = Role.Button
                            contentDescription = "Share streak"
                        }
                        .clickable(role = Role.Button, onClickLabel = "Share streak") {
                            val shareText = app.omkar.lockedin.nativeui.data.ShareInRouter.streakShareText(today.streakDays)
                            val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_TEXT, shareText)
                            }
                            runCatching {
                                ctx.startActivity(android.content.Intent.createChooser(sendIntent, "Share streak"))
                            }
                        }
                        .padding(start = 8.dp)
                )
            }
        }
        // E6: 3-question warmup card when past-wrong questions exist.
        if (today.weakChapterStats.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(cardShape)
                    .background(SlateElevated.copy(alpha = 0.7f))
                    .border(1.dp, SlateBorder, cardShape)
                    .semantics { role = Role.Button }
                    .clickable(role = Role.Button, onClickLabel = "Drill weakest chapter") {
                        val firstWeak = today.weakChapterStats.first()
                        onDrillPattern(firstWeak.subject, firstWeak.chapter)
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "3-question warmup — 2 min",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary
                )
                Text(
                    text = "Start",
                    style = MaterialTheme.typography.labelMedium,
                    color = EmeraldFocus
                )
            }
        }

        // E4: visible streak-freeze shield progress (no icon, no progress bar, 12sp).
        val freezeState = StreakFreezeLogic.load(ctx)
        StreakFreezeLogic.shieldProgressLine(freezeState.available, freezeState.cleanDays)?.let { shield ->
            Text(
                text = shield,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                color = vivid.recovery,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 1.dp)
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.radiusSm))
                .background(SlateBorder.copy(alpha = 0.18f))
                .clickable(onClick = onOpenSearch)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = stringResource(R.string.today_search),
                tint = palette.primaryBright,
                modifier = Modifier.padding(end = 8.dp)
            )
            Text(
                text = stringResource(R.string.today_search),
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(10.dp))
        if (today.missions.isEmpty()) {
            Text(
                text = stringResource(R.string.today_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        } else {
            val cols = if (isLandscape) 2 else 1
            val missionRows = today.missions.chunked(cols)
            missionRows.forEachIndexed { rowIdx, row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEachIndexed { colIdx, mission ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .staggeredFadeUp(rowIdx * cols + colIdx)
                                .clip(cardShape)
                                .background(SlateBorder.copy(alpha = 0.14f))
                                .momentumPress(reducedMotion = reducedMotion)
                                .semantics { role = Role.Button }
                                .clickable(role = Role.Button, onClickLabel = "Open mission") { onOpenMission(mission) }
                                .padding(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (isHindi) mission.titleHi else mission.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                // C11: weak-chapter auto-nudge badge + tooltip.
                                val weakStat = if (mission.type == DailyMissionEngine.MissionType.WEAK_CHAPTER) {
                                    today.weakChapterStats.firstOrNull {
                                        it.chapter.isNotBlank() && (mission.title.contains(it.chapter) || mission.titleHi.contains(it.chapter))
                                    } ?: today.weakChapterStats.firstOrNull()
                                } else null
                                if (weakStat != null && WeakChapterNudgeLogic.shouldShow(weakStat.accuracyPercent, weakStat.attempted)) {
                                    TooltipBox(
                                        tooltip = {
                                            PlainTooltip {
                                                Text(WeakChapterNudgeLogic.tooltip(weakStat.accuracyPercent, weakStat.attempted))
                                            }
                                        },
                                        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                                        state = rememberTooltipState()
                                    ) {
                                        Text(
                                            text = WeakChapterNudgeLogic.BADGE,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = vivid.error,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(vivid.error.copy(alpha = 0.16f))
                                                .padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                // Milestone D6: chapter-level AI explain, only with a BYOK key.
                                if (weakStat != null && hasByokKey) {
                                    Text(
                                        text = stringResource(R.string.today_explain_chapter),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .semantics { role = Role.Button }
                                            .clickable(role = Role.Button, onClickLabel = "Explain chapter") { onExplainChapter(weakStat.subject, weakStat.chapter) }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (isHindi) mission.reasonHi else mission.reason,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                maxLines = if (isLandscape) 2 else 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = stringResource(R.string.today_minutes, mission.estimateMinutes),
                                style = MaterialTheme.typography.labelMedium,
                                color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        val review = today.missions.firstOrNull { it.type == DailyMissionEngine.MissionType.REVIEW }
        val weak = today.missions.firstOrNull { it.type == DailyMissionEngine.MissionType.WEAK_CHAPTER }
        val pyq = today.missions.firstOrNull { it.type == DailyMissionEngine.MissionType.PYQ_PRACTICE }
        if (review != null || weak != null || pyq != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                review?.let {
                    CtaChip(stringResource(R.string.today_reviews_due, today.dueCards)) { onOpenMission(it) }
                }
                weak?.let {
                    CtaChip(stringResource(R.string.today_weak_chapter)) { onOpenMission(it) }
                }
                pyq?.let {
                    CtaChip(stringResource(R.string.today_pyq)) { onOpenMission(it) }
                }
            }
        }

        today.syllabusCompletionPct?.let { pct ->
            val next = today.nextUncoveredChapter?.let { chapter ->
                val subject = today.nextUncoveredChapterSubject?.let { " ($it)" }.orEmpty()
                " · next: $chapter$subject"
            }.orEmpty()
            Text(
                text = "JEE Main: ${pct.toInt()}% covered$next",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        today.readinessPct?.let { rPct ->
            val hint = today.readinessHint?.let { " · $it" }.orEmpty()
            val tierColor = readinessColor(ReadinessPredictor.tierFor(rPct))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenInsights)
                    .padding(top = 4.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Am I ready? $rPct%$hint",
                    style = MaterialTheme.typography.labelMedium,
                    color = tierColor,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        today.recentNotes.forEach { note ->
            OutlinedButton(
                onClick = { onOpenStudyLens(note) },
                shape = RoundedCornerShape(Dimens.radiusSm),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "page ${note.page + 1} • ${note.text.take(40).ifBlank { "(empty)" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (!isLandscape) {
            DailyQuestsCompactStrip(
                streakDays = today.streakDays,
                hasByokKey = hasByokKey,
                onPracticeConcept = onOpenRevisitChapter,
                onOpenConceptNotes = { subject, _ -> onOpenNotesForSubject(subject) }
            )
        }
    }
}

@Composable
private fun DailyQuestsCompactStrip(
    streakDays: Int,
    hasByokKey: Boolean = false,
    onPracticeConcept: (String, String) -> Unit = { _, _ -> },
    onOpenConceptNotes: (String, String) -> Unit = { _, _ -> }
) {
    val ctx = LocalContext.current
    val haptics = app.omkar.lockedin.nativeui.haptics.rememberLockedInHaptics()
    var refreshTick by remember { mutableIntStateOf(0) }
    val progress = remember(refreshTick) {
        app.omkar.lockedin.nativeui.data.DailyQuestStore.readProgress(ctx)
    }
    val quests = remember(progress) {
        app.omkar.lockedin.nativeui.data.DailyQuestEngine.evaluateQuests(progress)
    }
    val nextMilestone = remember(streakDays) {
        app.omkar.lockedin.nativeui.data.DailyQuestEngine.nextStreakMilestone(streakDays)
    }
    var questsExpanded by remember { mutableStateOf(false) }
    var showQuestTick by remember { mutableStateOf(false) }
    LaunchedEffect(showQuestTick) {
        if (showQuestTick) {
            kotlinx.coroutines.delay(1200L)
            showQuestTick = false
        }
    }
    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                role = Role.Button
                stateDescription = if (questsExpanded) "Expanded" else "Collapsed"
            }
            .clickable(role = Role.Button, onClickLabel = "Toggle daily quests") { questsExpanded = !questsExpanded }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (questsExpanded) "Daily Quests ▾" else "Daily Quests ▸",
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold
        )
        if (showQuestTick) {
            app.omkar.lockedin.nativeui.ui.theme.SuccessTick(modifier = Modifier.size(20.dp))
        }
    }
    if (questsExpanded) {
    Spacer(Modifier.height(4.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        quests.forEach { item ->
            val bg = when {
                item.claimed -> EmeraldFocus.copy(alpha = 0.14f)
                item.completed -> AmberStreak.copy(alpha = 0.18f)
                else -> SlateBorder.copy(alpha = 0.18f)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(bg)
                    .clickable(enabled = item.completed && !item.claimed) {
                        if (app.omkar.lockedin.nativeui.data.EconomyAndPetStore.claimDailyQuestReward(ctx, item.quest)) {
                            haptics.confirm()
                            showQuestTick = true
                            refreshTick++
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Text(
                    text = item.quest.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        item.claimed -> "Claimed"
                        item.completed -> "Tap +${item.quest.rewardCoins}c"
                        else -> "${item.progress}/${item.target}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.completed && !item.claimed) AmberStreak else TextMuted,
                    maxLines = 1
                )
            }
        }
    }
    }

    ConceptOfTheDayCard(
        hasByokKey = hasByokKey,
        onPractice = onPracticeConcept,
        onOpenNotes = onOpenConceptNotes
    )

    nextMilestone?.let { ms ->
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Next milestone: ${ms}d",
            style = MaterialTheme.typography.labelSmall,
            color = AmberStreak
        )
    }
}

internal const val CONCEPT_DAY_PREFS = "concept_of_day_prefs"
internal fun conceptDayDismissKey(dateKey: String): String = "concept_day_dismissed_$dateKey"

@Composable
private fun ConceptOfTheDayCard(
    hasByokKey: Boolean,
    onPractice: (String, String) -> Unit,
    onOpenNotes: (String, String) -> Unit
) {
    val ctx = LocalContext.current
    val palette = LocalLockedInPalette.current
    val dateKey = remember { StudyHistoryStore.todayKey() }
    val dayOfYear = remember { Calendar.getInstance().get(Calendar.DAY_OF_YEAR) }
    val prefs = remember(ctx) { ctx.getSharedPreferences(CONCEPT_DAY_PREFS, Context.MODE_PRIVATE) }
    var dismissed by remember(dateKey) {
        mutableStateOf(prefs.getBoolean(conceptDayDismissKey(dateKey), false))
    }
    var entry by remember(dateKey) {
        mutableStateOf(ConceptOfTheDay.loadCached(prefs, dateKey))
    }

    LaunchedEffect(dateKey, dismissed, hasByokKey) {
        if (dismissed) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            val classConfig = app.omkar.lockedin.nativeui.data.ClassLevelFilter.readConfig(ctx)
            val cached = ConceptOfTheDay.loadCached(prefs, dateKey)?.takeIf {
                app.omkar.lockedin.nativeui.data.ClassLevelFilter.isChapterVisible(it.subject, it.chapter, classConfig)
            }
            val base = cached ?: run {
                val chapters = runCatching {
                    app.omkar.lockedin.nativeui.data.ClassLevelFilter.filterQuestions(
                        PyqBankStore.loadBundled(ctx), classConfig
                    ).map { it.subject to it.chapter }.distinct()
                }.getOrDefault(emptyList())
                ConceptOfTheDay.buildFallback(dateKey, dayOfYear, chapters).also {
                    ConceptOfTheDay.saveCached(prefs, it)
                }
            }
            val finalEntry = if (cached == null) {
                val config = runCatching { ByokVault.getConfigAsync(ctx) }.getOrNull() ?: app.omkar.lockedin.nativeui.ai.ByokConfig()
                val isOnline = !app.omkar.lockedin.nativeui.data.OfflineStateManager.isOffline.value
                val isSignedIn = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser != null }.getOrDefault(false)
                val route = app.omkar.lockedin.nativeui.ai.SenseiRouter.selectRoute(
                    hasByokKey = hasByokKey && config.isConfigured,
                    isSignedIn = isSignedIn,
                    isOnline = isOnline
                )
                if (route != app.omkar.lockedin.nativeui.ai.SenseiRouter.Route.OFFLINE_FALLBACK) {
                    val contextBlock = runCatching {
                        app.omkar.lockedin.nativeui.ai.SenseiContextAssembler.loadLiveBlock(ctx)
                    }.getOrDefault("")
                    val prompt = "Explain the core concept of ${base.chapter} (${base.subject}) in at most 3 concise lines for exam revision."
                    val resp = runCatching {
                        app.omkar.lockedin.nativeui.ai.SenseiRouter.solveDoubtWithFallback(
                            context = ctx,
                            config = config,
                            streamName = StudyHistoryStore.getExamLabel(ctx).ifBlank { "JEE Main" },
                            subject = base.subject,
                            mode = TutorMode.QUICK_FORMULA,
                            question = prompt,
                            studentContextSummary = contextBlock.takeIf { it.isNotBlank() }
                        )
                    }.getOrNull()
                    val text = resp?.takeIf { it.ok }?.text?.trim().orEmpty()
                    if (text.isNotBlank()) {
                        base.copy(summary = text).also { ConceptOfTheDay.saveCached(prefs, it) }
                    } else base
                } else base
            } else base
            val (front, back) = ConceptOfTheDay.toFlashcardPair(finalEntry)
            runCatching {
                RevisionDeckStore.addAutoCard(
                    context = ctx,
                    deckId = "concept_day",
                    card = FlashcardItem(
                        deckId = "concept_day",
                        subject = finalEntry.subject,
                        front = front,
                        back = back,
                        sourceTag = "Concept of the Day",
                        sourceId = "concept_day_$dateKey",
                        sourceType = ConceptOfTheDay.SOURCE_TYPE
                    ),
                    deckTitle = "Concept of the Day",
                    deckSubject = "All"
                )
            }
            finalEntry
        }
        entry = loaded
    }

    val current = entry ?: return
    if (dismissed) return

    Spacer(Modifier.height(8.dp))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .premiumPressScale()
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(palette.primary.copy(alpha = 0.08f))
            .border(1.dp, palette.primary.copy(alpha = 0.25f), RoundedCornerShape(Dimens.radiusSm))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Concept of the Day — ${current.chapter}",
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Dismiss",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                modifier = Modifier
                    .semantics {
                        role = Role.Button
                        contentDescription = "Dismiss concept of the day"
                    }
                    .clickable(role = Role.Button, onClickLabel = "Dismiss") {
                        prefs.edit().putBoolean(conceptDayDismissKey(dateKey), true).apply()
                        dismissed = true
                    }
                    .padding(start = 8.dp)
            )
        }
        Text(
            text = current.summary,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CtaChip(label = "Practice") {
                onPractice(current.subject, current.chapter)
            }
            CtaChip(label = "Notes") {
                onOpenNotes(current.subject, current.chapter)
            }
            CtaChip(label = "Share") {
                val shareText = app.omkar.lockedin.nativeui.data.ShareInRouter.conceptOfTheDayShareText(
                    title = current.chapter,
                    chapter = current.subject,
                    summary = current.summary
                )
                val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_TEXT, shareText)
                }
                runCatching {
                    ctx.startActivity(android.content.Intent.createChooser(sendIntent, "Share concept"))
                }
            }
        }
    }
}

/** Compact landscape variant: three tap targets, no scroll, one viewport row. */
@Composable
fun TodayMissionsStrip(
    today: TodaySnapshot,
    reducedMotion: Boolean = false,
    onOpenMission: (DailyMissionEngine.Mission) -> Unit,
    modifier: Modifier = Modifier
) {
    val isHindi = Locale.getDefault().language.startsWith("hi")
    val shape = RoundedCornerShape(Dimens.radiusMd)
    Column(
        modifier = modifier
            .clip(shape)
            .background(SlateElevated.copy(alpha = 0.72f))
            .border(1.dp, SlateBorder.copy(alpha = 0.55f), shape)
            .padding(8.dp)
    ) {
        Text(
            text = stringResource(R.string.today_three),
            style = MaterialTheme.typography.labelMedium,
            color = EmeraldFocus
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            today.missions.take(3).forEachIndexed { index, mission ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .staggeredFadeUp(index)
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(SlateBorder.copy(alpha = 0.16f))
                        .momentumPress(reducedMotion = reducedMotion)
                        .semantics { role = Role.Button }
                        .clickable(role = Role.Button, onClickLabel = "Open mission") { onOpenMission(mission) }
                        .padding(6.dp)
                ) {
                    Text(
                        text = if (isHindi) mission.titleHi else mission.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.today_minutes, mission.estimateMinutes),
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldFocus
                    )
                }
            }
        }
    }
}

@Composable
private fun CtaChip(label: String, onClick: () -> Unit) {
    val palette = LocalLockedInPalette.current
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = palette.primaryBright,
        modifier = Modifier
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(VividTokens.Dark.deepFocus.copy(alpha = 0.14f))
            .momentumPress()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    )
}
