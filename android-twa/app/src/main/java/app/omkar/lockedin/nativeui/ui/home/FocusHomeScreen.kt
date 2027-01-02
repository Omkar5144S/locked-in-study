package app.omkar.lockedin.nativeui.ui.home

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog
import app.omkar.lockedin.CrashLogger
import app.omkar.lockedin.nativeui.haptics.rememberLockedInHaptics
import app.omkar.lockedin.nativeui.ui.theme.Dimens

import app.omkar.lockedin.nativeui.ui.theme.LockedInColors

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import app.omkar.lockedin.nativeui.haptics.Haptics
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.motion.Motion
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import kotlin.collections.LinkedHashMap
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import app.omkar.lockedin.nativeui.ui.theme.GlassModalBottomSheet
import app.omkar.lockedin.nativeui.ui.theme.DisplayTimerStyle
import app.omkar.lockedin.nativeui.ui.theme.landscapeTimerTextStyle
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.material.icons.rounded.Share
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.DailyMissionEngine
import app.omkar.lockedin.nativeui.data.ChapterExplainStore
import app.omkar.lockedin.nativeui.data.ChapterWeakness
import app.omkar.lockedin.nativeui.data.SessionStarterLogic
import app.omkar.lockedin.nativeui.data.StarterSuggestion
import app.omkar.lockedin.nativeui.data.EconomyState
import app.omkar.lockedin.nativeui.data.AiMentorLogic
import app.omkar.lockedin.nativeui.data.MistakeErrorClass
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.data.PyqBankStore
import app.omkar.lockedin.nativeui.data.TodaySnapshot
import app.omkar.lockedin.nativeui.data.LastSessionResumeLogic
import app.omkar.lockedin.nativeui.data.ParkingLotLogic
import app.omkar.lockedin.nativeui.data.AdaptiveBreakLogic
import app.omkar.lockedin.nativeui.data.FloatingPillLogic
import app.omkar.lockedin.nativeui.data.VoiceCaptureHelper
import app.omkar.lockedin.nativeui.data.VoiceCaptureLogic
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import app.omkar.lockedin.nativeui.data.StudentContextRepository
import app.omkar.lockedin.core.design.VividTokens
import app.omkar.lockedin.nativeui.data.ReportCardFormat
import app.omkar.lockedin.nativeui.data.RetentionLogic
import app.omkar.lockedin.nativeui.data.WeeklyReport
import app.omkar.lockedin.nativeui.data.WeeklyReportCardRenderer
import app.omkar.lockedin.nativeui.data.YouTubeStudyLogic
import app.omkar.lockedin.nativeui.data.FlashcardItem
import app.omkar.lockedin.nativeui.data.RevisionDeck
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.ui.ai.mastery.FlashcardDraft
import app.omkar.lockedin.nativeui.ui.ai.mastery.NotesStudyLens
import android.widget.Toast
import app.omkar.lockedin.nativeui.ui.theme.WindowWidthTier
import app.omkar.lockedin.nativeui.ui.theme.adaptiveLayoutMetrics
import app.omkar.lockedin.nativeui.ui.theme.tabular
import app.omkar.lockedin.nativeui.adaptive.LocalWindowSize
import app.omkar.lockedin.nativeui.ui.theme.windowWidthTier
import app.omkar.lockedin.nativeui.ui.theme.GeometricFocusOrb
import app.omkar.lockedin.nativeui.ui.focus.FocusReplayDialog
import app.omkar.lockedin.nativeui.ui.theme.AmberDim
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.EmeraldDim
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.tactilePressResistance
import app.omkar.lockedin.nativeui.ui.theme.tactileStaggeredEntrance
import androidx.core.net.toUri

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FocusHomeScreen(
    uiState: FocusUiState,
    economyState: EconomyState = EconomyState(),
    onSelectMode: (FocusMode) -> Unit,
    onSelectPreset: (FocusPreset) -> Unit = {},
    onAdjustCustomMinutes: (Int) -> Unit,
    onAdjustDurationMinutes: (Int) -> Unit = {},
    onSubjectChange: (String) -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onToggleStrictMode: (Boolean) -> Unit,
    onToggleAllowYouTube: (Boolean) -> Unit = {},
    onToggleAllowPw: (Boolean) -> Unit = {},
    onToggleBlockShorts: (Boolean) -> Unit = {},
    onToggleFloatingHud: (Boolean) -> Unit = {},
    onOpenAppPicker: () -> Unit = {},
    onRefreshPermissions: () -> Unit = {},
    onOpenLeaderboard: () -> Unit = {},
    onFeedOrCheerPet: () -> Unit = {},
    onOpenStore: () -> Unit = {},
    onLogQuestionLap: () -> Unit = {},
    onFlagMistake: (String, MistakeErrorClass) -> Unit = { _, _ -> },
    onToggleLectureSession: (Boolean) -> Unit = {},
    onLogLectureCheckpoint: () -> Unit = {},
    onStartPowerBreak: (Int) -> Unit = {},
    onResumeSameSubjectFromBreak: () -> Unit = {},
    onSkipPowerBreak: () -> Unit = {},
    onSetCustomFocusMinutes: (Int) -> Unit = {},
    onSetCustomBreakMinutes: (Int) -> Unit = {},
    onSetBreaksPerSessionLimit: (Int) -> Unit = {},
    onEmergencyExitStrictSession: (String) -> Unit = {},
    onOpenNotebook: () -> Unit = {},
    onLaunchCbtMock: () -> Unit = {},
    onContinueLecture: (String) -> Unit = {},
    microGoal: String = "",
    today: TodaySnapshot = TodaySnapshot(),
    onOpenSearch: () -> Unit = {},
    onOpenDailyPyq: () -> Unit = {},
    onOpenStudyTab: () -> Unit = {},
    onOpenUsage: () -> Unit = {},
    onOpenRevisitChapter: (String, String) -> Unit = { _, _ -> },
    onDrillPattern: (String, String) -> Unit = { _, _ -> },
    onDismissPattern: () -> Unit = {},
    onStartBacklogChapter: (String, String) -> Unit = { _, _ -> },
    onDismissBacklog: () -> Unit = {},
    onAcceptStreakRecovery: () -> Unit = {},
    onDismissStreakRecovery: () -> Unit = {},
    onDismissReplay: () -> Unit = {},
    // Milestone C6/C7 callbacks.
    onResumeFromChip: (String, Int) -> Unit = { _, _ -> },
    onAcceptGraceResume: () -> Unit = {},
    onDismissGraceResume: () -> Unit = {},
    hasByokKey: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val haptics = rememberLockedInHaptics()
    val context = LocalContext.current
    val reportScope = rememberCoroutineScope()
    // R5: ask for notifications only when a focus session actually starts.
    val notificationPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { }
    var showQuickStartSheet by remember { mutableStateOf(false) }
    val launchFocusWithPermission: () -> Unit = {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.POST_NOTIFICATIONS
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        onStartOrResume()
    }
    val startWithNotificationPermission: () -> Unit = {
        if (!uiState.isRunning && !uiState.isPaused && !uiState.isPowerBreak) {
            showQuickStartSheet = true
        } else {
            launchFocusWithPermission()
        }
    }
    val onOpenMission: (DailyMissionEngine.Mission) -> Unit = { mission ->
        haptics.confirm()
        when {
            mission.target == "focus" -> startWithNotificationPermission()
            mission.target == "review" -> onOpenStudyTab()
            mission.target.startsWith("pyq") -> onOpenDailyPyq()
            mission.target.startsWith("note:") -> onOpenNotebook()
            else -> onOpenStudyTab()
        }
    }
    var showPermissionsSheet by remember { mutableStateOf(false) }
    var showMistakeDialog by remember { mutableStateOf(false) }
    var mistakeNoteInput by remember { mutableStateOf("") }
    var selectedErrorClass by remember { mutableStateOf(MistakeErrorClass.CONCEPT) }
    var showStrictCommitmentDialog by remember { mutableStateOf(false) }
    var showEmergencyExitDialog by remember { mutableStateOf(false) }
    var emergencyExitInput by remember { mutableStateOf("") }
    // R2: Study Lens over today's recent notebook pages.
    var showStudyLens by remember { mutableStateOf(false) }
    var currentStudyLensNote by remember { mutableStateOf<TodaySnapshot.RecentNote?>(null) }
    val reducedMotion = LocalReducedMotion.current
    val focusView = androidx.compose.ui.platform.LocalView.current
    val focusLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var isFocusResumed by remember(focusLifecycleOwner) {
        mutableStateOf(
            focusLifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
        )
    }
    DisposableEffect(focusLifecycleOwner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, event ->
            isFocusResumed = when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> true
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE, androidx.lifecycle.Lifecycle.Event.ON_STOP -> false
                else -> isFocusResumed
            }
        }
        focusLifecycleOwner.lifecycle.addObserver(obs)
        onDispose { focusLifecycleOwner.lifecycle.removeObserver(obs) }
    }

    // S1: keep Activity window screen on while focus session is active (not paused),
    // honoring `keep_screen_on_during_focus` (default true) and 30s background grace period (C7).
    val focusPrefs = remember(context) {
        context.getSharedPreferences(FocusViewModel.PREFS_NAME, android.content.Context.MODE_PRIVATE)
    }
    var keepScreenOnPref by remember(focusPrefs) {
        mutableStateOf(
            focusPrefs.getBoolean(
                app.omkar.lockedin.nativeui.focus.KeepScreenOnLogic.PREF_KEY,
                app.omkar.lockedin.nativeui.focus.KeepScreenOnLogic.DEFAULT_ENABLED
            )
        )
    }
    var bgStartedAtMs by remember { mutableStateOf<Long?>(null) }
    val hostLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(focusPrefs, hostLifecycleOwner) {
        val prefListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
            if (key == app.omkar.lockedin.nativeui.focus.KeepScreenOnLogic.PREF_KEY) {
                keepScreenOnPref = sp.getBoolean(
                    app.omkar.lockedin.nativeui.focus.KeepScreenOnLogic.PREF_KEY,
                    app.omkar.lockedin.nativeui.focus.KeepScreenOnLogic.DEFAULT_ENABLED
                )
            }
        }
        focusPrefs.registerOnSharedPreferenceChangeListener(prefListener)
        val lifecycleObserver = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE,
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                    if (bgStartedAtMs == null) bgStartedAtMs = System.currentTimeMillis()
                }
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                    bgStartedAtMs = null
                }
                else -> Unit
            }
        }
        hostLifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            focusPrefs.unregisterOnSharedPreferenceChangeListener(prefListener)
            hostLifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        }
    }
    // T4: Timer-based grace expiry so FLAG_KEEP_SCREEN_ON clears at exactly 30s in background
    // without waiting for another recomposition (e.g. multi-window split-screen).
    var bgGraceExpired by remember { mutableStateOf(false) }
    LaunchedEffect(bgStartedAtMs) {
        bgGraceExpired = false
        val started = bgStartedAtMs ?: return@LaunchedEffect
        val remaining = app.omkar.lockedin.nativeui.focus.KeepScreenOnLogic.BACKGROUND_GRACE_MS -
            (System.currentTimeMillis() - started)
        if (remaining > 0L) {
            kotlinx.coroutines.delay(remaining)
        }
        bgGraceExpired = true
    }
    val backgroundElapsedMs = when {
        bgGraceExpired -> app.omkar.lockedin.nativeui.focus.KeepScreenOnLogic.BACKGROUND_GRACE_MS
        else -> bgStartedAtMs?.let { System.currentTimeMillis() - it } ?: 0L
    }
    val shouldKeepScreenOn = app.omkar.lockedin.nativeui.focus.KeepScreenOnLogic.shouldKeepScreenOn(
        isFocusing = uiState.isRunning,
        isPaused = uiState.isPaused,
        settingEnabled = keepScreenOnPref,
        backgroundElapsedMs = backgroundElapsedMs
    )
    DisposableEffect(shouldKeepScreenOn, context) {
        val window = (context as? android.app.Activity)?.window
        if (shouldKeepScreenOn) {
            window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // ---- Milestone C6: last-session resume chip ----
    val resumeTodayKey = remember { StudyHistoryStore.todayKey() }
    var lastSessionSnapshot by remember { mutableStateOf<LastSessionResumeLogic.LastSession?>(null) }
    var resumeChipDismissed by remember(resumeTodayKey) { mutableStateOf(false) }
    var resumeRefreshTickState by remember { mutableIntStateOf(0) }
    LaunchedEffect(uiState.sessionJustCompleted, uiState.todayFocusMinutes, resumeRefreshTickState) {
        lastSessionSnapshot = runCatching { LastSessionResumeLogic.readLast(context) }.getOrNull()
        resumeChipDismissed = LastSessionResumeLogic.isDismissedToday(context, resumeTodayKey)
    }

    // ---- Milestone C8: session-scoped distraction parking lot ----
    val parkingSessionId = uiState.sessionId.ifBlank { "draft" }
    var parkingThoughts by remember(parkingSessionId, uiState.sessionJustCompleted) {
        mutableStateOf(runCatching { ParkingLotLogic.load(context, parkingSessionId) }.getOrDefault(emptyList()))
    }
    var showParkingSheet by remember { mutableStateOf(false) }
    var parkingDraft by remember { mutableStateOf("") }
    var showParkingReview by remember { mutableStateOf(false) }
    var parkingSummaryDismissed by remember(parkingSessionId, uiState.sessionJustCompleted) { mutableStateOf(false) }
    // v3.6.6 G2: Room-persisted distracting thoughts (survive app kill / completion / reboot).
    var dbParkedThoughts by remember { mutableStateOf<List<app.omkar.lockedin.data.db.FocusParkedThoughtEntity>>(emptyList()) }
    var unreviewedPastThoughts by remember { mutableStateOf<List<app.omkar.lockedin.data.db.FocusParkedThoughtEntity>>(emptyList()) }
    var showPastThoughtsReview by remember { mutableStateOf(false) }
    var inlineThoughtDraft by remember { mutableStateOf("") }
    var thoughtDbRefreshTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(parkingSessionId, uiState.sessionJustCompleted, uiState.isPaused, thoughtDbRefreshTick) {
        val db = (context.applicationContext as? app.omkar.lockedin.Application)?.getContainer()?.database ?: return@LaunchedEffect
        val allUnreviewed = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { app.omkar.lockedin.nativeui.data.FocusParkedThoughtsManager.loadAllUnreviewed(db) }
                .getOrDefault(emptyList())
        }
        dbParkedThoughts = allUnreviewed.filter { it.sessionId == parkingSessionId }
        unreviewedPastThoughts = allUnreviewed.filter { it.sessionId != parkingSessionId }
    }
    var adaptiveBreakDismissed by remember(parkingSessionId, uiState.sessionJustCompleted) { mutableStateOf(false) }
    var debriefDismissed by remember(parkingSessionId, uiState.sessionJustCompleted) { mutableStateOf(false) }

    // ---- Milestone C14: 1-tap floating action pill ----
    var pillExpanded by remember { mutableStateOf(false) }
    var pillDialogTitle by remember { mutableStateOf<String?>(null) }
    var pillResultText by remember { mutableStateOf<String?>(null) }
    var pillLoading by remember { mutableStateOf(false) }
    val pillHasByok = hasByokKey
    var explainChapterTitle by remember { mutableStateOf<String?>(null) }
    var explainChapterBody by remember { mutableStateOf<String?>(null) }
    var explainChapterLoading by remember { mutableStateOf(false) }
    var showWhatNowSheet by remember { mutableStateOf(false) }
    var whatNowLoading by remember { mutableStateOf(false) }
    var whatNowSuggestion by remember { mutableStateOf<StarterSuggestion?>(null) }
    // Milestone E1: Session templates state.
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var savedTemplates by remember { mutableStateOf<List<app.omkar.lockedin.data.db.SessionTemplateEntity>>(emptyList()) }
    var showSaveTemplateDialog by remember { mutableStateOf(false) }
    var templateNameDraft by remember { mutableStateOf("") }
    var pillDumpDraft by remember { mutableStateOf("") }
    var showPillDumpDialog by remember { mutableStateOf(false) }
    // Milestone H3 (E10 UI): 5s voice capture into mistake log.
    var isVoiceRecording by remember { mutableStateOf(false) }
    var activeVoiceCapture by remember { mutableStateOf<VoiceCaptureHelper.ActiveCapture?>(null) }
    var showVoicePermissionDialog by remember { mutableStateOf(false) }
    val pillScope = rememberCoroutineScope()
    fun beginVoiceCapture() {
        if (isVoiceRecording) {
            activeVoiceCapture?.stopNow()
            activeVoiceCapture = null
            isVoiceRecording = false
            return
        }
        isVoiceRecording = true
        val subj = uiState.subjectTag.ifBlank { "General" }
        val capture = VoiceCaptureHelper.startTimedCapture(context) { transcript, audioPath ->
            isVoiceRecording = false
            activeVoiceCapture = null
            pillScope.launch {
                val outcome = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    VoiceCaptureHelper.persistOutcome(
                        context = context,
                        subject = subj,
                        hasPermission = true,
                        transcript = transcript,
                        audioPath = audioPath
                    )
                }
                Toast.makeText(context, outcome.message, Toast.LENGTH_SHORT).show()
            }
        }
        activeVoiceCapture = capture
        pillScope.launch {
            kotlinx.coroutines.delay(VoiceCaptureLogic.MAX_DURATION_MS)
            if (isVoiceRecording && activeVoiceCapture === capture) {
                capture.stopNow()
            }
        }
    }
    val voicePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginVoiceCapture()
        } else {
            showVoicePermissionDialog = true
        }
    }
    val pillContainer = remember(context) {
        (context.applicationContext as? app.omkar.lockedin.Application)?.getContainer()
    }

    LaunchedEffect(uiState.sessionJustCompleted) {
        if (uiState.sessionJustCompleted) haptics.timerComplete()
    }

    // D6: chapter-level AI explain with a 24h cache; hidden without a BYOK key.
    val onExplainChapter: (String, String) -> Unit = { subject, chapter ->
        explainChapterTitle = "$subject · $chapter"
        val cached = ChapterExplainStore.get(context, subject, chapter)
        if (cached != null) {
            explainChapterBody = cached
            explainChapterLoading = false
        } else {
            explainChapterBody = null
            explainChapterLoading = true
            pillScope.launch {
                val text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        val container = pillContainer
                            ?: return@runCatching "AI unavailable. Try again."
                        val contextText = container.studentContextRepository.asSystemContext()
                        val response = container.byokClient.callExplainChapter(chapter, subject, contextText)
                        val body = response.getOrNull()?.trim().orEmpty()
                        if (body.isNotBlank()) {
                            ChapterExplainStore.put(context, subject, chapter, body)
                            body
                        } else {
                            response.exceptionOrNull()?.message ?: "AI unavailable. Try again."
                        }
                    }.getOrDefault("AI unavailable. Try again.")
                }
                explainChapterBody = text
                explainChapterLoading = false
            }
        }
    }

    // D8: AI starter when a key exists, deterministic local fallback otherwise.
    val openWhatNow: () -> Unit = {
        showWhatNowSheet = true
        val local = SessionStarterLogic.localFallback(
            weakChapters = today.weakChapterStats.map {
                ChapterWeakness(it.chapter, it.subject, it.accuracyPercent)
            },
            subjectRecencyDays = today.subjectRecencyDays
        )
        if (!pillHasByok) {
            whatNowSuggestion = local
            whatNowLoading = false
        } else {
            whatNowSuggestion = null
            whatNowLoading = true
            pillScope.launch {
                val ai = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        val container = pillContainer ?: return@runCatching null
                        container.byokClient
                            .callSessionStarter(container.studentContextRepository.asSystemContext())
                            .getOrNull()
                    }.getOrNull()
                }
                whatNowSuggestion = ai ?: local
                whatNowLoading = false
            }
        }
    }

    val replaySummary = uiState.lastSessionReplay
    if (replaySummary != null) {
        FocusReplayDialog(
            summary = replaySummary,
            onDismiss = onDismissReplay
        )
    }

    LaunchedEffect(uiState.questionLapCueToken) {
        if (uiState.questionLapCueToken > 0) {
            haptics.longPress()
        }
    }

    var resumeRefreshTick by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var currentDayKey by remember { mutableStateOf(StudyHistoryStore.todayKey()) }
    var currentDateMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        resumeRefreshTick++
        resumeRefreshTickState++
        val now = System.currentTimeMillis()
        val key = StudyHistoryStore.todayKey()
        if (key != currentDayKey) {
            currentDayKey = key
            currentDateMillis = now
        }
        onRefreshPermissions()
    }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000L)
            val now = System.currentTimeMillis()
            val key = StudyHistoryStore.todayKey()
            if (key != currentDayKey) {
                currentDayKey = key
                currentDateMillis = now
            }
        }
    }
    // Milestone C7: background grace-period prompt on foreground return.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        // ViewModel PO uses HostLifecycle; onPause path in NativeMainActivity records timestamp.
        resumeRefreshTickState++
    }
    val youtubePrefs = remember(context) { context.getSharedPreferences("youtube_study", android.content.Context.MODE_PRIVATE) }
    val lastVideoId = remember(resumeRefreshTick) { YouTubeStudyLogic.lastWatchedId(youtubePrefs) }
    val lastVideoTitle = remember(resumeRefreshTick) { YouTubeStudyLogic.lastWatchedTitle(youtubePrefs) }
    val dailyPyqAnswered = remember(resumeRefreshTick) { PyqBankStore.isDailyAnsweredToday(context) }
    val crashLogRecent by produceState(initialValue = false, key1 = context) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            CrashLogger.getLastCrashDateWithinDays(context, 1) != null
        }
    }
    var crashLogDismissed by remember { mutableStateOf(false) }

    // Smooth GPU ring interpolation across 1Hz ViewModel ticks (read in Draw phase)
    var lastPowerBreak by remember { mutableStateOf(uiState.isPowerBreak) }
    val phaseChanged = lastPowerBreak != uiState.isPowerBreak
    LaunchedEffect(uiState.isPowerBreak) {
        if (lastPowerBreak != uiState.isPowerBreak) {
            Haptics.confirm(focusView)
            lastPowerBreak = uiState.isPowerBreak
        }
    }
    // Minute-boundary haptic tick (only while timer running & screen resumed)
    val currentMinuteBucket = (uiState.elapsedMs / 60_000L).toInt()
    var lastTickMinute by remember { mutableIntStateOf(currentMinuteBucket) }
    LaunchedEffect(currentMinuteBucket, uiState.isRunning, isFocusResumed) {
        if (uiState.isRunning && isFocusResumed && currentMinuteBucket > lastTickMinute && currentMinuteBucket > 0) {
            Haptics.select(focusView)
        }
        lastTickMinute = currentMinuteBucket
    }
    // Session complete celebration haptic
    var lastCompleteFlag by remember { mutableStateOf(uiState.sessionJustCompleted) }
    LaunchedEffect(uiState.sessionJustCompleted) {
        if (uiState.sessionJustCompleted && !lastCompleteFlag) {
            Haptics.celebrate(focusView)
        }
        lastCompleteFlag = uiState.sessionJustCompleted
    }
    val animatedProgressState = animateFloatAsState(
        targetValue = uiState.progress,
        animationSpec = when {
            reducedMotion -> snap()
            phaseChanged -> Motion.springSnappy
            else -> Motion.springGentle
        },
        label = "focus_ring_progress"
    )
    val windowSize = LocalWindowSize.current
    val screenWidthDp = windowSize.widthDp
    val screenHeightDp = windowSize.heightDp
    val widthTier = windowWidthTier(screenWidthDp)
    val metrics = adaptiveLayoutMetrics(screenWidthDp)
    val isLandscape = windowSize.useNavRail ||
        app.omkar.lockedin.nativeui.ui.shell.WorkspaceLayoutPolicy
            .shouldUseLandscapeCommandCenter(screenWidthDp, screenHeightDp)
    val useSplitView = ZenLandscapePolicy.shouldUseSplitView(screenWidthDp)
    val effectiveReducedMotion = reducedMotion || ZenLandscapePolicy.shouldReduceEffectsInLandscape(isLandscape)
    var zenLandscapeEnabled by remember {
        mutableStateOf(ZenLandscapePolicy.isEnabled(context))
    }
    // v3.5.12 G3: requestedOrientation hook lifted to NativeMainActivity so the toggle applies globally.

    if (showQuickStartSheet) {
        QuickFocusSubjectSheet(
            currentTag = uiState.subjectTag,
            streamSubjects = uiState.streamSubjects,
            focusMinutes = if (uiState.mode == FocusMode.Custom) {
                uiState.customMinutes
            } else {
                ((uiState.totalDurationMs / 60_000L).toInt()).coerceAtLeast(1)
            },
            breakMinutes = uiState.customBreakMinutes,
            breaksPerSessionLimit = uiState.breaksPerSessionLimit,
            onConfirmStart = { subject, focusMins, breakMins, breaksLimit ->
                onSubjectChange(subject)
                onSetCustomFocusMinutes(focusMins)
                onSetCustomBreakMinutes(breakMins)
                onSetBreaksPerSessionLimit(breaksLimit)
                showQuickStartSheet = false
                launchFocusWithPermission()
            },
            onDismiss = { showQuickStartSheet = false }
        )
    }
    if (ZenLandscapePolicy.shouldShowLandscapeDashboard(isLandscape, screenWidthDp, zenLandscapeEnabled)) {
        val currentLocale = java.util.Locale.getDefault()
        val currentDateLabel = remember(currentDayKey, currentDateMillis, currentLocale) {
            FocusBreakPolicy.formatLandscapeDateDay(currentDateMillis, currentLocale)
        }
        Box(modifier = modifier.fillMaxSize()) {
            LandscapeDashboard(
                uiState = uiState,
                reducedMotion = effectiveReducedMotion,
                microGoal = microGoal,
                today = today,
                onOpenMission = onOpenMission,
                lastVideoId = lastVideoId,
                lastVideoTitle = lastVideoTitle,
                onSelectPreset = onSelectPreset,
                onUpdateSubjectTag = onSubjectChange,
                onStartOrResume = { startWithNotificationPermission() },
                onPause = onPause,
                onAcceptStreakRecovery = onAcceptStreakRecovery,
                onOpenDailyPyq = onOpenDailyPyq,
                onOpenStudyTab = onOpenStudyTab,
                onContinueLecture = onContinueLecture,
                onOpenUsage = onOpenUsage,
                currentDateLabel = currentDateLabel,
                modifier = Modifier.fillMaxSize()
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(top = 8.dp, end = 12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (zenLandscapeEnabled) palette.primary.copy(alpha = 0.22f) else palette.surface.copy(alpha = 0.92f))
                    .border(
                        1.dp,
                        if (zenLandscapeEnabled) palette.primary.copy(alpha = 0.7f) else palette.border,
                        RoundedCornerShape(50)
                    )
                    .semanticButton(
                        onClickLabel = "Toggle zen landscape mode",
                        state = if (zenLandscapeEnabled) "On" else "Off"
                    ) {
                        val next = ZenLandscapePolicy.toggle(zenLandscapeEnabled)
                        zenLandscapeEnabled = next
                        ZenLandscapePolicy.setEnabled(context, next)
                    }
                    .padding(horizontal = Motion.SPACE_8, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (zenLandscapeEnabled) {
                        stringResource(R.string.zen_mode_on)
                    } else {
                        stringResource(R.string.zen_landscape)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (zenLandscapeEnabled) palette.primaryBright else palette.textSecondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    } else {
    var showPortraitSubjectPicker by remember { mutableStateOf(false) }
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = metrics.maxContentWidthDp.dp)
            .verticalScroll(rememberScrollState())
            .animateContentSize(animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow))
            .padding(horizontal = metrics.horizontalPaddingDp.dp, vertical = Motion.SPACE_8),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        if (crashLogRecent && !crashLogDismissed) {
            CrashLogBanner(
                onDismiss = { crashLogDismissed = true },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        FocusPresetRow(
            uiState = uiState,
            onSelectPreset = onSelectPreset,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))

        // Custom + CBT Mock pills
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
        ) {
            item(key = "custom_mode_pill") {
                val selected = uiState.mode == FocusMode.Custom &&
                    FocusEngineLogic.activePreset(uiState.mode, uiState.totalDurationMs) == null
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) palette.primary else palette.surface)
                        .border(
                            width = 1.dp,
                            color = if (selected) palette.primaryBright else palette.border,
                            shape = RoundedCornerShape(50)
                        )
                        .clickable(enabled = !uiState.isRunning) { onSelectMode(FocusMode.Custom) }
                        .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_8)
                ) {
                    Text(
                        text = stringResource(R.string.focus_mode_custom, uiState.customMinutes),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) palette.textPrimary else palette.textSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            item(key = "cbt_mock_pill") {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.primaryDim.copy(alpha = 0.45f))
                        .border(1.dp, palette.primary.copy(alpha = 0.5f), RoundedCornerShape(50))
                        .clickable(onClick = onLaunchCbtMock)
                        .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_8)
                ) {
                    Text(
                        text = stringResource(R.string.focus_cbt_pill),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primaryBright,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // Custom duration stepper
        AnimatedVisibility(visible = uiState.mode == FocusMode.Custom && !uiState.isRunning) {
            Row(
                modifier = Modifier
                    .padding(top = Dimens.space3)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.linearGradient(listOf(LockedInColors.TranslucentSlate9007, LockedInColors.TranslucentSlate9005)))
                    .border(1.dp, SlateBorder, RoundedCornerShape(50))
                    .padding(horizontal = Dimens.space3, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.space3)
            ) {
                FilledTonalIconButton(
                    onClick = { onAdjustCustomMinutes(-5) },
                    modifier = Modifier.size(32.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = SlateElevated,
                        contentColor = TextPrimary
                    )
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = stringResource(R.string.focus_cd_decrease_5m), modifier = Modifier.size(16.dp))
                }
                Text(
                    text = stringResource(R.string.focus_custom_minutes_label, uiState.customMinutes),
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    color = TextPrimary
                )
                FilledTonalIconButton(
                    onClick = { onAdjustCustomMinutes(5) },
                    modifier = Modifier.size(32.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = SlateElevated,
                        contentColor = TextPrimary
                    )
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.focus_cd_increase_5m), modifier = Modifier.size(16.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        ContinueLearningCard(
            lastVideoId = lastVideoId,
            lastVideoTitle = lastVideoTitle,
            dailyPyqAnswered = dailyPyqAnswered,
            onContinueLecture = onContinueLecture,
            onOpenDailyPyq = onOpenDailyPyq,
            onOpenStudyTab = onOpenStudyTab
        )

        Spacer(modifier = Modifier.height(14.dp))

        FocusSubjectPill(
            subjectTag = uiState.subjectTag,
            onClick = { showPortraitSubjectPicker = true }
        )

        if (showPortraitSubjectPicker) {
            FocusSubjectPickerDialog(
                currentTag = uiState.subjectTag,
                streamSubjects = uiState.streamSubjects,
                onSelect = onSubjectChange,
                onDismiss = { showPortraitSubjectPicker = false }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Milestone C6: smart resume chip from the last session.
        val resumeChip = LastSessionResumeLogic.chipFor(
            last = lastSessionSnapshot,
            inProgress = false,
            dismissedToday = resumeChipDismissed
        )
        if (resumeChip != null && !uiState.isRunning && !uiState.isPaused) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(VividTokens.Dark.deepFocus.copy(alpha = 0.12f))
                    .border(1.dp, VividTokens.Dark.deepFocus.copy(alpha = 0.4f), RoundedCornerShape(50))
                    .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = resumeChip.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = VividTokens.Dark.deepFocus,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .semanticButton(onClickLabel = "Resume last session") {
                            val prefill = LastSessionResumeLogic.prefill(resumeChip)
                            onResumeFromChip(prefill.subject, prefill.minutes)
                        }
                        .padding(vertical = Motion.SPACE_4)
                )
                TextButton(
                    onClick = {
                        runCatching { LastSessionResumeLogic.dismissForToday(context, resumeTodayKey) }
                        resumeChipDismissed = true
                    }
                ) {
                    Text(stringResource(R.string.focus_c_dismiss), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }
        }

        // v3.6.6 G2: Non-blocking inline review card after timer ends or pauses.
        val reviewThoughts = if (showPastThoughtsReview) {
            dbParkedThoughts + unreviewedPastThoughts
        } else {
            dbParkedThoughts
        }
        if (((uiState.sessionJustCompleted || uiState.isPaused) && dbParkedThoughts.isNotEmpty() && !parkingSummaryDismissed) ||
            (showPastThoughtsReview && unreviewedPastThoughts.isNotEmpty())
        ) {
            ParkedThoughtsReviewCard(
                thoughts = reviewThoughts,
                onMoveToNote = { thought ->
                    val db = pillContainer?.database ?: return@ParkedThoughtsReviewCard
                    pillScope.launch {
                        runCatching {
                            app.omkar.lockedin.nativeui.data.FocusParkedThoughtsManager.moveToCurrentNote(context, db, thought)
                        }
                        thoughtDbRefreshTick++
                        Toast.makeText(context, "Added as bullet to note", Toast.LENGTH_SHORT).show()
                    }
                },
                onKeepForLater = { thought ->
                    val db = pillContainer?.database ?: return@ParkedThoughtsReviewCard
                    pillScope.launch {
                        runCatching {
                            app.omkar.lockedin.nativeui.data.FocusParkedThoughtsManager.keepForLater(db, thought.id)
                        }
                        thoughtDbRefreshTick++
                    }
                },
                onDiscard = { thought ->
                    val db = pillContainer?.database ?: return@ParkedThoughtsReviewCard
                    pillScope.launch {
                        runCatching {
                            app.omkar.lockedin.nativeui.data.FocusParkedThoughtsManager.discard(db, thought.id)
                        }
                        thoughtDbRefreshTick++
                    }
                },
                onDismiss = {
                    parkingSummaryDismissed = true
                    showPastThoughtsReview = false
                },
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp)
            )
        } else if (unreviewedPastThoughts.isNotEmpty() && !uiState.isRunning) {
            UnreviewedThoughtsBadge(
                count = unreviewedPastThoughts.size,
                onClick = { showPastThoughtsReview = true },
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp)
            )
        }

        // Milestone C8: parking-lot summary card at session end (legacy SP fallback).
        val parkingSummary = ParkingLotLogic.summaryCard(parkingThoughts)
        if (uiState.sessionJustCompleted && parkingSummary != null && dbParkedThoughts.isEmpty() && !parkingSummaryDismissed) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(VividTokens.Dark.elevation)
                    .border(1.dp, VividTokens.Dark.elevationBorder, RoundedCornerShape(Dimens.radiusSm))
                    .semanticButton(onClickLabel = "Review parked thoughts") { showParkingReview = true }
                    .padding(horizontal = 12.dp, vertical = Motion.SPACE_8),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = parkingSummary,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { parkingSummaryDismissed = true }) {
                    Text(stringResource(R.string.focus_c_ok), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }
        }

        // R1: Today command center sits above the unchanged focus timer hero.
        TodayCommandCenter(
            today = today,
            isLandscape = false,
            reducedMotion = reducedMotion,
            onOpenMission = onOpenMission,
            onOpenSearch = onOpenSearch,
            onOpenStudyLens = { note ->
                showStudyLens = true
                currentStudyLensNote = note
            },
            onOpenInsights = onOpenUsage,
            onOpenMock = onLaunchCbtMock,
            onOpenRevisitChapter = onOpenRevisitChapter,
            onDrillPattern = onDrillPattern,
            onDismissPattern = onDismissPattern,
            onStartBacklogChapter = onStartBacklogChapter,
            onDismissBacklog = onDismissBacklog,
            hasByokKey = pillHasByok,
            onExplainChapter = onExplainChapter,
            onOpenNotesForSubject = { _ -> onOpenNotebook() },
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        // Milestone B8: compact, dismissable AI Mentor Check-in card (local v1 default).
        val cachedAllCards = remember(context) {
            app.omkar.lockedin.nativeui.data.RevisionDeckStore
                .loadAllDecks(context)
                .flatMap { it.cards }
        }
        AIMentorCheckInCard(
            todayDateKey = currentDayKey,
            today = today,
            allCards = cachedAllCards,
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp)
        )
        var formulaReloadTick by remember { androidx.compose.runtime.mutableIntStateOf(0) }
        LaunchedEffect(Unit) {
            app.omkar.lockedin.nativeui.ink.FormulaBlockChangeBus.events.collect {
                formulaReloadTick++
            }
        }
        val noteFormulaBlocks by androidx.compose.runtime.produceState(
            initialValue = emptyList<app.omkar.lockedin.nativeui.ink.ExtraBlock.FormulaBlock>(),
            key1 = context,
            key2 = formulaReloadTick
        ) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val folders = app.omkar.lockedin.nativeui.ui.rooms.NotesStorage.loadFolders(context)
                    val decks = folders.flatMap { folder ->
                        app.omkar.lockedin.nativeui.ui.rooms.NotesStorage.loadDecksForFolder(context, folder)
                            .map { app.omkar.lockedin.nativeui.ui.rooms.NotesStorage.hydrateAllPages(it) }
                    }
                    app.omkar.lockedin.nativeui.data.FormulaSprintLogic.collectFormulaBlocks(decks)
                }.getOrDefault(emptyList())
            }
        }
        val sprintCards = remember(cachedAllCards, noteFormulaBlocks) {
            app.omkar.lockedin.nativeui.data.FormulaSprintLogic.buildSprintCards(
                formulaEntries = emptyList(),
                fallbackCards = cachedAllCards,
                noteFormulas = noteFormulaBlocks
            )
        }
        if (sprintCards.isNotEmpty()) {
            var showFormulaSprint by remember { mutableStateOf(false) }
            var sprintSession by remember(sprintCards) {
                mutableStateOf(
                    app.omkar.lockedin.nativeui.data.FormulaSprintSession(cards = sprintCards)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            if (!showFormulaSprint) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp)
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(palette.surface1)
                        .border(1.dp, palette.border.copy(alpha = 0.55f), RoundedCornerShape(Dimens.radiusSm))
                        .semanticButton(onClickLabel = "Open formula sprint") { showFormulaSprint = true }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.formula_sprint_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${sprintCards.size} cards",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
            } else {
                val sprintHostView = androidx.compose.ui.platform.LocalView.current
                app.omkar.lockedin.nativeui.ui.ai.FormulaSprintCardView(
                    session = sprintSession,
                    onReveal = {
                        sprintSession = sprintSession.copy(revealed = true)
                    },
                    onGotIt = {
                        val active = sprintSession.activeCard
                        sprintSession = if (active == null) sprintSession else sprintSession.copy(
                            currentIndex = sprintSession.currentIndex + 1,
                            revealed = false,
                            gotItIds = sprintSession.gotItIds + active.id
                        )
                    },
                    onMissed = {
                        val active = sprintSession.activeCard
                        sprintSession = if (active == null) sprintSession else sprintSession.copy(
                            currentIndex = sprintSession.currentIndex + 1,
                            revealed = false,
                            missedIds = sprintSession.missedIds + active.id
                        )
                    },
                    onRestart = {
                        sprintSession = app.omkar.lockedin.nativeui.data.FormulaSprintSession(cards = sprintCards)
                    },
                    onExportPdf = {
                        val subjectLabel = sprintCards.firstOrNull()?.subject?.ifBlank { "All Subjects" } ?: "All Subjects"
                        reportScope.launch {
                            val outFile = java.io.File(
                                app.omkar.lockedin.nativeui.ink.PdfExporter.resolveExportDir(context),
                                app.omkar.lockedin.nativeui.ink.PdfExporter.buildFormulaSheetFilename(subjectLabel)
                            )
                            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                val decks = app.omkar.lockedin.nativeui.ui.rooms.NotesStorage.loadAllExistingDecks(
                                    context,
                                    hydrateAllPages = false
                                )
                                val formulas = app.omkar.lockedin.nativeui.data.FormulaSprintLogic.collectFormulaBlocks(decks)
                                app.omkar.lockedin.nativeui.ink.PdfExporter.exportFormulaSheetToPdf(
                                    context = context,
                                    formulas = formulas,
                                    outputFile = outFile,
                                    subject = subjectLabel
                                )
                            }
                            if (ok) {
                                app.omkar.lockedin.nativeui.ink.PdfExporter.sharePdfWithFeedback(
                                    context = context,
                                    pdfFile = outFile,
                                    title = "Formula Sheet — $subjectLabel",
                                    view = sprintHostView
                                )
                            } else {
                                app.omkar.lockedin.nativeui.ink.PdfExporter.handleExportFailure(context, sprintHostView)
                            }
                        }
                    },
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (showStudyLens) {
            val lensNote = currentStudyLensNote!!
            NotesStudyLens(
                noteId = lensNote.id,
                noteTitle = lensNote.title,
                page = lensNote.page,
                selectedText = lensNote.text,
                onBack = {
                    showStudyLens = false
                    currentStudyLensNote = null
                },
                onOpenDeck = { drafts ->
                    val byId = LinkedHashMap<String, FlashcardItem>()
                    RevisionDeckStore.loadDeck(context, "mastery")?.cards?.forEach { byId[it.id] = it }
                    drafts.forEach { draft ->
                        byId[draft.id] = FlashcardItem(
                            id = draft.id,
                            deckId = "mastery",
                            subject = draft.topic.ifBlank { "General" },
                            front = draft.front,
                            back = draft.back,
                            sourceTag = "Study Lens • ${lensNote.title}"
                        )
                    }
                    val masteryDeck = RevisionDeck(
                        deckId = "mastery",
                        title = "Mastery Practice",
                        subject = "All",
                        cards = byId.values.toList()
                    )
                    val appCtx = context.applicationContext
                    reportScope.launch(Dispatchers.IO) {
                        RevisionDeckStore.saveDeck(appCtx, masteryDeck)
                    }
                    Toast.makeText(context, "Saved ${drafts.size} card(s) to Mastery Practice", Toast.LENGTH_SHORT).show()
                    showStudyLens = false
                    currentStudyLensNote = null
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Circular Progress Ring + Tabular Timer
        val timerRingSize = if (isLandscape) (screenHeightDp * 0.48f).coerceIn(164f, 220f).dp else 252.dp
        CircularTimerRing(
            uiState = uiState,
            animatedProgressState = animatedProgressState,
            reducedMotion = reducedMotion,
            effectiveReducedMotion = effectiveReducedMotion,
            timerRingSize = timerRingSize,
            isLandscape = isLandscape,
            onOpenLeaderboard = onOpenLeaderboard
        )

        // Bold, High-Contrast Primary Pill Action directly beneath the timer ring
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (zenLandscapeEnabled) palette.primary.copy(alpha = 0.22f) else palette.surface2)
                .border(
                    1.dp,
                    if (zenLandscapeEnabled) palette.primary.copy(alpha = 0.7f) else palette.border,
                    RoundedCornerShape(50)
                )
                .semanticButton(
                    onClickLabel = "Toggle zen landscape mode",
                    state = if (zenLandscapeEnabled) "On" else "Off"
                ) {
                    val next = ZenLandscapePolicy.toggle(zenLandscapeEnabled)
                    zenLandscapeEnabled = next
                    ZenLandscapePolicy.setEnabled(context, next)
                }
                .padding(horizontal = 12.dp, vertical = Motion.SPACE_4),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (zenLandscapeEnabled) {
                    stringResource(R.string.zen_landscape_on)
                } else {
                    stringResource(R.string.zen_landscape)
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (zenLandscapeEnabled) palette.primaryBright else palette.textSecondary,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (!uiState.isRunning && !uiState.isPaused) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.surface2)
                        .border(1.dp, palette.border, RoundedCornerShape(50))
                        .semanticButton(onClickLabel = "Open session templates") {
                            showTemplatesSheet = true
                            pillScope.launch {
                                val dao = app.omkar.lockedin.data.db.AppDatabase.build(context).sessionTemplateDao()
                                savedTemplates = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    runCatching { dao.getAll() }.getOrDefault(emptyList())
                                }
                            }
                        }
                        .padding(horizontal = Dimens.space3, vertical = Motion.SPACE_4)
                ) {
                    Text(
                        text = stringResource(R.string.focus_templates_chip),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.primaryDim.copy(alpha = 0.55f))
                        .border(1.dp, palette.primary.copy(alpha = 0.55f), RoundedCornerShape(50))
                        .clickable(onClick = openWhatNow)
                        .padding(horizontal = Dimens.space3, vertical = Motion.SPACE_4)
                ) {
                    Text(
                        text = stringResource(R.string.what_now_chip),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primaryBright,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.space3),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val primaryInteraction = remember { MutableInteractionSource() }
            val primaryPressed by primaryInteraction.collectIsPressedAsState()
            val primaryScale by animateFloatAsState(
                targetValue = if (primaryPressed && !effectiveReducedMotion) Motion.pressScale else 1f,
                animationSpec = if (effectiveReducedMotion) snap() else Motion.springSnappy,
                label = "focus_primary_btn_scale"
            )
            Button(
                onClick = {
                    Haptics.confirm(focusView)
                    when {
                        uiState.isRunning && !uiState.strictLockActive -> onPause()
                        uiState.isRunning && uiState.strictLockActive -> showEmergencyExitDialog = true
                        !uiState.isRunning && uiState.strictModeEnabled && !uiState.isPaused && uiState.mode != FocusMode.Stopwatch ->
                            showStrictCommitmentDialog = true
                        else -> startWithNotificationPermission()
                    }
                },
                interactionSource = primaryInteraction,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .graphicsLayer {
                        scaleX = primaryScale
                        scaleY = primaryScale
                    },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.isRunning) SlateElevated else palette.primary,
                    contentColor = Color.White
                )
            ) {
                val iconState = when {
                    uiState.isRunning && uiState.strictLockActive -> 2
                    uiState.isRunning -> 1
                    else -> 0
                }
                Crossfade(
                    targetState = iconState,
                    animationSpec = if (effectiveReducedMotion) snap() else tween(Motion.FAST_MS),
                    label = "focus_pause_resume_icon"
                ) { stateIdx ->
                    Icon(
                        imageVector = when (stateIdx) {
                            2 -> Icons.Rounded.Lock
                            1 -> Icons.Rounded.Pause
                            else -> Icons.Rounded.PlayArrow
                        },
                        contentDescription = null, // decorative
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        uiState.isRunning && uiState.strictLockActive -> stringResource(R.string.focus_locked_time, uiState.formattedTime)
                        uiState.isRunning -> stringResource(R.string.focus_pause)
                        uiState.isPaused -> stringResource(R.string.focus_resume)
                        else -> stringResource(R.string.focus_start_focus)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (uiState.isRunning || uiState.isPaused) {
                val resetInteraction = remember { MutableInteractionSource() }
                val resetPressed by resetInteraction.collectIsPressedAsState()
                val resetScale by animateFloatAsState(
                    targetValue = if (resetPressed && !effectiveReducedMotion) Motion.pressScale else 1f,
                    animationSpec = if (effectiveReducedMotion) snap() else Motion.springSnappy,
                    label = "focus_reset_btn_scale"
                )
                OutlinedButton(
                    onClick = {
                        Haptics.confirm(focusView)
                        if (uiState.strictLockActive) showEmergencyExitDialog = true else onReset()
                    },
                    interactionSource = resetInteraction,
                    modifier = Modifier
                        .height(54.dp)
                        .graphicsLayer {
                            scaleX = resetScale
                            scaleY = resetScale
                        },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = LocalLockedInPalette.current.surface,
                        contentColor = if (uiState.strictLockActive) AmberStreak else TextSecondary
                    )
                ) {
                    Icon(
                        imageVector = if (uiState.strictLockActive) Icons.Rounded.Lock else Icons.Rounded.Refresh,
                        contentDescription = if (uiState.strictLockActive) stringResource(R.string.focus_cd_emergency_unlock) else stringResource(R.string.focus_reset),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (uiState.strictLockActive) stringResource(R.string.focus_escape) else stringResource(R.string.focus_reset), maxLines = 1)
                }
            }
        }

        // Milestone C12: adaptive break suggestion after a completed session.
        val completedSessionMinutes = (uiState.totalDurationMs / 60_000L).toInt()
        val adaptiveBreakMin = AdaptiveBreakLogic.suggestBreakMinutes(completedSessionMinutes)
        if (uiState.sessionJustCompleted && !uiState.isPowerBreak && !adaptiveBreakDismissed && adaptiveBreakMin != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Motion.SPACE_8)
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(VividTokens.Dark.recovery.copy(alpha = 0.14f))
                    .border(1.dp, VividTokens.Dark.recovery.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusSm))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = AdaptiveBreakLogic.suggestionText(completedSessionMinutes) ?: stringResource(R.string.focus_c_nice_work),
                    style = MaterialTheme.typography.labelMedium,
                    color = VividTokens.Dark.recovery,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    adaptiveBreakDismissed = true
                    onStartPowerBreak(adaptiveBreakMin)
                }) { Text(stringResource(R.string.focus_c_take_break), style = MaterialTheme.typography.labelSmall, color = EmeraldFocus) }
                TextButton(onClick = { adaptiveBreakDismissed = true }) {
                    Text(stringResource(R.string.focus_c_skip), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }
        }
        // Milestone E9: Post-session 2-line debrief card (fires once per session end).
        if (uiState.sessionJustCompleted && !uiState.isPowerBreak && !debriefDismissed) {
            val debriefText = app.omkar.lockedin.nativeui.data.DebriefLogic.buildSummary(
                minutes = completedSessionMinutes,
                questionsSolved = uiState.sessionQuestionsSolved,
                wrongCount = uiState.sessionMistakeNotes.size,
                weakChapter = today.weakChapterStats.firstOrNull()?.chapter
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(LocalLockedInPalette.current.surface)
                    .border(1.dp, SlateElevated, RoundedCornerShape(Dimens.radiusSm))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = debriefText,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { debriefDismissed = true }) {
                    Text(stringResource(R.string.focus_dismiss), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }
        }
        // Milestone E1: Save completed session as a reusable template.
        if (uiState.sessionJustCompleted && !uiState.isPowerBreak) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = {
                    val mins = (uiState.totalDurationMs / 60_000L).toInt().coerceAtLeast(5)
                    templateNameDraft = app.omkar.lockedin.nativeui.data.SessionTemplateRepository.defaultName(uiState.subjectTag, mins)
                    showSaveTemplateDialog = true
                }) {
                    Text(stringResource(R.string.focus_save_as_template), style = MaterialTheme.typography.labelSmall, color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright)
                }
            }
        }

        // Tactile Phone-Down 1.5x Multiplier Badge
        AnimatedVisibility(visible = uiState.isPhoneDownActive) {
            Row(
                modifier = Modifier
                    .padding(top = Motion.SPACE_8)
                    .clip(RoundedCornerShape(50))
                    .background(EmeraldDim.copy(alpha = 0.45f))
                    .border(1.dp, EmeraldFocus.copy(alpha = 0.65f), RoundedCornerShape(50))
                    .padding(horizontal = Motion.SPACE_12, vertical = Motion.SPACE_4),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhonelinkLock,
                    contentDescription = null, // decorative
                    tint = EmeraldFocus,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = stringResource(R.string.focus_phone_down_active),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldFocus
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Dynamic Power-Break Return Ramp Card (extracted to keep FocusHomeScreen under 64KB JVM limit)
        FocusPowerBreakAndLectureRow(
            uiState = uiState,
            onSkipPowerBreak = onSkipPowerBreak,
            onResumeSameSubjectFromBreak = onResumeSameSubjectFromBreak,
            onToggleLectureSession = onToggleLectureSession,
            onStartPowerBreak = onStartPowerBreak,
            onOpenBreakConfig = { showQuickStartSheet = true }
        )

        // 2x Lecture-to-Recall Checkpoint Pill (extracted to keep FocusHomeScreen under 64KB JVM limit)
        FocusLectureCheckpointPill(
            visible = uiState.isRunning && uiState.isLectureSession,
            checkpointsCount = uiState.lectureCheckpointsCount,
            onLogCheckpoint = {
                haptics.confirm()
                onLogLectureCheckpoint()
            }
        )

        // JEE Question Lap & Flag Mistake Row (shown while timer is running)
        AnimatedVisibility(visible = uiState.isRunning) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = Dimens.space3),
                horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .tactilePressResistance()
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (uiState.questionLapOverTwoMinutes) AmberDim.copy(alpha = 0.45f)
                            else SlateElevated
                        )
                        .border(
                            1.dp,
                            if (uiState.questionLapOverTwoMinutes) AmberStreak else SlateBorder,
                            RoundedCornerShape(50)
                        )
                        .semanticButton(onClickLabel = "Log question lap") {
                            haptics.confirm()
                            onLogQuestionLap()
                        }
                        .padding(horizontal = Dimens.space3, vertical = Motion.SPACE_8),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.focus_cd_log_question),
                        tint = if (uiState.questionLapOverTwoMinutes) AmberStreak else EmeraldFocus,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.focus_question_lap_long, uiState.sessionQuestionsSolved, uiState.formattedQuestionLap),
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = if (uiState.questionLapOverTwoMinutes) AmberStreak else TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier
                        .tactilePressResistance()
                        .clip(RoundedCornerShape(50))
                        .background(SlateElevated)
                        .border(1.dp, SlateBorder, RoundedCornerShape(50))
                        .semanticButton(onClickLabel = "Add mistake note") {
                            mistakeNoteInput = ""
                            showMistakeDialog = true
                        }
                        .padding(horizontal = Dimens.space3, vertical = Motion.SPACE_8),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = stringResource(R.string.focus_cd_flag_mistake),
                        tint = AmberStreak,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    val mistakeCount = uiState.sessionMistakeNotes.size
                    Text(
                        text = if (mistakeCount > 0) stringResource(R.string.focus_flag_count, mistakeCount) else stringResource(R.string.focus_flag_mistake),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        // Milestone C8: parking-lot entry point while a session is active.
        if (uiState.isRunning) {
            InlineThoughtParkingInput(
                draft = inlineThoughtDraft,
                parkedCount = dbParkedThoughts.size,
                onDraftChange = { inlineThoughtDraft = it },
                onSubmit = {
                    val text = inlineThoughtDraft.trim()
                    val db = pillContainer?.database
                    if (text.isNotEmpty() && db != null) {
                        inlineThoughtDraft = ""
                        pillScope.launch {
                            runCatching {
                                app.omkar.lockedin.nativeui.data.FocusParkedThoughtsManager.parkThought(
                                    db = db,
                                    sessionId = parkingSessionId,
                                    text = text
                                )
                            }
                            thoughtDbRefreshTick++
                        }
                    }
                },
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        if (uiState.isRunning || uiState.isPaused) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(SlateElevated)
                    .border(1.dp, SlateBorder, RoundedCornerShape(50))
                    .semanticButton(onClickLabel = "Park a distracting thought") {
                        parkingDraft = ""
                        showParkingSheet = true
                    }
                    .padding(horizontal = Dimens.space3, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (parkingThoughts.isEmpty()) stringResource(R.string.focus_c_parking_entry) else "Parking lot · ${parkingThoughts.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Strict Focus Mode Card (extracted to keep FocusHomeScreen well under 64KB JVM limit)
        FocusStrictModeCard(
            uiState = uiState,
            onToggleStrictMode = onToggleStrictMode,
            onOpenPermissionsSheet = { showPermissionsSheet = true }
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Study Apps Allowed (YouTube / PW) Control Card — accessible in setup & active timer
        StudyAppsWhitelistCard(
            uiState = uiState,
            onToggleAllowYouTube = onToggleAllowYouTube,
            onToggleAllowPw = onToggleAllowPw,
            onToggleBlockShorts = onToggleBlockShorts,
            onToggleFloatingHud = onToggleFloatingHud,
            onOpenAppPicker = onOpenAppPicker,
            onOpenSetupSheet = { showPermissionsSheet = true }
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Study Companion & Store Card (extracted to keep FocusHomeScreen well under 64KB JVM limit)
        FocusStudyCompanionCard(
            economyState = economyState,
            isPhoneDownActive = uiState.isPhoneDownActive,
            onFeedOrCheerPet = onFeedOrCheerPet,
            onOpenStore = onOpenStore
        )

        uiState.weeklyReport?.let { report ->
            Spacer(modifier = Modifier.height(12.dp))
            WeeklyReportCard(
                report = report,
                remainingRecoveries = uiState.remainingMonthlyRecoveries
            )
        }

        Spacer(modifier = Modifier.height(92.dp))
    }
    // Milestone C14: 1-tap floating action pill (collapsed button -> action pills).
    val pillChapter = uiState.subjectTag.takeIf { it.isNotBlank() && it != "General" }
    Box(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 12.dp, bottom = Motion.SPACE_12)
    ) {
        if (pillExpanded) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(Dimens.radiusMd))
                    .background(LocalLockedInPalette.current.surface.copy(alpha = 0.97f))
                    .border(1.dp, LocalLockedInPalette.current.primary.copy(alpha = 0.20f), RoundedCornerShape(Dimens.radiusMd))
                    .padding(Motion.SPACE_4),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.End
            ) {
                // Milestone H3 (E10): 5s voice note button inside FloatingPill menu.
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (isVoiceRecording) MaterialTheme.colorScheme.error.copy(alpha = 0.25f) else SlateElevated)
                        .border(
                            1.dp,
                            if (isVoiceRecording) MaterialTheme.colorScheme.error else LocalLockedInPalette.current.primary.copy(alpha = 0.4f),
                            RoundedCornerShape(50)
                        )
                        .semanticButton(
                            onClickLabel = "Toggle voice capture",
                            state = if (isVoiceRecording) "Recording" else "Idle"
                        ) {
                            pillExpanded = false
                            if (VoiceCaptureHelper.hasRecordAudioPermission(context)) {
                                beginVoiceCapture()
                            } else {
                                voicePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = Motion.SPACE_8)
                ) {
                    Text(
                        text = if (isVoiceRecording) "Stop Voice" else "Voice Note (5s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isVoiceRecording) MaterialTheme.colorScheme.error else TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                FloatingPillLogic.actionsFor(pillHasByok, FloatingPillLogic.PillScreen.FOCUS).reversed().forEach { action ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(SlateElevated)
                            .border(1.dp, LocalLockedInPalette.current.primary.copy(alpha = 0.4f), RoundedCornerShape(50))
                            .semanticButton {
                                pillExpanded = false
                                when (action) {
                                    FloatingPillLogic.PillAction.DUMP_THOUGHT -> {
                                        pillDumpDraft = ""
                                        showPillDumpDialog = true
                                    }
                                    FloatingPillLogic.PillAction.EXPLAIN_STEP,
                                    FloatingPillLogic.PillAction.MAKE_CARD,
                                    FloatingPillLogic.PillAction.QUIZ_ME -> {
                                        pillDialogTitle = when (action) {
                                            FloatingPillLogic.PillAction.EXPLAIN_STEP -> "Explain Step"
                                            FloatingPillLogic.PillAction.MAKE_CARD -> "Make Card"
                                            else -> "Quiz Me"
                                        }
                                        pillResultText = null
                                        pillLoading = true
                                        pillScope.launch {
                                            val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                runCatching {
                                                    val container = pillContainer
                                                    val keyStore = container?.aiKeyStore
                                                    val client = container?.byokClient
                                                    val provider = keyStore?.activeProvider()
                                                    if (container == null || client == null || provider == null) {
                                                        return@runCatching "Save a BYOK key in Settings -> AI Assistant first."
                                                    }
                                                    val systemCtx = container.studentContextRepository.asSystemContext()
                                                    val prompt = when (action) {
                                                        FloatingPillLogic.PillAction.EXPLAIN_STEP ->
                                                            FloatingPillLogic.explainPrompt(pillChapter, systemCtx, FloatingPillLogic.PillScreen.FOCUS)
                                                        FloatingPillLogic.PillAction.MAKE_CARD ->
                                                            FloatingPillLogic.makeCardPrompt(null, pillChapter)
                                                        else ->
                                                            FloatingPillLogic.quizPrompt(pillChapter, systemCtx)
                                                    }
                                                    val response = client.call(provider, prompt, systemCtx)
                                                    val text = response.getOrNull()?.trim().orEmpty()
                                                    if (text.isBlank()) {
                                                        response.exceptionOrNull()?.message ?: "AI unavailable. Try again."
                                                    } else if (action == FloatingPillLogic.PillAction.MAKE_CARD) {
                                                        val (front, back) = if (text.contains("Front:", ignoreCase = true) && text.contains("Back:", ignoreCase = true)) {
                                                            val f = text.substringAfter("Front:").substringBefore("Back:").trim()
                                                            val b = text.substringAfter("Back:").trim()
                                                            f to b
                                                        } else {
                                                            val parts = text.split("\n\n", limit = 2)
                                                            parts.first().trim() to parts.getOrElse(1) { text }.trim()
                                                        }
                                                        val now = System.currentTimeMillis()
                                                        val subject = pillChapter ?: "General"
                                                        RevisionDeckStore.addAutoCard(
                                                            context = context,
                                                            deckId = "ai_pills",
                                                            card = FlashcardItem(
                                                                id = "ai_pill_$now",
                                                                deckId = "ai_pills",
                                                                subject = subject,
                                                                front = front.take(500),
                                                                back = back.take(500),
                                                                sourceTag = "AI Pill",
                                                                dueAtMs = now,
                                                                sourceType = "ai_pill"
                                                            ),
                                                            deckTitle = "AI Pills",
                                                            deckSubject = subject
                                                        )
                                                        "Card saved to AI Pills deck.\n\n$text"
                                                    } else {
                                                        text
                                                    }
                                                }.getOrElse { "AI unavailable: ${it.message ?: "unknown error"}" }
                                            }
                                            pillResultText = result
                                            pillLoading = false
                                        }
                                    }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = Motion.SPACE_8)
                    ) {
                        Text(
                            text = action.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .padding(top = if (pillExpanded) 4.dp else 0.dp)
                .clip(RoundedCornerShape(50))
                .background(palette.primary)
                .border(1.dp, palette.primaryBright.copy(alpha = 0.65f), RoundedCornerShape(50))
                .semanticButton(
                    onClickLabel = "Toggle quick actions",
                    state = if (pillExpanded) "Expanded" else "Collapsed"
                ) { pillExpanded = !pillExpanded }
                .padding(horizontal = Motion.SPACE_12, vertical = Motion.SPACE_8)
        ) {
            Text(
                text = if (pillExpanded) stringResource(R.string.focus_c_close) else stringResource(R.string.focus_c_actions),
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )
        }
    }

    }
    }

    // Milestone E1: Session Templates bottom sheet.
    if (showTemplatesSheet) {
        GlassModalBottomSheet(onDismissRequest = { showTemplatesSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.space5, vertical = Dimens.space3),
                verticalArrangement = Arrangement.spacedBy(Dimens.space2)
            ) {
                Text(
                    text = stringResource(R.string.focus_session_templates_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                if (savedTemplates.isEmpty()) {
                    Text(
                        text = stringResource(R.string.focus_no_templates_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                } else {
                    savedTemplates.forEach { tpl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(LocalLockedInPalette.current.surface)
                                .semanticButton(onClickLabel = "Apply session template") {
                                    onSubjectChange(tpl.subject)
                                    val delta = tpl.workMin - (uiState.totalDurationMs / 60_000L).toInt()
                                    if (delta != 0) onAdjustDurationMinutes(delta)
                                    showTemplatesSheet = false
                                }
                                .padding(horizontal = 12.dp, vertical = Motion.SPACE_8),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tpl.name, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                                Text("${tpl.subject} · ${tpl.workMin}m / ${tpl.breakMin}m × ${tpl.cycles}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            TextButton(onClick = {
                                pillScope.launch {
                                    val repo = app.omkar.lockedin.nativeui.data.SessionTemplateRepository(
                                        app.omkar.lockedin.data.db.AppDatabase.build(context).sessionTemplateDao()
                                    )
                                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                        repo.delete(tpl.id)
                                    }
                                    savedTemplates = savedTemplates.filterNot { it.id == tpl.id }
                                }
                            }) {
                                Text(stringResource(R.string.focus_delete), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(Dimens.space3))
            }
        }
    }

    if (showSaveTemplateDialog) {
        GlassAlertDialog(
            onDismissRequest = { showSaveTemplateDialog = false },
            title = { Text(stringResource(R.string.focus_save_template_title)) },
            text = {
                OutlinedTextField(
                    value = templateNameDraft,
                    onValueChange = { templateNameDraft = it },
                    label = { Text(stringResource(R.string.focus_template_name_label)) },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = templateNameDraft.trim()
                    val mins = (uiState.totalDurationMs / 60_000L).toInt().coerceAtLeast(5)
                    showSaveTemplateDialog = false
                    pillScope.launch {
                        val repo = app.omkar.lockedin.nativeui.data.SessionTemplateRepository(
                            app.omkar.lockedin.data.db.AppDatabase.build(context).sessionTemplateDao()
                        )
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            repo.save(subject = uiState.subjectTag, workMin = mins, breakMin = 5, cycles = 1, name = name)
                        }
                    }
                }) { Text(stringResource(R.string.focus_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveTemplateDialog = false }) { Text(stringResource(R.string.focus_c_cancel)) }
            }
        )
    }

    // Milestone D8: "What now?" starter sheet.
    if (showWhatNowSheet) {
        GlassModalBottomSheet(onDismissRequest = { showWhatNowSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.space5, vertical = Dimens.space2),
                verticalArrangement = Arrangement.spacedBy(Dimens.space3)
            ) {
                Text(
                    text = stringResource(R.string.what_now_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                if (whatNowLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.what_now_thinking), color = TextSecondary)
                    }
                } else {
                    whatNowSuggestion?.let { suggestion ->
                        if (suggestion.focusChapter.isNotBlank()) {
                            Text(
                                text = stringResource(
                                    R.string.what_now_focus,
                                    suggestion.focusSubject,
                                    suggestion.focusChapter
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (suggestion.avoidChapter.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.what_now_avoid, suggestion.avoidChapter),
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberStreak
                            )
                        }
                        Text(
                            text = suggestion.reasoning,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Button(
                            onClick = {
                                onSelectPreset(FocusPreset.P25)
                                if (suggestion.focusSubject.isNotBlank()) {
                                    onSubjectChange(suggestion.focusSubject)
                                }
                                showWhatNowSheet = false
                                startWithNotificationPermission()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(stringResource(R.string.what_now_start, suggestion.focusSubject))
                        }
                    }
                }
                Spacer(Modifier.height(Dimens.space2))
            }
        }
    }

    // Milestone C7 / W6: Premium full-screen app-leave resume overlay (>30s absence).
    if (uiState.showGraceResumePrompt) {
        val overlayPalette = LocalLockedInPalette.current
        val overlayMotionScale = app.omkar.lockedin.nativeui.ui.theme.rememberMotionDurationScale()
        val overlayAnim = remember { androidx.compose.animation.core.Animatable(if (overlayMotionScale <= 0f) 1f else 0f) }
        val overlayScope = rememberCoroutineScope()
        LaunchedEffect(Unit) {
            if (overlayMotionScale > 0f) {
                overlayAnim.animateTo(1f, tween((300 * overlayMotionScale).toInt().coerceAtLeast(1)))
            }
        }
        fun dismissWithChoice(action: () -> Unit) {
            if (overlayMotionScale <= 0f) {
                action()
            } else {
                overlayScope.launch {
                    overlayAnim.animateTo(0f, tween((200 * overlayMotionScale).toInt().coerceAtLeast(1)))
                    action()
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = overlayAnim.value
                    val s = if (overlayMotionScale <= 0f) 1f else 0.98f + 0.02f * overlayAnim.value
                    scaleX = s
                    scaleY = s
                }
                .background(overlayPalette.surface0.copy(alpha = 0.94f))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            overlayPalette.primary.copy(alpha = 0.14f),
                            Color.Transparent,
                            overlayPalette.accent.copy(alpha = 0.10f)
                        )
                    )
                )
                .clickable(enabled = false) {}
                .padding(horizontal = Motion.SPACE_24),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clip(CircleShape)
                        .background(overlayPalette.surface1)
                        .border(1.dp, overlayPalette.primary.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    StudyPetPreview(
                        petId = economyState.activePet,
                        petMood = app.omkar.lockedin.nativeui.data.PetMood.IDLE,
                        petLevel = economyState.petLevel,
                        modifier = Modifier.size(84.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.focus_away_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = overlayPalette.textPrimary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.focus_away_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = overlayPalette.textSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(Motion.SPACE_8)
                ) {
                    app.omkar.lockedin.nativeui.ui.theme.PremiumGradientButton(
                        text = stringResource(R.string.focus_away_resume),
                        onClick = { dismissWithChoice { onAcceptGraceResume() } },
                        topColor = overlayPalette.primary,
                        bottomColor = overlayPalette.primary.copy(alpha = 0.82f),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { dismissWithChoice { onDismissGraceResume() } },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(Dimens.radiusMd),
                        border = androidx.compose.foundation.BorderStroke(1.dp, overlayPalette.border)
                    ) {
                        Text(
                            text = stringResource(R.string.focus_away_end),
                            color = overlayPalette.textSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    // Milestone D6: chapter explain result.
    if (explainChapterTitle != null) {
        GlassAlertDialog(
            onDismissRequest = {
                explainChapterTitle = null
                explainChapterBody = null
                explainChapterLoading = false
            },
            containerColor = LocalLockedInPalette.current.surface,
            title = {
                Text(
                    text = stringResource(R.string.explain_chapter_title, explainChapterTitle!!),
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                if (explainChapterLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.explain_chapter_loading), color = TextSecondary)
                    }
                } else {
                    Text(explainChapterBody.orEmpty(), color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    explainChapterTitle = null
                    explainChapterBody = null
                    explainChapterLoading = false
                }) { Text(stringResource(R.string.explain_chapter_close)) }
            }
        )
    }

    // Milestone C8: auto-saving parking-lot brain dump.
    if (showParkingSheet) {
        GlassAlertDialog(
            onDismissRequest = {
                val updated = if (parkingDraft.isNotBlank()) {
                    runCatching { ParkingLotLogic.appendAndSave(context, parkingSessionId, parkingDraft) }
                        .getOrDefault(parkingThoughts)
                } else parkingThoughts
                parkingThoughts = updated
                parkingDraft = ""
                showParkingSheet = false
            },
            containerColor = LocalLockedInPalette.current.surface,
            title = { Text(stringResource(R.string.focus_c_park_title), color = TextPrimary, style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.focus_c_park_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = parkingDraft,
                        onValueChange = { parkingDraft = it.take(160) },
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.focus_c_park_placeholder), color = TextMuted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = LocalLockedInPalette.current.primary,
                            unfocusedBorderColor = SlateBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (parkingDraft.isNotBlank()) {
                        parkingThoughts = runCatching {
                            ParkingLotLogic.appendAndSave(context, parkingSessionId, parkingDraft)
                        }.getOrDefault(parkingThoughts)
                    }
                    parkingDraft = ""
                    showParkingSheet = false
                }) { Text(stringResource(R.string.focus_c_close), color = EmeraldFocus, fontWeight = FontWeight.SemiBold) }
            }
        )
    }

    if (showParkingReview) {
        GlassAlertDialog(
            onDismissRequest = { showParkingReview = false },
            containerColor = LocalLockedInPalette.current.surface,
            title = { Text(stringResource(R.string.focus_c_parked_title), color = TextPrimary, style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
                    parkingThoughts.forEach { thought ->
                        Text("• $thought", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showParkingReview = false }) { Text(stringResource(R.string.focus_c_close), color = EmeraldFocus) }
            },
            dismissButton = {
                TextButton(onClick = {
                    parkingThoughts = runCatching { ParkingLotLogic.discard(context, parkingSessionId) }.getOrDefault(emptyList())
                    showParkingReview = false
                }) { Text(stringResource(R.string.focus_c_discard), color = TextMuted) }
            }
        )
    }

    if (uiState.showStreakRecoveryPrompt) {
        GlassAlertDialog(
            onDismissRequest = onDismissStreakRecovery,
            containerColor = LocalLockedInPalette.current.surface,
            title = {
                Text(
                    text = stringResource(R.string.streak_recovery_title),
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.streak_recovery_message, uiState.remainingMonthlyRecoveries),
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = onAcceptStreakRecovery,
                    colors = ButtonDefaults.buttonColors(containerColor = AmberStreak, contentColor = ObsidianBg)
                ) {
                    Text(stringResource(R.string.streak_recovery_confirm), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissStreakRecovery) {
                    Text(stringResource(R.string.streak_recovery_dismiss), color = TextSecondary)
                }
            }
        )
    }

    if (showPermissionsSheet) {
        StudyAppsPermissionsSetupSheet(
            hasAccessibility = uiState.accessibilityEnabled,
            hasUsageAccess = uiState.hasUsagePermission,
            hasOverlay = uiState.hasOverlayPermission,
            onRefresh = onRefreshPermissions,
            onDismiss = { showPermissionsSheet = false }
        )
    }

    if (showStrictCommitmentDialog) {
        GlassAlertDialog(
            onDismissRequest = { showStrictCommitmentDialog = false },
            containerColor = LocalLockedInPalette.current.surface,
            title = {
                Text(
                    text = stringResource(R.string.focus_strict_dialog_title),
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    Text(
                        text = stringResource(
                            R.string.focus_strict_dialog_locking,
                            uiState.formattedTime,
                            uiState.subjectTag.ifBlank { stringResource(R.string.focus_general_focus) }
                        ),
                        color = TextPrimary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = stringResource(R.string.focus_strict_dialog_rules),
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (uiState.subjectTag.isBlank() || uiState.subjectTag.equals("General", ignoreCase = true)) {
                        Text(
                            text = stringResource(R.string.focus_tag_subject_hint),
                            color = AmberStreak,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showStrictCommitmentDialog = false
                        startWithNotificationPermission()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldFocus, contentColor = ObsidianBg)
                ) {
                    Text(stringResource(R.string.focus_lock_and_start), fontWeight = FontWeight.Bold, maxLines = 1)
                }
            },
            dismissButton = {
                TextButton(onClick = { showStrictCommitmentDialog = false }) {
                    Text(stringResource(R.string.settings_cancel), color = TextSecondary)
                }
            }
        )
    }

    if (showEmergencyExitDialog) {
        GlassAlertDialog(
            onDismissRequest = { showEmergencyExitDialog = false },
            containerColor = LocalLockedInPalette.current.surface,
            title = {
                Text(
                    text = stringResource(R.string.focus_emergency_dialog_title),
                    color = AmberStreak,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    Text(
                        text = stringResource(R.string.focus_emergency_dialog_desc),
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = emergencyExitInput,
                        onValueChange = { emergencyExitInput = it.take(24) },
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.focus_emergency_placeholder), color = TextMuted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = AmberStreak,
                            unfocusedBorderColor = SlateBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = emergencyExitInput.trim().equals("END EARLY", ignoreCase = true),
                    onClick = {
                        showEmergencyExitDialog = false
                        emergencyExitInput = ""
                        onEmergencyExitStrictSession("Manual emergency escape")
                    }
                ) {
                    Text(stringResource(R.string.focus_unlock_and_exit), color = AmberStreak, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showEmergencyExitDialog = false
                    emergencyExitInput = ""
                }) {
                    Text(stringResource(R.string.focus_stay_locked), color = EmeraldFocus)
                }
            }
        )
    }

    if (pillDialogTitle != null) {
        GlassAlertDialog(
            onDismissRequest = {
                if (!pillLoading) {
                    pillDialogTitle = null
                    pillResultText = null
                }
            },
            containerColor = LocalLockedInPalette.current.surface,
            title = { Text(pillDialogTitle ?: "", color = TextPrimary, style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    text = when {
                        pillLoading -> "Thinking..."
                        else -> pillResultText ?: ""
                    },
                    color = if (pillLoading) TextSecondary else TextPrimary,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !pillLoading,
                    onClick = {
                        pillDialogTitle = null
                        pillResultText = null
                    }
                ) { Text(stringResource(R.string.focus_c_close), color = EmeraldFocus) }
            }
        )
    }

    if (showPillDumpDialog) {
        GlassAlertDialog(
            onDismissRequest = {
                showPillDumpDialog = false
                pillDumpDraft = ""
            },
            containerColor = LocalLockedInPalette.current.surface,
            title = { Text(stringResource(R.string.focus_c_dump_title), color = TextPrimary, style = MaterialTheme.typography.titleMedium) },
            text = {
                OutlinedTextField(
                    value = pillDumpDraft,
                    onValueChange = { pillDumpDraft = it.take(160) },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.focus_c_dump_placeholder), color = TextMuted) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = LocalLockedInPalette.current.primary,
                        unfocusedBorderColor = SlateBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val text = pillDumpDraft.trim()
                    if (text.isNotEmpty()) {
                        runCatching { ParkingLotLogic.appendAndSave(context, "pill_dump", text) }
                    }
                    showPillDumpDialog = false
                    pillDumpDraft = ""
                }) { Text(stringResource(R.string.focus_c_save), color = EmeraldFocus, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showPillDumpDialog = false
                    pillDumpDraft = ""
                }) { Text(stringResource(R.string.focus_c_cancel), color = TextSecondary) }
            }
        )
    }

    if (showVoicePermissionDialog) {
        GlassAlertDialog(
            onDismissRequest = { showVoicePermissionDialog = false },
            containerColor = LocalLockedInPalette.current.surface,
            title = {
                Text(
                    text = stringResource(R.string.focus_mic_needed_title),
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Text(
                    text = VoiceCaptureLogic.PERMISSION_RATIONALE,
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showVoicePermissionDialog = false
                    runCatching { context.startActivity(VoiceCaptureHelper.createAppSettingsIntent(context)) }
                }) { Text(stringResource(R.string.focus_open_settings), color = EmeraldFocus, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showVoicePermissionDialog = false }) {
                    Text(stringResource(R.string.focus_c_cancel), color = TextSecondary)
                }
            }
        )
    }

    if (showMistakeDialog) {
        GlassAlertDialog(
            onDismissRequest = { showMistakeDialog = false },
            containerColor = LocalLockedInPalette.current.surface,
            title = {
                Text(
                    text = stringResource(R.string.focus_flag_mistake_title),
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Motion.SPACE_8)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4),
                        verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
                    ) {
                        MistakeErrorClass.entries.forEach { errClass ->
                            val selected = selectedErrorClass == errClass
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) LocalLockedInPalette.current.primary else SlateElevated)
                                    .border(1.dp, if (selected) app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright else SlateBorder, RoundedCornerShape(50))
                                    .semanticButton(state = if (selected) "Selected" else "Not selected") { selectedErrorClass = errClass }
                                    .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4)
                            ) {
                                Text(
                                    text = errClass.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) TextPrimary else TextSecondary
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = mistakeNoteInput,
                        onValueChange = { mistakeNoteInput = it.take(120) },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.focus_flag_mistake_placeholder),
                                color = TextMuted
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = LocalLockedInPalette.current.primary,
                            unfocusedBorderColor = SlateBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = mistakeNoteInput.trim()
                        if (trimmed.isNotEmpty()) {
                            onFlagMistake(trimmed, selectedErrorClass)
                        }
                        showMistakeDialog = false
                    }
                ) {
                    Text(stringResource(R.string.focus_save_sm2), color = EmeraldFocus, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMistakeDialog = false }) {
                    Text(stringResource(R.string.settings_cancel), color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun StudyAppsWhitelistCard(
    uiState: FocusUiState,
    onToggleAllowYouTube: (Boolean) -> Unit,
    onToggleAllowPw: (Boolean) -> Unit,
    onToggleBlockShorts: (Boolean) -> Unit,
    onToggleFloatingHud: (Boolean) -> Unit,
    onOpenAppPicker: () -> Unit,
    onOpenSetupSheet: () -> Unit
) {
    val context = LocalContext.current
    val permsReady = uiState.accessibilityEnabled && uiState.hasUsagePermission
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .tactileStaggeredEntrance(1)
            .tactilePressResistance()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(LocalLockedInPalette.current.surface)
            .border(1.dp, LocalLockedInPalette.current.border.copy(alpha = 0.85f), RoundedCornerShape(Dimens.radiusMd))
            .padding(horizontal = Dimens.space1, vertical = Motion.SPACE_12),
        verticalArrangement = Arrangement.spacedBy(Motion.SPACE_8)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.space2),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(EmeraldDim.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.School,
                        contentDescription = null, // decorative
                        tint = EmeraldFocus,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = stringResource(R.string.focus_study_apps_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    Text(
                        text = if (permsReady) stringResource(R.string.focus_guard_ready) else stringResource(R.string.focus_guard_tap_setup),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (permsReady) EmeraldFocus else AmberStreak
                    )
                }
            }
            OutlinedButton(
                onClick = onOpenSetupSheet,
                shape = RoundedCornerShape(Dimens.radiusSm)
            ) {
                Text(if (permsReady) stringResource(R.string.focus_status) else stringResource(R.string.focus_setup), style = MaterialTheme.typography.labelSmall)
            }
        }

        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
            verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
        ) {
            AllowlistChipToggle(
                label = stringResource(R.string.focus_chip_youtube_lectures),
                selected = uiState.allowYouTubeStudy,
                onClick = { onToggleAllowYouTube(!uiState.allowYouTubeStudy) }
            )
            AllowlistChipToggle(
                label = stringResource(R.string.focus_chip_pw),
                selected = uiState.allowPhysicsWallah,
                onClick = { onToggleAllowPw(!uiState.allowPhysicsWallah) }
            )
            AllowlistChipToggle(
                label = stringResource(R.string.focus_chip_block_shorts),
                selected = uiState.blockShortsInFocus,
                onClick = { onToggleBlockShorts(!uiState.blockShortsInFocus) }
            )
            AllowlistChipToggle(
                label = stringResource(R.string.focus_chip_floating_hud),
                selected = uiState.floatingHudEnabled && uiState.hasOverlayPermission,
                onClick = {
                    if (!uiState.hasOverlayPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    "package:${context.packageName}".toUri()
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    } else {
                        onToggleFloatingHud(!uiState.floatingHudEnabled)
                    }
                }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.space2),
            horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val activeStr = stringResource(R.string.focus_state_active)
            val offStr = stringResource(R.string.focus_state_off)
            val setupNeededStr = stringResource(R.string.focus_state_setup_needed)
            Text(
                text = stringResource(
                    R.string.focus_perm_summary,
                    if (uiState.accessibilityEnabled) activeStr else setupNeededStr,
                    if (uiState.hasUsagePermission) activeStr else offStr
                ),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = onOpenAppPicker,
                shape = RoundedCornerShape(Dimens.radiusSm),
                contentPadding = PaddingValues(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4)
            ) {
                Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(14.dp)) // decorative
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.focus_more_study_apps),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun AllowlistChipToggle(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) EmeraldDim.copy(alpha = 0.55f) else SlateElevated)
            .border(
                width = 1.dp,
                color = if (selected) EmeraldFocus.copy(alpha = 0.7f) else SlateBorder,
                shape = RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null, // decorative
                tint = EmeraldFocus,
                modifier = Modifier.size(12.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = if (selected) EmeraldFocus else TextSecondary,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudyAppsPermissionsSetupSheet(
    hasAccessibility: Boolean,
    hasUsageAccess: Boolean,
    hasOverlay: Boolean,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        onRefresh()
    }

    GlassModalBottomSheet(
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.space5, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.space3)
        ) {
            Text(
                text = stringResource(R.string.focus_guard_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.focus_guard_sheet_desc),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            PermissionStepRow(
                stepNumber = "1",
                title = stringResource(R.string.settings_perm_accessibility),
                subtitle = if (hasAccessibility) stringResource(R.string.focus_perm_a11y_active) else stringResource(R.string.focus_perm_a11y_setup),
                granted = hasAccessibility,
                icon = Icons.Rounded.AccessibilityNew,
                buttonLabel = if (hasAccessibility) stringResource(R.string.focus_perm_granted) else stringResource(R.string.focus_perm_open_a11y),
                onAction = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
            )

            PermissionStepRow(
                stepNumber = "2",
                title = stringResource(R.string.settings_perm_usage_access),
                subtitle = if (hasUsageAccess) stringResource(R.string.focus_perm_usage_active) else stringResource(R.string.focus_perm_usage_setup),
                granted = hasUsageAccess,
                icon = Icons.Rounded.QueryStats,
                buttonLabel = if (hasUsageAccess) stringResource(R.string.focus_perm_granted) else stringResource(R.string.focus_perm_open_usage),
                onAction = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
            )

            PermissionStepRow(
                stepNumber = "3",
                title = stringResource(R.string.focus_perm_overlay_title),
                subtitle = if (hasOverlay) stringResource(R.string.focus_perm_overlay_active) else stringResource(R.string.focus_perm_overlay_setup),
                granted = hasOverlay,
                icon = Icons.Rounded.Layers,
                buttonLabel = if (hasOverlay) stringResource(R.string.focus_perm_granted) else stringResource(R.string.focus_perm_open_overlay),
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    "package:${context.packageName}".toUri()
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                }
            )

            Button(
                onClick = {
                    onRefresh()
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth().padding(top = Dimens.space1, bottom = 16.dp),
                shape = RoundedCornerShape(Dimens.radiusSm),
                colors = ButtonDefaults.buttonColors(containerColor = LocalLockedInPalette.current.primary, contentColor = TextPrimary)
            ) {
                Text(stringResource(R.string.focus_done))
            }
        }
    }
}

@Composable
private fun PermissionStepRow(
    stepNumber: String,
    title: String,
    subtitle: String,
    granted: Boolean,
    icon: ImageVector,
    buttonLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(SlateElevated)
            .border(
                1.dp,
                if (granted) EmeraldFocus.copy(alpha = 0.45f) else SlateBorder,
                RoundedCornerShape(Dimens.radiusMd)
            )
            .padding(Dimens.space3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_8)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (granted) EmeraldDim else app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryDim.copy(alpha = 0.5f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null, // decorative
                tint = if (granted) EmeraldFocus else app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.focus_step_title, stepNumber, title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) EmeraldFocus else TextSecondary
            )
        }
        OutlinedButton(
            onClick = onAction,
            shape = RoundedCornerShape(Dimens.radiusSm)
        ) {
            Text(buttonLabel, style = MaterialTheme.typography.labelSmall)
        }
    }
}

/**
 * Tabular fixed-width timer digits where only changed digit slots animate with a vertical slide-flip.
 */
@Composable
private fun RollingTimerDigits(
    formattedTime: String,
    style: TextStyle,
    color: Color,
    reducedMotion: Boolean = false
) {
    val tabularStyle = remember(style) { style.copy(fontFeatureSettings = "tnum") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        formattedTime.forEachIndexed { index, ch ->
            if (ch == ':') {
                Text(text = ":", style = tabularStyle, color = color)
            } else {
                androidx.compose.runtime.key(index) {
                    AnimatedContent(
                        targetState = ch,
                        transitionSpec = {
                            if (reducedMotion) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                (slideInVertically(animationSpec = tween(160)) { it / 2 } + fadeIn(tween(140)))
                                    .togetherWith(slideOutVertically(animationSpec = tween(160)) { -it / 2 } + fadeOut(tween(120)))
                            }
                        },
                        label = "timer_digit_$index"
                    ) { digit ->
                        Text(text = digit.toString(), style = tabularStyle, color = color)
                    }
                }
            }
        }
    }
}

private class StreakParticle(
    val angleRad: Float,
    val speedFactor: Float,
    val radiusPx: Float,
    val isAccent: Boolean
)

/**
 * Bounded, pre-allocated 32-particle Canvas burst triggered once per completed session token.
 */
@Composable
private fun MilestoneStreakParticles(
    completed: Boolean,
    sessionToken: Int,
    reducedMotion: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    if (reducedMotion) return
    val particles = remember {
        Array(32) { i ->
            val angle = (2.0 * Math.PI * i / 32.0).toFloat()
            val speed = 0.55f + ((i * 7) % 11) * 0.05f
            val r = 2.5f + (i % 4) * 1.1f
            StreakParticle(angleRad = angle, speedFactor = speed, radiusPx = r, isAccent = i % 3 != 0)
        }
    }
    val progress = remember { Animatable(0f) }
    var lastTriggeredToken by remember { androidx.compose.runtime.mutableIntStateOf(-1) }
    LaunchedEffect(completed, sessionToken) {
        if (completed && sessionToken != lastTriggeredToken) {
            lastTriggeredToken = sessionToken
            progress.snapTo(0f)
            progress.animateTo(1f, animationSpec = tween(durationMillis = 880))
        }
    }
    val p = progress.value
    if (p <= 0f || p >= 1f) return
    Canvas(modifier = modifier) {
        val maxDist = size.minDimension * 0.46f
        val alpha = (1f - p).coerceIn(0f, 1f)
        for (particle in particles) {
            val dist = maxDist * particle.speedFactor * p
            val dx = kotlin.math.cos(particle.angleRad) * dist
            val dy = kotlin.math.sin(particle.angleRad) * dist + (p * p * 18f)
            drawCircle(
                color = (if (particle.isAccent) accentColor else AmberStreak).copy(alpha = alpha),
                radius = particle.radiusPx * (1f - p * 0.35f),
                center = Offset(center.x + dx, center.y + dy)
            )
        }
    }
}

@Composable
private fun ContinueLearningCard(
    lastVideoId: String?,
    lastVideoTitle: String?,
    dailyPyqAnswered: Boolean,
    onContinueLecture: (String) -> Unit,
    onOpenDailyPyq: () -> Unit,
    onOpenStudyTab: () -> Unit
) {
    val hasLecture = !lastVideoId.isNullOrBlank() && !lastVideoTitle.isNullOrBlank()
    val titleText = when {
        hasLecture -> stringResource(R.string.focus_continue_lecture, lastVideoTitle!!)
        !dailyPyqAnswered -> stringResource(R.string.focus_todays_question)
        else -> stringResource(R.string.focus_start_learning)
    }
    val subText = when {
        hasLecture -> stringResource(R.string.study_tab_youtube)
        !dailyPyqAnswered -> stringResource(R.string.focus_todays_question_sub)
        else -> stringResource(R.string.focus_start_learning_sub)
    }
    val buttonText = if (hasLecture) {
        stringResource(R.string.focus_continue_resume)
    } else {
        stringResource(R.string.focus_continue_start)
    }
    val onAction: () -> Unit = {
        when {
            hasLecture -> onContinueLecture(lastVideoId!!)
            !dailyPyqAnswered -> onOpenDailyPyq()
            else -> onOpenStudyTab()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(LocalLockedInPalette.current.surface)
            .border(1.dp, LocalLockedInPalette.current.border.copy(alpha = 0.85f), RoundedCornerShape(Dimens.radiusMd))
            .clickable(onClick = onAction)
            .padding(horizontal = Dimens.space3, vertical = Motion.SPACE_8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.space3)
    ) {
        Icon(
            imageVector = if (hasLecture) Icons.Rounded.PlayArrow else Icons.Rounded.School,
            contentDescription = null, // decorative
            tint = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titleText,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subText,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Button(
            onClick = onAction,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = LocalLockedInPalette.current.primary,
                contentColor = TextPrimary
            ),
            contentPadding = PaddingValues(horizontal = Motion.SPACE_12, vertical = Motion.SPACE_4),
            modifier = Modifier.height(34.dp)
        ) {
            Text(
                text = buttonText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun WeeklyReportCard(
    report: WeeklyReport,
    remainingRecoveries: Int
) {
    val reportScope = rememberCoroutineScope()
    val palette = LocalLockedInPalette.current
    val deltaPrefix = if (report.deltaMinutes >= 0) "+" else "-"
    val deltaShort = "$deltaPrefix${RetentionLogic.formatMinutesShort(kotlin.math.abs(report.deltaMinutes))}"
    val deltaText = stringResource(R.string.weekly_report_delta, deltaShort)
    val deltaColor = if (report.deltaMinutes >= 0) EmeraldFocus else AmberStreak

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .tactileStaggeredEntrance(3)
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(horizontal = Dimens.space4, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.weekly_report_title),
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = deltaText,
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = deltaColor,
                fontWeight = FontWeight.Medium
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = RetentionLogic.formatMinutesShort(report.weekMinutes),
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.weekly_report_last_week, RetentionLogic.formatMinutesShort(report.lastWeekMinutes)),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = TextSecondary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (report.bestDayLabel != null && report.bestDayMinutes > 0) {
                        "${report.bestDayLabel} • ${RetentionLogic.formatMinutesShort(report.bestDayMinutes)}"
                    } else {
                        "—"
                    },
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.weekly_report_best_day),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.weekly_report_streak_days, report.streakDays),
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    color = AmberStreak,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.weekly_report_recoveries_left, remainingRecoveries),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = TextSecondary
                )
            }
        }

        if (report.subjectSplit.isNotEmpty()) {
            val splitLine = report.subjectSplit.take(3).joinToString(" • ") {
                "${it.subject} ${RetentionLogic.formatMinutesShort(it.minutes)}"
            }
            Text(
                text = splitLine,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            text = report.suggestion,
            style = MaterialTheme.typography.labelSmall,
            color = palette.primaryBright,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        val shareContext = LocalContext.current
        var showShareSheetDialog by remember { mutableStateOf(false) }
        var includeNameOnCard by remember { mutableStateOf(false) }

        OutlinedButton(
            onClick = { showShareSheetDialog = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.radiusSm)
        ) {
            Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = null, // decorative
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.weekly_report_share_cta),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (showShareSheetDialog) {
            val savedName = remember(shareContext) {
                shareContext.getSharedPreferences(FocusViewModel.PREFS_NAME, android.content.Context.MODE_PRIVATE)
                    .getString("user_name", "")?.trim().orEmpty()
            }
            GlassAlertDialog(
                onDismissRequest = { showShareSheetDialog = false },
                containerColor = LocalLockedInPalette.current.surface,
                titleContentColor = TextPrimary,
                textContentColor = TextSecondary,
                title = { Text(stringResource(R.string.weekly_report_share_dialog_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(Motion.SPACE_8)) {
                        Text(
                            text = stringResource(R.string.weekly_report_share_dialog_body),
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (savedName.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.weekly_report_share_include_name, savedName),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = includeNameOnCard,
                                    onCheckedChange = { includeNameOnCard = it }
                                )
                            }
                        }
                        Button(
                            onClick = {
                                showShareSheetDialog = false
                                reportScope.launch(Dispatchers.IO) {
                                    WeeklyReportCardRenderer.shareWeeklyReportCard(
                                        context = shareContext,
                                        report = report,
                                        format = ReportCardFormat.STORY,
                                        optionalName = if (includeNameOnCard) savedName else null
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(Dimens.radiusSm)
                        ) {
                            Text(stringResource(R.string.weekly_report_share_story))
                        }
                        OutlinedButton(
                            onClick = {
                                showShareSheetDialog = false
                                reportScope.launch(Dispatchers.IO) {
                                    WeeklyReportCardRenderer.shareWeeklyReportCard(
                                        context = shareContext,
                                        report = report,
                                        format = ReportCardFormat.SQUARE,
                                        optionalName = if (includeNameOnCard) savedName else null
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(Dimens.radiusSm)
                        ) {
                            Text(stringResource(R.string.weekly_report_share_square))
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { showShareSheetDialog = false }) {
                        Text(stringResource(R.string.weekly_report_share_cancel))
                    }
                }
            )
        }
    }
}

/** Post-crash hint. Shares the local log only on tap; nothing is uploaded. */
@Composable
private fun CrashLogBanner(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(AmberStreak.copy(alpha = 0.14f))
            .border(1.dp, AmberStreak.copy(alpha = 0.5f), RoundedCornerShape(Dimens.radiusMd))
            .semantics {
                role = Role.Button
                contentDescription = "Share latest crash log"
            }
            .clickable(role = Role.Button, onClickLabel = "Share crash log") {
                if (!CrashLogger.shareLatestCrash(context)) {
                    android.widget.Toast.makeText(
                        context,
                        R.string.profile_crash_share_failed,
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
    ) {
        Text(
            text = stringResource(R.string.focus_crash_banner),
            style = MaterialTheme.typography.bodySmall,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onDismiss) {
            Text(
                text = stringResource(R.string.focus_crash_banner_dismiss),
                style = MaterialTheme.typography.labelSmall,
                color = AmberStreak
            )
        }
    }
}

private fun Modifier.semanticButton(
    onClickLabel: String? = null,
    state: String? = null,
    description: String? = null,
    onClick: () -> Unit
): Modifier = this
    .semantics {
        role = Role.Button
        if (state != null) stateDescription = state
        if (description != null) contentDescription = description
    }
    .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)

@Composable
private fun FocusStrictModeCard(
    uiState: FocusUiState,
    onToggleStrictMode: (Boolean) -> Unit,
    onOpenPermissionsSheet: () -> Unit
) {
    val haptics = rememberLockedInHaptics()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tactileStaggeredEntrance(0)
            .tactilePressResistance()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(Brush.linearGradient(listOf(LockedInColors.TranslucentSlate9007, LockedInColors.TranslucentSlate9005)))
            .border(
                width = 1.dp,
                color = if (uiState.strictModeEnabled) EmeraldFocus.copy(alpha = 0.55f) else SlateBorder,
                shape = RoundedCornerShape(Dimens.radiusMd)
            )
            .padding(horizontal = Dimens.space4, vertical = Motion.SPACE_12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (uiState.strictModeEnabled) EmeraldDim else app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryDim.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null, // decorative
                    tint = if (uiState.strictModeEnabled) EmeraldFocus else app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(R.string.focus_strict_mode_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = if (uiState.accessibilityEnabled) {
                        if (uiState.strictModeEnabled) {
                            stringResource(R.string.focus_strict_active_desc)
                        } else {
                            stringResource(R.string.focus_strict_optional_desc)
                        }
                    } else {
                        stringResource(R.string.focus_strict_setup_desc)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (uiState.accessibilityEnabled) TextSecondary else app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright
                )
            }
        }
        Switch(
            checked = uiState.strictModeEnabled,
            onCheckedChange = { enabled ->
                if (enabled) haptics.toggleOn() else haptics.toggleOff()
                if (enabled && !uiState.accessibilityEnabled) {
                    onOpenPermissionsSheet()
                } else {
                    onToggleStrictMode(enabled)
                }
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBg,
                checkedTrackColor = EmeraldFocus,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SlateElevated
            )
        )
    }
}

@Composable
private fun FocusStudyCompanionCard(
    economyState: EconomyState,
    isPhoneDownActive: Boolean,
    onFeedOrCheerPet: () -> Unit,
    onOpenStore: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .tactileStaggeredEntrance(2)
            .tactilePressResistance()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(horizontal = Dimens.space4, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(Dimens.space2)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = Dimens.space2),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudyPetPreview(
                    petId = economyState.activePet,
                    petMood = economyState.petMood,
                    petLevel = economyState.petLevel,
                    isStandby = isPhoneDownActive,
                    equippedAccessories = economyState.equippedAccessories,
                    modifier = Modifier.size(38.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            R.string.focus_companion_title,
                            economyState.effectivePetName,
                            economyState.petLevel,
                            economyState.petEvolutionTier.title
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (economyState.isAdminUnlimited) {
                            stringResource(R.string.focus_companion_mood_unlimited, economyState.petMood.label)
                        } else {
                            stringResource(R.string.focus_companion_mood, economyState.petMood.label, economyState.coins)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
                OutlinedButton(
                    onClick = onFeedOrCheerPet,
                    shape = RoundedCornerShape(Dimens.radiusSm),
                    contentPadding = PaddingValues(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null, // decorative
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.focus_cheer), style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onOpenStore,
                    shape = RoundedCornerShape(Dimens.radiusSm),
                    contentPadding = PaddingValues(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Storefront,
                        contentDescription = null, // decorative
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.focus_store), style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                }
            }
        }
        LinearProgressIndicator(
            progress = { economyState.petLevelProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(50)),
            color = palette.primaryBright,
            trackColor = palette.elevated
        )
    }
}

@Composable
private fun FocusLectureCheckpointPill(
    visible: Boolean,
    checkpointsCount: Int,
    onLogCheckpoint: () -> Unit
) {
    AnimatedVisibility(visible = visible) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = Motion.SPACE_8)
                .tactilePressResistance()
                .clip(RoundedCornerShape(Dimens.radiusMd))
                .background(app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryDim.copy(alpha = 0.45f))
                .border(1.dp, app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright.copy(alpha = 0.6f), RoundedCornerShape(Dimens.radiusMd))
                .semanticButton(onClickLabel = "Log lecture checkpoint", onClick = onLogCheckpoint)
                .padding(horizontal = Dimens.space3, vertical = Motion.SPACE_8),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.BookmarkAdd, contentDescription = stringResource(R.string.focus_cd_recall_checkpoint), tint = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.focus_recall_checkpoint_text, checkpointsCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FocusPowerBreakAndLectureRow(
    uiState: FocusUiState,
    onSkipPowerBreak: () -> Unit,
    onResumeSameSubjectFromBreak: () -> Unit,
    onToggleLectureSession: (Boolean) -> Unit,
    onStartPowerBreak: (Int) -> Unit,
    onOpenBreakConfig: () -> Unit
) {
    AnimatedVisibility(visible = uiState.isPowerBreak || (!uiState.isRunning && !uiState.isPaused)) {
        if (uiState.isPowerBreak) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = Dimens.space3)
                    .clip(RoundedCornerShape(Dimens.radiusMd))
                    .background(EmeraldDim.copy(alpha = 0.35f))
                    .border(1.dp, EmeraldFocus.copy(alpha = 0.5f), RoundedCornerShape(Dimens.radiusMd))
                    .padding(Motion.SPACE_12),
                verticalArrangement = Arrangement.spacedBy(Dimens.space2)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Coffee, contentDescription = null, tint = EmeraldFocus, modifier = Modifier.size(18.dp)) // decorative
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.focus_power_break_banner, uiState.powerBreakDurationMinutes, uiState.formattedPowerBreakTime),
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    TextButton(onClick = onSkipPowerBreak) {
                        Text(stringResource(R.string.focus_skip), color = TextSecondary, style = MaterialTheme.typography.labelMedium)
                    }
                }
                Button(
                    onClick = onResumeSameSubjectFromBreak,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldFocus, contentColor = ObsidianBg)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp)) // decorative
                    Spacer(modifier = Modifier.width(6.dp))
                    val resumeLabel = uiState.lastCompletedSubjectTag.ifBlank { stringResource(R.string.focus_same_subject) }
                    Text(stringResource(R.string.focus_resume_same_subject, resumeLabel), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = Motion.SPACE_8),
                horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(if (uiState.isLectureSession) app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryDim.copy(alpha = 0.55f) else LocalLockedInPalette.current.surface)
                        .border(1.dp, if (uiState.isLectureSession) app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright else SlateBorder, RoundedCornerShape(50))
                        .semanticButton(
                            onClickLabel = "Toggle lecture session mode",
                            state = if (uiState.isLectureSession) "On" else "Off"
                        ) { onToggleLectureSession(!uiState.isLectureSession) }
                        .padding(horizontal = Dimens.space3, vertical = Motion.SPACE_8),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.MenuBook,
                        contentDescription = null, // decorative
                        tint = if (uiState.isLectureSession) app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright else TextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (uiState.isLectureSession) stringResource(R.string.focus_lecture_mode_on) else stringResource(R.string.focus_lecture_mode),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.isLectureSession) TextPrimary else TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(EmeraldDim.copy(alpha = 0.35f))
                        .border(1.dp, EmeraldFocus.copy(alpha = 0.45f), RoundedCornerShape(50))
                        .padding(horizontal = Motion.SPACE_4, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val canBreak = FocusBreakPolicy.canStartBreak(uiState.breaksUsedThisSession, uiState.breaksPerSessionLimit)
                    val breakQuota = FocusBreakPolicy.remainingBreaksLabel(uiState.breaksUsedThisSession, uiState.breaksPerSessionLimit)
                    Icon(Icons.Rounded.Coffee, contentDescription = stringResource(R.string.focus_cd_power_break), tint = EmeraldFocus, modifier = Modifier.size(15.dp))
                    TextButton(
                        onClick = { onStartPowerBreak(uiState.customBreakMinutes) },
                        enabled = canBreak,
                        contentPadding = PaddingValues(horizontal = Motion.SPACE_4, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Break ${uiState.customBreakMinutes}m ($breakQuota)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (canBreak) EmeraldFocus else TextSecondary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                    TextButton(
                        onClick = onOpenBreakConfig,
                        contentPadding = PaddingValues(horizontal = Motion.SPACE_4, vertical = 2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.usage_set),
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldFocus,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AIMentorCheckInCard(
    todayDateKey: String,
    today: TodaySnapshot,
    allCards: List<FlashcardItem>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    var mentorDismissed by remember(todayDateKey) {
        mutableStateOf(AiMentorLogic.isDismissedToday(context, todayDateKey))
    }
    if (mentorDismissed) return
    val weakLabel = today.weakChapterLabels.firstOrNull()?.substringAfter(": ")
    // H1: use the real weakest chapter accuracy, never readiness as a stand-in.
    val weakAcc = weakLabel?.let { label ->
        today.weakChapterStats.firstOrNull { it.chapter.equals(label, ignoreCase = true) }?.accuracyPercent
    }
    val dueErrorTaggedCount = remember(allCards) {
        app.omkar.lockedin.nativeui.data.ErrorTagSpacedReview
            .dueTaggedCards(allCards)
            .size
    }
    val strategyLine = remember(
        today.dueCards,
        dueErrorTaggedCount,
        weakLabel,
        weakAcc,
        today.nextUncoveredChapter,
        today.streakDays,
        today.minutesToday
    ) {
        AiMentorLogic.localStrategy(
            AiMentorLogic.Inputs(
                dueCards = today.dueCards,
                dueErrorTaggedCards = dueErrorTaggedCount,
                weakChapterName = weakLabel,
                weakChapterAccuracyPct = weakAcc,
                nextSyllabusChapter = today.nextUncoveredChapter,
                streakDays = today.streakDays,
                minutesToday = today.minutesToday,
                dailyTargetMinutes = 60
            )
        )
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(palette.surface1)
            .border(1.dp, palette.border.copy(alpha = 0.55f), RoundedCornerShape(Dimens.radiusSm))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = stringResource(R.string.mentor_strategy, strategyLine),
            style = MaterialTheme.typography.labelMedium,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.mentor_dismiss),
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted,
            modifier = Modifier
                .semanticButton(onClickLabel = "Dismiss", description = "Dismiss AI mentor tip") {
                    AiMentorLogic.dismissToday(context, todayDateKey)
                    mentorDismissed = true
                }
        )
    }
}

@Composable
fun CircularTimerRing(
    uiState: FocusUiState,
    animatedProgressState: androidx.compose.runtime.State<Float>,
    reducedMotion: Boolean,
    effectiveReducedMotion: Boolean,
    timerRingSize: androidx.compose.ui.unit.Dp,
    isLandscape: Boolean,
    onOpenLeaderboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val momentumState = rememberAnimatedMomentum(uiState = uiState, reducedMotion = reducedMotion)
    val glowPhase = ZenLandscapePolicy.resolveGlowPhase(
        elapsedMs = uiState.elapsedMs,
        isPowerBreak = uiState.isPowerBreak
    )
    val glowPhaseColorState = animateColorAsState(
        targetValue = when (glowPhase) {
            ZenLandscapePolicy.GlowPhase.WARMING_UP -> palette.secondary
            ZenLandscapePolicy.GlowPhase.DEEP_FOCUS -> palette.primary
            ZenLandscapePolicy.GlowPhase.RECOVERY -> palette.success
        },
        animationSpec = if (effectiveReducedMotion) snap() else tween(durationMillis = 800),
        label = "ambient_glow_phase_color"
    )
    val glowPulseAlpha = if (effectiveReducedMotion || !uiState.isRunning) {
        animateFloatAsState(
            targetValue = if (uiState.isRunning) 0.28f else 0.12f,
            animationSpec = if (effectiveReducedMotion) snap() else tween(durationMillis = 500),
            label = "ambient_glow_static_alpha"
        )
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "ambient_glow_pulse")
        infiniteTransition.animateFloat(
            initialValue = 0.18f,
            targetValue = 0.40f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ambient_glow_pulse_alpha"
        )
    }
    val glowScale = animateFloatAsState(
        targetValue = if (uiState.isRunning) 1.04f else 0.98f,
        animationSpec = if (effectiveReducedMotion) snap() else tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "ambient_glow_scale"
    )
    val ringScaleState = animateFloatAsState(
        targetValue = if (uiState.isRunning) 1f else 0.97f,
        animationSpec = if (effectiveReducedMotion) snap() else Motion.springSnappy,
        label = "focus_ring_scale_in"
    )
    Box(
        modifier = modifier
            .padding(top = if (isLandscape) 12.dp else 0.dp)
            .size(timerRingSize)
            .graphicsLayer {
                val s = if (effectiveReducedMotion) 1f else ringScaleState.value
                scaleX = s
                scaleY = s
            },
        contentAlignment = Alignment.Center
    ) {
        // Decorative GPU-composited ambient glow layer (transform + alpha only; no blur).
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    scaleX = glowScale.value
                    scaleY = glowScale.value
                    alpha = glowPulseAlpha.value
                }
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowPhaseColorState.value.copy(alpha = 0.55f), Color.Transparent),
                            center = center,
                            radius = size.minDimension * 0.54f
                        ),
                        radius = size.minDimension * 0.54f,
                        center = center
                    )
                }
        )

        // Subtle noise grain overlay on focus ring hero container (gated by LocalReducedMotion).
        val heroRoles = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current
        app.omkar.lockedin.nativeui.ui.theme.NoiseOverlay(
            modifier = Modifier
                .matchParentSize()
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(heroRoles.surface.copy(alpha = 0.08f), Color.Transparent)
                    )
                ),
            alpha = 0.04f
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val activeAccent = momentumState.color.value
            val activeGlow = activeAccent.copy(alpha = momentumState.glowAlpha.value)
            val strokeWidth = 14.dp.toPx()
            val inset = strokeWidth / 2f + 8.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(activeGlow, Color.Transparent),
                    center = center,
                    radius = size.minDimension * 0.52f
                ),
                radius = size.minDimension * 0.52f,
                center = center
            )

            drawArc(
                color = palette.surface2,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            val sweep = (animatedProgressState.value * 360f).coerceIn(0f, 360f)
            if (sweep > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(palette.primary, activeAccent, palette.primaryBright)
                    ),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }

        MilestoneStreakParticles(
            completed = uiState.sessionJustCompleted,
            sessionToken = uiState.todayFocusMinutes,
            reducedMotion = reducedMotion,
            accentColor = EmeraldFocus,
            modifier = Modifier.matchParentSize()
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
            ) {
                GeometricFocusOrb(
                    size = 20.dp,
                    active = uiState.isRunning,
                    reducedMotion = reducedMotion
                )
                val completeScale by animateFloatAsState(
                    targetValue = if (uiState.sessionJustCompleted) 1f else 0.92f,
                    animationSpec = if (effectiveReducedMotion) snap() else Motion.springBouncy,
                    label = "session_complete_scale"
                )
                val completeAlpha by animateFloatAsState(
                    targetValue = if (uiState.sessionJustCompleted) 1f else 0.9f,
                    animationSpec = if (effectiveReducedMotion) snap() else Motion.fast,
                    label = "session_complete_alpha"
                )
                TimerCenterText(
                    label = when {
                        uiState.isRunning -> momentumState.momentum.label
                        uiState.isPaused -> "PAUSED"
                        uiState.sessionJustCompleted -> "COMPLETED"
                        else -> momentumState.momentum.label
                    },
                    isRunning = uiState.isRunning,
                    colorState = momentumState.color,
                    modifier = if (uiState.sessionJustCompleted) {
                        Modifier.graphicsLayer {
                            scaleX = completeScale
                            scaleY = completeScale
                            alpha = completeAlpha
                        }
                    } else Modifier
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            RollingTimerDigits(
                formattedTime = uiState.formattedTime,
                style = DisplayTimerStyle,
                color = TextPrimary,
                reducedMotion = LocalReducedMotion.current
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Brush.linearGradient(listOf(LockedInColors.TranslucentSlate9007, LockedInColors.TranslucentSlate9005)))
                        .border(1.dp, SlateBorder, RoundedCornerShape(50))
                        .padding(horizontal = Motion.SPACE_8, vertical = Dimens.space1),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null, // decorative
                        tint = EmeraldFocus,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.focus_today_mins, uiState.todayFocusMinutes),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = TextSecondary
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(AmberDim.copy(alpha = 0.25f))
                        .border(1.dp, AmberStreak.copy(alpha = 0.45f), RoundedCornerShape(50))
                        .clickable(onClick = onOpenLeaderboard)
                        .padding(horizontal = Motion.SPACE_8, vertical = Dimens.space1),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = stringResource(R.string.focus_cd_leaderboard),
                        tint = AmberStreak,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.focus_ranks),
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberStreak,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun TimerCenterText(
    label: String,
    isRunning: Boolean,
    colorState: androidx.compose.runtime.State<Color>,
    modifier: Modifier = Modifier
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (isRunning) colorState.value else TextSecondary,
        fontWeight = FontWeight.Bold,
        modifier = modifier
    )
}
