package app.omkar.lockedin.nativeui.ui.home

import android.app.Application
import app.omkar.lockedin.Application as LockedInApplication
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.omkar.lockedin.FocusAccessibilityService
import app.omkar.lockedin.ExamCountdownWidgetProvider
import app.omkar.lockedin.FocusConfigStore
import app.omkar.lockedin.FocusMonitorService
import app.omkar.lockedin.nativeui.ui.rooms.NoteSearchEntry
import app.omkar.lockedin.nativeui.audio.SoundscapeController
import app.omkar.lockedin.nativeui.focus.FocusOverlayService
import app.omkar.lockedin.nativeui.focus.FocusRemoteAction
import app.omkar.lockedin.nativeui.focus.FocusSessionBridge
import app.omkar.lockedin.nativeui.focus.FocusTimerService
import app.omkar.lockedin.nativeui.data.AcademicStreams
import app.omkar.lockedin.nativeui.data.BacklogBusterLogic
import app.omkar.lockedin.nativeui.data.ChapterRevisitLogic
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.data.EconomyLogic
import app.omkar.lockedin.nativeui.data.ExamCountdownLogic
import app.omkar.lockedin.nativeui.data.ExamModeLogic
import app.omkar.lockedin.nativeui.data.FocusGoalLogic
import app.omkar.lockedin.nativeui.data.PyqBankLogic
import app.omkar.lockedin.nativeui.data.PatternSpotterLogic
import app.omkar.lockedin.nativeui.data.ReadinessPredictor
import app.omkar.lockedin.nativeui.data.ReviewScheduler
import app.omkar.lockedin.nativeui.data.TodaySnapshot
import app.omkar.lockedin.nativeui.data.FocusSessionStore
import app.omkar.lockedin.nativeui.data.LeaderboardRepository
import app.omkar.lockedin.nativeui.data.MistakeErrorClass
import app.omkar.lockedin.nativeui.data.PetMood
import app.omkar.lockedin.nativeui.data.ProductMetricsStore
import app.omkar.lockedin.nativeui.data.PyqBankStore
import app.omkar.lockedin.nativeui.data.ReferralRepository
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.data.WeeklyReport
import app.omkar.lockedin.nativeui.data.GracePeriodLogic
import app.omkar.lockedin.nativeui.data.StreakFreezeLogic
import app.omkar.lockedin.nativeui.data.LastSessionResumeLogic
import app.omkar.lockedin.nativeui.data.RetentionLogic
import app.omkar.lockedin.nativeui.ui.focus.FocusReplayRepository
import app.omkar.lockedin.nativeui.ui.focus.FocusReplaySummary
import app.omkar.lockedin.nativeui.ui.rooms.NotesPowerStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.core.content.edit

enum class FocusMode(val label: String, val defaultMinutes: Int) {
    Pomodoro("Pomodoro 25m", 25),
    DeepWork("Deep Work 50m", 50),
    Custom("Custom", 35),
    Stopwatch("Stopwatch", 0)
}

/**
 * Pure timer formatting and layout math, kept free of Android/Compose dependencies so it can be
 * unit-tested and reused by both the portrait ring and the compact landscape desk clock.
 */
object FocusTimerLogic {
    const val MIN_SESSION_MINUTES = 1
    const val MAX_SESSION_MINUTES = 180
    const val DEFAULT_LANDSCAPE_TIMER_SP = 45f
    const val HOURS_LANDSCAPE_TIMER_SP = 34f
    const val LONG_HOURS_LANDSCAPE_TIMER_SP = 32f

    fun formatClock(remainingMs: Long, elapsedMs: Long, stopwatch: Boolean): String {
        val displaySeconds = if (stopwatch) {
            elapsedMs.coerceAtLeast(0L) / 1000L
        } else {
            (remainingMs.coerceAtLeast(0L) + 999L) / 1000L
        }
        val hours = displaySeconds / 3600L
        val minutes = (displaySeconds % 3600L) / 60L
        val seconds = displaySeconds % 60L
        return if (hours > 0L) {
            // H:MM:SS keeps the hour short so landscape stepper controls stay on-screen.
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    /**
     * Landscape timer type scale. H:MM:SS drops into the 34.sp band so the fixed -5m / +5m
     * steppers still fit inside the 210.dp desk-clock ring on compact 60Hz screens.
     */
    fun landscapeTimerFontSizeSp(formattedTime: String): Float = when {
        formattedTime.count { it == ':' } >= 2 && formattedTime.length <= 7 -> HOURS_LANDSCAPE_TIMER_SP
        formattedTime.count { it == ':' } >= 2 -> LONG_HOURS_LANDSCAPE_TIMER_SP
        else -> DEFAULT_LANDSCAPE_TIMER_SP
    }

    fun clampSessionDurationMs(durationMs: Long): Long =
        durationMs.coerceIn(MIN_SESSION_MINUTES * 60_000L, MAX_SESSION_MINUTES * 60_000L)
}

enum class FocusPreset(val label: String, val minutes: Int) {
    P25("25", 25),
    P50("50", 50),
    P90("90", 90),
    FLOW("Flow", 0)
}

enum class MomentumState(val label: String, val glowAlpha: Float) {
    WARMING_UP("WARMING UP", 0.16f),
    LOCKED_IN("LOCKED IN", 0.22f),
    IN_FLOW("IN FLOW", 0.28f),
    OVERDRIVE("OVERDRIVE", 0.36f)
}

/**
 * v3.6.20 G1: Pure-JVM dynamic Focus & Break policy with zero hardcoded upper caps.
 */
object FocusBreakPolicy {
    fun normalizeFocusMinutes(minutes: Int): Int = minutes.coerceAtLeast(1)

    fun normalizeBreakMinutes(minutes: Int): Int = minutes.coerceAtLeast(1)

    /** `0` means unlimited breaks per session; positive values cap breaks per session. */
    fun normalizeBreaksPerSession(limit: Int): Int = limit.coerceAtLeast(0)

    fun canStartBreak(breaksUsed: Int, breaksLimit: Int): Boolean =
        breaksLimit <= 0 || breaksUsed < breaksLimit

    fun remainingBreaksLabel(breaksUsed: Int, breaksLimit: Int): String =
        if (breaksLimit <= 0) "∞" else "${(breaksLimit - breaksUsed).coerceAtLeast(0)}/$breaksLimit"

    fun formatLandscapeDateDay(epochMs: Long, locale: Locale = Locale.getDefault()): String =
        SimpleDateFormat("EEE, MMM d", locale).format(Date(epochMs))
}

object FocusEngineLogic {
    const val COLUMN_WEIGHT_FOCUS = 0.32f
    const val COLUMN_WEIGHT_PLAN = 0.38f
    const val COLUMN_WEIGHT_METRICS = 0.30f
    const val ORBITAL_START_ANGLE = 150f
    const val ORBITAL_SWEEP_ANGLE = 240f
    const val MOMENTUM_TRANSITION_MS = 2000

    fun momentumForElapsedMinutes(elapsedMinutes: Long): MomentumState = when {
        elapsedMinutes < 5L -> MomentumState.WARMING_UP
        elapsedMinutes < 25L -> MomentumState.LOCKED_IN
        elapsedMinutes < 60L -> MomentumState.IN_FLOW
        else -> MomentumState.OVERDRIVE
    }

    fun elapsedFocusMinutes(
        mode: FocusMode,
        totalDurationMs: Long,
        remainingMs: Long,
        elapsedMs: Long
    ): Long = if (mode == FocusMode.Stopwatch) {
        elapsedMs.coerceAtLeast(0L) / 60_000L
    } else {
        (totalDurationMs - remainingMs).coerceAtLeast(0L) / 60_000L
    }

    fun activePreset(mode: FocusMode, totalDurationMs: Long): FocusPreset? = when (mode) {
        FocusMode.Pomodoro -> FocusPreset.P25
        FocusMode.DeepWork -> FocusPreset.P50
        FocusMode.Custom -> if (totalDurationMs == 90 * 60_000L) FocusPreset.P90 else null
        FocusMode.Stopwatch -> FocusPreset.FLOW
    }
}

/** Milestone C2: ticking timer projection for narrow recomposition scopes. */
data class FocusTimerTick(
    val formattedTime: String,
    val elapsedMs: Long,
    val remainingMs: Long,
    val progress: Float,
    val formattedPowerBreakTime: String = "00:00",
    val formattedQuestionLap: String = "0:00"
) {
    companion object {
        fun from(state: FocusUiState): FocusTimerTick = FocusTimerTick(
            formattedTime = state.formattedTime,
            elapsedMs = state.elapsedMs,
            remainingMs = state.remainingMs,
            progress = state.progress,
            formattedPowerBreakTime = state.formattedPowerBreakTime,
            formattedQuestionLap = state.formattedQuestionLap
        )
    }
}

data class FocusUiState(
    val mode: FocusMode = FocusMode.Pomodoro,
    val customMinutes: Int = 35,
    val totalDurationMs: Long = 25 * 60 * 1000L,
    val remainingMs: Long = 25 * 60 * 1000L,
    val elapsedMs: Long = 0L,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val subjectTag: String = "",
    val strictModeEnabled: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val hasUsagePermission: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val allowYouTubeStudy: Boolean = true,
    val allowPhysicsWallah: Boolean = true,
    val blockShortsInFocus: Boolean = true,
    val isPhoneDownActive: Boolean = false,
    val phoneDownMinutesSession: Int = 0,
    val streakDays: Int = 0,
    val todayFocusMinutes: Int = 0,
    val studentInitials: String = "OM",
    val streamSubjects: List<String> = AcademicStreams.SCIENCE_STREAM.subjects,
    val sessionJustCompleted: Boolean = false,
    val sessionQuestionsSolved: Int = 0,
    val questionLapElapsedMs: Long = 0L,
    val questionLapOverTwoMinutes: Boolean = false,
    val questionLapCueToken: Int = 0,
    val sessionMistakeNotes: List<String> = emptyList(),
    val floatingHudEnabled: Boolean = true,
    val strictLockActive: Boolean = false,
    val strictDeadlineElapsedMs: Long = 0L,
    val isLectureSession: Boolean = false,
    val lectureCheckpointsCount: Int = 0,
    val lastLectureCheckpointPrompt: String = "",
    val isPowerBreak: Boolean = false,
    val powerBreakRemainingMs: Long = 10 * 60 * 1000L,
    val powerBreakDurationMinutes: Int = 10,
    /** v3.6.20 G1: fully dynamic user-defined break duration (minutes, no upper cap). */
    val customBreakMinutes: Int = 10,
    /** v3.6.20 G1: breaks per session limit (0 = unlimited, no upper cap). */
    val breaksPerSessionLimit: Int = 0,
    val breaksUsedThisSession: Int = 0,
    val lastCompletedSubjectTag: String = "",
    val weeklyReport: WeeklyReport? = null,
    val showStreakRecoveryPrompt: Boolean = false,
    val remainingMonthlyRecoveries: Int = 1,
    val lastSessionReplay: FocusReplaySummary? = null,
    val today: TodaySnapshot = TodaySnapshot(),
    // Milestone C6/C7/C8 state.
    val sessionId: String = "",
    val showGraceResumePrompt: Boolean = false
) {
    /**
     * Milestone C2: copy without per-tick timer fields so the activity root only
     * recomposes on meaningful state changes (seconds isolated to timer consumers).
     */
    fun withoutTimerTicks(): FocusUiState = copy(
        remainingMs = 0L,
        elapsedMs = 0L,
        powerBreakRemainingMs = 0L,
        questionLapElapsedMs = 0L
    )

    val formattedPowerBreakTime: String
        get() {
            val totalSeconds = ((powerBreakRemainingMs.coerceAtLeast(0L) + 999L) / 1000L)
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            return String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    val formattedQuestionLap: String
        get() {
            val totalSeconds = (questionLapElapsedMs.coerceAtLeast(0L) / 1000L)
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            return String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    val progress: Float
        get() = when {
            mode == FocusMode.Stopwatch -> ((elapsedMs % 60_000L) / 60_000f).coerceIn(0f, 1f)
            totalDurationMs <= 0L -> 0f
            else -> ((totalDurationMs - remainingMs).toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
        }

    val formattedTime: String
        get() = FocusTimerLogic.formatClock(
            remainingMs = remainingMs,
            elapsedMs = elapsedMs,
            stopwatch = mode == FocusMode.Stopwatch
        )
}

class FocusViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        const val PREFS_NAME = "lockedin_native_prefs"
        const val KEY_SUBJECT_TAG = "subject_tag"
        const val KEY_STREAK_DAYS = "streak_days"
        const val KEY_LAST_STREAK_DATE = "last_streak_date"
        const val KEY_TODAY_MINUTES = "today_focus_minutes"
        const val KEY_TODAY_DATE = "today_date"
        const val KEY_CUSTOM_MINUTES = "custom_minutes"
        const val KEY_CUSTOM_BREAK_MINUTES = "custom_break_minutes"
        const val KEY_BREAKS_PER_SESSION_LIMIT = "breaks_per_session_limit"
        const val KEY_STRICT_MODE = "strict_focus_mode"
        const val KEY_STUDENT_INITIALS = "student_initials"
        const val KEY_STUDENT_NAME = "student_display_name"
        const val KEY_STUDENT_TARGET = "student_exam_target"
        const val KEY_FLOATING_HUD_ENABLED = "floating_hud_enabled"
    }

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    // R2: Today signals must follow prefs edits, not just ViewModel init.
    private val todayPrefKeys = setOf(
        KEY_STREAK_DAYS, KEY_TODAY_MINUTES, KEY_TODAY_DATE, KEY_LAST_STREAK_DATE,
        KEY_CUSTOM_MINUTES, KEY_SUBJECT_TAG, KEY_STRICT_MODE, KEY_STUDENT_INITIALS,
        KEY_STUDENT_TARGET, KEY_FLOATING_HUD_ENABLED,
        app.omkar.lockedin.nativeui.data.ClassLevelFilter.KEY_USER_CLASS,
        app.omkar.lockedin.nativeui.data.ClassLevelFilter.KEY_SHOW_ALL
    )
    private val todayPrefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key in todayPrefKeys) refreshToday()
    }
    private val phoneDownMonitor = PhoneDownSensorMonitor(application)
    val leaderboardRepository = LeaderboardRepository(application)

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<FocusUiState> = _uiState.asStateFlow()

    /** v3.3.0.8.1 G0b-2: non-null when a session just ended and awaits Micro-Retro rating or skip. */
    private val _pendingMicroRetroSessionId = MutableStateFlow<String?>(null)
    val pendingMicroRetroSessionId: StateFlow<String?> = _pendingMicroRetroSessionId.asStateFlow()

    fun dismissMicroRetro() {
        _pendingMicroRetroSessionId.value = null
    }

    // Milestone E H2: cached BYOK key availability so FocusHomeScreen has no 1-frame LaunchedEffect lag.
    private val _hasByokKey = MutableStateFlow(false)
    val hasByokKey: StateFlow<Boolean> = _hasByokKey.asStateFlow()

    fun refreshByokKeyState() {
        viewModelScope.launch(Dispatchers.IO) {
            val container = (getApplication<Application>() as? app.omkar.lockedin.Application)?.getContainer()
            val present = runCatching { container?.aiKeyStore?.hasAnyKey() == true }.getOrDefault(false)
            _hasByokKey.value = present
        }
    }

    /**
     * Milestone C2: projection without ticking fields, collected at the activity root so
     * per-second timer updates do not recompose the whole shell/navigation.
     */
    val rootUiState: StateFlow<FocusUiState> = uiState
        .map { it.withoutTimerTicks() }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, uiState.value.withoutTimerTicks())

    /** Milestone C2: ticking fields for isolated timer composables. */
    val timerTick: StateFlow<FocusTimerTick> = uiState
        .map { FocusTimerTick.from(it) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, FocusTimerTick.from(uiState.value))

    private var tickerJob: Job? = null
    private var anchorElapsedRealtimeMs: Long = 0L
    private var anchorRemainingMs: Long = 0L
    private var anchorStopwatchMs: Long = 0L
    private var sessionAccumulatedMs: Long = 0L
    private var phoneDownAccumulatedMs: Long = 0L
    private var questionLapAccumulatedMs: Long = 0L
    private var questionLapCuedForCurrentLap: Boolean = false
    private var lastTickWallMs: Long = 0L
    private var powerBreakJob: Job? = null
    private var graceJob: Job? = null
    private var powerBreakAnchorElapsedMs: Long = 0L
    private var powerBreakAnchorRemainingMs: Long = 10 * 60 * 1000L
    private var sessionStartWallMs: Long = 0L

    init {
        refreshToday()
        refreshByokKeyState()
        viewModelScope.launch(Dispatchers.Main) { applyStreakFreezeMissedDay() }
        prefs.registerOnSharedPreferenceChangeListener(todayPrefsListener)
        viewModelScope.launch {
            phoneDownMonitor.isPhoneDownActive.collectLatest { active ->
                _uiState.update { state ->
                    val effective = active && state.isRunning
                    if (state.isPhoneDownActive == effective) state
                    else state.copy(isPhoneDownActive = effective)
                }
            }
        }
        viewModelScope.launch {
            _uiState.collectLatest { state ->
                FocusSessionBridge.updateFromFocusState(
                    mode = state.mode,
                    totalDurationMs = state.totalDurationMs,
                    remainingMs = state.remainingMs,
                    elapsedMs = state.elapsedMs,
                    progress = state.progress,
                    formattedTime = state.formattedTime,
                    isRunning = state.isRunning,
                    isPaused = state.isPaused,
                    subjectTag = state.subjectTag,
                    sessionQuestionsSolved = state.sessionQuestionsSolved,
                    questionLapElapsedMs = state.questionLapElapsedMs,
                    sessionMistakeNotesCount = state.sessionMistakeNotes.size,
                    floatingHudEnabled = state.floatingHudEnabled,
                    strictModeEnabled = state.strictModeEnabled,
                    isPowerBreak = state.isPowerBreak,
                    powerBreakRemainingMs = state.powerBreakRemainingMs
                )
            }
        }
        viewModelScope.launch {
            FocusSessionBridge.actions.collect { action ->
                when (action) {
                    is FocusRemoteAction.TogglePauseResume -> {
                        if (_uiState.value.isRunning) pause() else startOrResume()
                    }
                    is FocusRemoteAction.IncrementQuestionLap -> logQuestionLap()
                    is FocusRemoteAction.FlagMistake -> flagSessionMistake(action.note)
                    is FocusRemoteAction.ToggleSoundscape -> SoundscapeController.togglePlayPause(getApplication())
                    is FocusRemoteAction.ShowOverlayBubble -> FocusOverlayService.sync(getApplication())
                    is FocusRemoteAction.HideOverlayBubble -> Unit
                    is FocusRemoteAction.AddFiveMinutes -> {
                        val extraMs = 5 * 60 * 1000L
                        _uiState.update { st ->
                            if (st.mode == FocusMode.Stopwatch) st
                            else st.copy(
                                totalDurationMs = st.totalDurationMs + extraMs,
                                remainingMs = st.remainingMs + extraMs
                            )
                        }
                    }
                    is FocusRemoteAction.ToggleStrictBlocker -> {
                        setStrictMode(!_uiState.value.strictModeEnabled)
                    }
                    is FocusRemoteAction.EndSession -> reset()
                }
            }
        }

        // R4: restart a session that survived process death / reboot.
        resumeSavedSessionIfNeeded()
    }

    private fun resumeSavedSessionIfNeeded() {
        val state = _uiState.value
        if (!state.isRunning) return
        val ctx = getApplication<Application>()
        val mins = if (state.mode == FocusMode.Stopwatch) 240 else ((state.remainingMs / 60_000L).toInt().coerceAtLeast(1))
        val secs = if (state.mode == FocusMode.Stopwatch) 0 else ((state.remainingMs / 1000L).toInt().coerceAtLeast(60))
        FocusConfigStore.startSession(ctx, mins, secs, null)
        if (state.strictLockActive) FocusConfigStore.setStrictDeadlineElapsedMs(ctx, state.strictDeadlineElapsedMs)
        SoundscapeController.onFocusTimerStarted(ctx)
        EconomyAndPetStore.setPetMood(PetMood.STUDYING)
        phoneDownMonitor.startMonitoring()
        startTicker()
        FocusTimerService.sync(ctx, isActiveSession = true)
        FocusOverlayService.sync(ctx)
        FocusSessionBridge.updateFromFocusState(
            mode = state.mode,
            totalDurationMs = state.totalDurationMs,
            remainingMs = state.remainingMs,
            elapsedMs = state.elapsedMs,
            progress = state.progress,
            formattedTime = state.formattedTime,
            isRunning = true,
            isPaused = false,
            subjectTag = state.subjectTag,
            sessionQuestionsSolved = state.sessionQuestionsSolved,
            questionLapElapsedMs = state.questionLapElapsedMs,
            sessionMistakeNotesCount = state.sessionMistakeNotes.size,
            floatingHudEnabled = state.floatingHudEnabled,
            strictModeEnabled = state.strictModeEnabled,
            isPowerBreak = state.isPowerBreak,
            powerBreakRemainingMs = state.powerBreakRemainingMs
        )
    }

    /** Builds a serializable anchor from the current in-memory session state. */
    private fun currentAnchor(): FocusSessionStore.Anchor {
        val state = _uiState.value
        return FocusSessionStore.Anchor(
            mode = state.mode.name,
            totalDurationMs = state.totalDurationMs,
            remainingMs = state.remainingMs,
            elapsedMs = state.elapsedMs,
            isRunning = state.isRunning,
            isPaused = state.isPaused,
            isPowerBreak = state.isPowerBreak,
            subjectTag = state.subjectTag,
            anchorElapsedRealtimeMs = anchorElapsedRealtimeMs,
            anchorWallMs = System.currentTimeMillis(),
            sessionAccumulatedMs = sessionAccumulatedMs,
            phoneDownAccumulatedMs = phoneDownAccumulatedMs,
            powerBreakRemainingMs = state.powerBreakRemainingMs,
            powerBreakDurationMinutes = state.powerBreakDurationMinutes,
            customBreakMinutes = state.customBreakMinutes,
            breaksPerSessionLimit = state.breaksPerSessionLimit,
            breaksUsedThisSession = state.breaksUsedThisSession,
            lastCompletedSubjectTag = state.lastCompletedSubjectTag,
            powerBreakAnchorElapsedMs = powerBreakAnchorElapsedMs,
            questionLapAccumulatedMs = questionLapAccumulatedMs,
            questionLapCuedForCurrentLap = questionLapCuedForCurrentLap,
            sessionQuestionsSolved = state.sessionQuestionsSolved,
            sessionMistakeNotes = state.sessionMistakeNotes,
            strictLockActive = state.strictLockActive,
            strictDeadlineElapsedMs = state.strictDeadlineElapsedMs,
            isLectureSession = state.isLectureSession,
            lectureCheckpointsCount = state.lectureCheckpointsCount,
            lastLectureCheckpointPrompt = state.lastLectureCheckpointPrompt
        )
    }

    /** D5: hide this week's pattern card (weekly cache flag). */
    fun dismissPatternSpotter() {
        val weekKey = PatternSpotterLogic.cacheKey(System.currentTimeMillis())
        prefs.edit { putBoolean(weekKey, true) }
        refreshToday()
    }

    /** D11: hide the Sunday Backlog Buster for this ISO week. */
    fun dismissBacklogBuster() {
        val key = BacklogBusterLogic.dismissKey(System.currentTimeMillis())
        prefs.edit { putBoolean(key, true) }
        refreshToday()
    }

    /** R1: rebuild Today signals off the main thread from local data only. */
    private fun refreshToday() {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val snapshot = runCatching {
                val examKey = StudyHistoryStore.getExamDateKey(ctx)
                val examLabel = StudyHistoryStore.getExamLabel(ctx)
                val daysToExam = ExamCountdownLogic.daysUntilExam(examKey, todayString())
                val dueCards = RevisionDeckStore.loadAllDecks(ctx)
                    .sumOf { deck -> ReviewScheduler.dueCards(deck.cards).size }
                val classConfig = app.omkar.lockedin.nativeui.data.ClassLevelFilter.readConfig(ctx)
                val questions = app.omkar.lockedin.nativeui.data.ClassLevelFilter.filterQuestions(
                    PyqBankStore.loadBundled(ctx) +
                        PyqBankStore.loadImported(ctx) +
                        PyqBankStore.loadCachedCustom(ctx),
                    classConfig
                )
                // Phase 2: prefer Room chapter_stats; fall back to legacy stats_json
                // when Room has no migrated or recorded attempts yet.
                val repoAccuracies = runCatching {
                    val container = (ctx.applicationContext as? LockedInApplication)?.getContainer()
                    if (container == null) {
                        emptyList()
                    } else {
                        PyqBankLogic.chapterAccuracyFromRepo(container.pyqAttemptRepository, questions)
                    }
                }.getOrDefault(emptyList())
                val accuracies = if (repoAccuracies.isNotEmpty()) {
                    repoAccuracies
                } else {
                    PyqBankLogic.chapterAccuracy(questions, PyqBankStore.getStats(ctx))
                }
                val weakChapterAccuracies = PyqBankLogic.weakestChapters(accuracies)
                val weakChapters = weakChapterAccuracies
                    .map { TodaySnapshot.WeakChapter(it.chapter, it.subject, it.accuracyPercent) }
                val weakChapterStats = weakChapterAccuracies
                    .map {
                        TodaySnapshot.WeakChapterStat(
                            chapter = it.chapter,
                            subject = it.subject,
                            accuracyPercent = it.accuracyPercent,
                            attempted = it.attempted
                        )
                    }
                // Milestone D2: chapters untouched for 7+ days (Room attempts are the chapter source).
                val revisitSuggestions = runCatching {
                    val container = (ctx.applicationContext as? LockedInApplication)?.getContainer()
                    container?.pyqAttemptRepository?.getAll()?.let {
                        ChapterRevisitLogic.computeRevisitSuggestions(it, System.currentTimeMillis())
                    }
                }.getOrNull() ?: emptyList()
                // Milestone D5: strongest 7-day mistake pattern, hidden once dismissed this week.
                val nowMs = System.currentTimeMillis()
                val patternSuggestion = runCatching {
                    val focusPrefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    val weekKey = PatternSpotterLogic.cacheKey(nowMs)
                    val dismissed = if (focusPrefs.getBoolean(weekKey, false)) setOf(weekKey) else emptySet()
                    PatternSpotterLogic.shouldShow(
                        StudyHistoryStore.getAllFlaggedMistakes(ctx).mistakes,
                        nowMs,
                        dismissed
                    )
                }.getOrNull()
                // Milestone D11: Sunday Backlog Buster, hidden once dismissed this ISO week.
                val backlogBusterChapters = runCatching {
                    val focusPrefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    val key = BacklogBusterLogic.dismissKey(nowMs)
                    val dismissed = if (focusPrefs.getBoolean(key, false)) setOf(key) else emptySet()
                    BacklogBusterLogic.shouldShow(nowMs, accuracies, dismissed).map {
                        TodaySnapshot.WeakChapterStat(
                            chapter = it.chapter,
                            subject = it.subject,
                            accuracyPercent = it.accuracyPercent,
                            attempted = it.attempted
                        )
                    }
                }.getOrDefault(emptyList())
                // Milestone D12: weekly focus goal (adaptive target from exam proximity).
                val weeklyGoal = runCatching {
                    val focusPrefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    val base = FocusGoalLogic.sanitizeTarget(
                        focusPrefs.getInt(FocusGoalLogic.PREFS_KEY_MINUTES, FocusGoalLogic.DEFAULT_MINUTES)
                    )
                    val target = FocusGoalLogic.effectiveTarget(base, daysToExam)
                    FocusGoalLogic.minutesThisWeek(StudyHistoryStore.getDailyMinutesMap(ctx), nowMs) to target
                }.getOrDefault(0 to 0)
                val imported = ctx.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
                    .getBoolean("syllabus_imported_jee_main", false)
                val syllabusValues = if (imported) runCatching {
                    val repo = (ctx.applicationContext as? LockedInApplication)?.getContainer()?.syllabusRepository
                    if (repo == null) null else {
                        val subjects = repo.getSubjects()
                        val chapters = subjects.flatMap { repo.getChapters(it.id) }
                            .filter { app.omkar.lockedin.nativeui.data.ClassLevelFilter.isVisible(it.classLevel, classConfig) }
                        val aliases = repo.getAliases()
                        val completion = repo.getCompletion(
                            chapterFilter = { app.omkar.lockedin.nativeui.data.ClassLevelFilter.isVisible(it.classLevel, classConfig) }
                        )
                        val next = PyqBankLogic.weakestUncoveredChapters(accuracies, chapters, aliases, 1).firstOrNull()
                        val subject = subjects.firstOrNull { it.id == next?.subjectId }?.name
                        val readiness = ReadinessPredictor.compute(subjects, chapters, aliases, accuracies)
                        listOf(completion.masteryPercent, next?.name, subject, readiness?.readinessPct, readiness?.hint)
                    }
                }.getOrNull() else null
                val entries = NotesPowerStore.loadIndex(ctx)
                val recentNotes = entries.take(3).map {
                    TodaySnapshot.RecentNote(
                        id = "${it.deckId}_${it.pageId}",
                        title = it.deckTitle.take(48),
                        page = it.pageIndex,
                        text = it.text.take(1_000)
                    )
                }
                val lastMockAtMs = runCatching {
                    val container = (ctx.applicationContext as? LockedInApplication)?.getContainer()
                    container?.mockTestRepository?.getAll()?.maxOfOrNull { it.submittedAt ?: it.startedAt }
                }.getOrNull()
                val showMockReminder = ExamModeLogic.isExamModeActive(daysToExam) &&
                    ExamModeLogic.shouldShowMockReminder(lastMockAtMs, System.currentTimeMillis())
                val streakState = app.omkar.lockedin.nativeui.data.StreakStateProvider.load(ctx)
                TodaySnapshot.build(
                    streakDays = streakState.current,
                    minutesToday = prefs.getInt(KEY_TODAY_MINUTES, 0),
                    dueCards = dueCards,
                    weakChapters = weakChapters,
                    daysToExam = daysToExam,
                    examLabel = examLabel,
                    recentNotes = recentNotes,
                    syllabusCompletionPct = syllabusValues?.getOrNull(0) as? Float,
                    nextUncoveredChapter = syllabusValues?.getOrNull(1) as? String,
                    nextUncoveredChapterSubject = syllabusValues?.getOrNull(2) as? String,
                    readinessPct = syllabusValues?.getOrNull(3) as? Int,
                    readinessHint = syllabusValues?.getOrNull(4) as? String
                ).copy(
                    weakChapterStats = weakChapterStats,
                    signals = TodaySnapshot.TodaySignals(
                        examModeActive = daysToExam != null && daysToExam <= 30,
                        showMockReminder = showMockReminder,
                        chapterRevisits = revisitSuggestions,
                        patternSuggestion = patternSuggestion,
                        backlogBuster = backlogBusterChapters,
                        weeklyGoalStudiedMinutes = weeklyGoal.first,
                        weeklyGoalTargetMinutes = weeklyGoal.second
                    )
                )
            }.getOrDefault(TodaySnapshot())
            withContext(Dispatchers.Main) {
                _uiState.update { it.copy(today = snapshot) }
            }
        }
    }

    private fun loadInitialState(): FocusUiState {
        val ctx = getApplication<Application>()
        val today = todayString()
        val savedDate = prefs.getString(KEY_TODAY_DATE, "") ?: ""
        var todayMins = if (savedDate == today) prefs.getInt(KEY_TODAY_MINUTES, 0) else 0
        if (savedDate != today) {
            prefs.edit { putString(KEY_TODAY_DATE, today); putInt(KEY_TODAY_MINUTES, 0) }
        }

        val customMins = FocusBreakPolicy.normalizeFocusMinutes(prefs.getInt(KEY_CUSTOM_MINUTES, 35))
        val customBreakMins = FocusBreakPolicy.normalizeBreakMinutes(prefs.getInt(KEY_CUSTOM_BREAK_MINUTES, 10))
        val breaksLimit = FocusBreakPolicy.normalizeBreaksPerSession(prefs.getInt(KEY_BREAKS_PER_SESSION_LIMIT, 0))
        val a11yEnabled = FocusAccessibilityService.isServiceEnabled(ctx)
        val strictPref = prefs.getBoolean(KEY_STRICT_MODE, false) && a11yEnabled
        val streak = app.omkar.lockedin.nativeui.data.StreakStateProvider.load(ctx, today = today).current

        var state = FocusUiState(
            mode = FocusMode.Pomodoro,
            customMinutes = customMins,
            customBreakMinutes = customBreakMins,
            powerBreakDurationMinutes = customBreakMins,
            powerBreakRemainingMs = customBreakMins * 60_000L,
            breaksPerSessionLimit = breaksLimit,
            totalDurationMs = 25 * 60 * 1000L,
            remainingMs = 25 * 60 * 1000L,
            subjectTag = prefs.getString(KEY_SUBJECT_TAG, "") ?: "",
            strictModeEnabled = strictPref,
            accessibilityEnabled = a11yEnabled,
            hasUsagePermission = FocusMonitorService.hasUsageStatsPermission(ctx),
            hasOverlayPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(ctx),
            allowYouTubeStudy = FocusConfigStore.isAllowYouTubeStudy(ctx),
            allowPhysicsWallah = FocusConfigStore.isAllowPhysicsWallah(ctx),
            blockShortsInFocus = FocusConfigStore.isBlockShorts(ctx),
            streakDays = streak,
            todayFocusMinutes = todayMins,
            studentInitials = prefs.getString(KEY_STUDENT_INITIALS, "OM") ?: "OM",
            streamSubjects = AcademicStreams.getSubjectsForStream(prefs),
            floatingHudEnabled = prefs.getBoolean(KEY_FLOATING_HUD_ENABLED, true)
        )

        // --- R4: restore a session killed mid-flight (process death / reboot) ---
        val anchor = FocusSessionStore.load(ctx)
        val restored = if (anchor != null) restoreOverlay(ctx, anchor, state, todayMins, streak) else null
        if (restored != null) state = restored.first
        todayMins = restored?.second ?: todayMins
        return state
    }

    /**
     * R4: overlays a saved session anchor onto [base]. Returns the overlaid state plus the
     * corrected today-minutes/streak when a completed session was recorded while the app was dead.
     * Returns null when there is nothing resumable (normal launch).
     */
    private fun restoreOverlay(
        ctx: Context,
        anchor: FocusSessionStore.Anchor,
        base: FocusUiState,
        todayMins: Int,
        streak: Int
    ): Pair<FocusUiState, Int>? {
        if (!anchor.isResumable || anchor.anchorElapsedRealtimeMs <= 0L) return null

        val now = SystemClock.elapsedRealtime()
        val delta = (now - anchor.anchorElapsedRealtimeMs).coerceAtLeast(0L)

        // Populate the private anchor fields so the ticker continues from the saved moment.
        anchorElapsedRealtimeMs = anchor.anchorElapsedRealtimeMs
        anchorRemainingMs = anchor.remainingMs
        anchorStopwatchMs = anchor.elapsedMs
        sessionAccumulatedMs = anchor.sessionAccumulatedMs
        phoneDownAccumulatedMs = anchor.phoneDownAccumulatedMs
        questionLapAccumulatedMs = anchor.questionLapAccumulatedMs
        questionLapCuedForCurrentLap = anchor.questionLapCuedForCurrentLap
        powerBreakAnchorElapsedMs = anchor.powerBreakAnchorElapsedMs
        powerBreakAnchorRemainingMs = anchor.powerBreakRemainingMs
        lastTickWallMs = now

        return when {
            anchor.isPowerBreak -> {
                val remaining = (anchor.powerBreakRemainingMs - delta).coerceAtLeast(0L)
                if (remaining <= 0L) {
                    // Break ended while the app was dead: record it, clear the anchor, no active session.
                    StudyHistoryStore.recordPowerBreak(
                        ctx = ctx,
                        minutes = anchor.powerBreakDurationMinutes,
                        subject = anchor.lastCompletedSubjectTag
                    )
                    FocusSessionStore.clear(ctx)
                    null
                } else {
                    Pair(
                        base.copy(
                            isRunning = false,
                            isPaused = false,
                            isPowerBreak = true,
                            powerBreakRemainingMs = remaining,
                            powerBreakDurationMinutes = anchor.powerBreakDurationMinutes,
                            customBreakMinutes = anchor.customBreakMinutes,
                            breaksPerSessionLimit = anchor.breaksPerSessionLimit,
                            breaksUsedThisSession = anchor.breaksUsedThisSession,
                            lastCompletedSubjectTag = anchor.lastCompletedSubjectTag,
                            subjectTag = anchor.subjectTag.ifBlank { base.subjectTag },
                            remainingMs = remaining,
                            elapsedMs = anchor.elapsedMs,
                            strictLockActive = anchor.strictLockActive,
                            strictDeadlineElapsedMs = anchor.strictDeadlineElapsedMs,
                            phoneDownMinutesSession = (anchor.phoneDownAccumulatedMs / 60_000L).toInt()
                        ),
                        todayMins
                    )
                }
            }
            else -> {
                val remaining = (anchor.remainingMs - delta).coerceAtLeast(0L)
                if (remaining <= 0L) {
                    // Countdown finished while dead: record the completed session, clear the anchor.
                    val (recToday, recStreak) = recordCompletedSessionFromAnchor(ctx, anchor)
                    FocusSessionStore.clear(ctx)
                    Pair(
                        base.copy(todayFocusMinutes = recToday, streakDays = recStreak),
                        recToday
                    )
                } else {
                    Pair(
                        base.copy(
                            mode = FocusMode.entries.firstOrNull { it.name == anchor.mode } ?: base.mode,
                            totalDurationMs = anchor.totalDurationMs,
                            remainingMs = remaining,
                            elapsedMs = anchor.elapsedMs,
                            isRunning = true,
                            isPaused = false,
                            isPowerBreak = false,
                            subjectTag = anchor.subjectTag.ifBlank { base.subjectTag },
                            strictLockActive = anchor.strictLockActive,
                            strictDeadlineElapsedMs = anchor.strictDeadlineElapsedMs,
                            sessionQuestionsSolved = anchor.sessionQuestionsSolved,
                            questionLapElapsedMs = anchor.questionLapAccumulatedMs,
                            sessionMistakeNotes = anchor.sessionMistakeNotes,
                            isLectureSession = anchor.isLectureSession,
                            lectureCheckpointsCount = anchor.lectureCheckpointsCount,
                            lastLectureCheckpointPrompt = anchor.lastLectureCheckpointPrompt,
                            phoneDownMinutesSession = (anchor.phoneDownAccumulatedMs / 60_000L).toInt()
                        ),
                        todayMins
                    )
                }
            }
        }
    }

    private fun recordCompletedSessionFromAnchor(
        ctx: Context,
        anchor: FocusSessionStore.Anchor
    ): Pair<Int, Int> {
        val completedMinutes = (anchor.totalDurationMs / 60_000L).toInt().coerceAtLeast(1)
        return StudyHistoryStore.recordSession(
            ctx = ctx,
            minutes = completedMinutes,
            subject = anchor.subjectTag.ifBlank { "General" },
            mode = anchor.mode,
            questionsSolved = anchor.sessionQuestionsSolved,
            mistakeNotes = anchor.sessionMistakeNotes
        )
    }

    fun refreshAccessibilityStatus() {
        val ctx = getApplication<Application>()
        val a11yEnabled = FocusAccessibilityService.isServiceEnabled(ctx)
        val hasUsage = FocusMonitorService.hasUsageStatsPermission(ctx)
        val hasOverlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(ctx)
        val strictPref = (prefs.getBoolean(KEY_STRICT_MODE, false) || FocusConfigStore.isStrictFocusMode(ctx)) && a11yEnabled
        _uiState.update { state ->
            state.copy(
                accessibilityEnabled = a11yEnabled,
                hasUsagePermission = hasUsage,
                hasOverlayPermission = hasOverlay,
                strictModeEnabled = if (!a11yEnabled) false else strictPref,
                allowYouTubeStudy = FocusConfigStore.isAllowYouTubeStudy(ctx),
                allowPhysicsWallah = FocusConfigStore.isAllowPhysicsWallah(ctx),
                blockShortsInFocus = FocusConfigStore.isBlockShorts(ctx)
            )
        }
    }

    fun refreshFromPrefs() {
        val ctx = getApplication<Application>()
        val today = todayString()
        val dailyMap = StudyHistoryStore.getDailyMinutesMap(ctx)
        val todayMins = dailyMap[today] ?: prefs.getInt(KEY_TODAY_MINUTES, 0)
        val streakState = app.omkar.lockedin.nativeui.data.StreakStateProvider.load(ctx, dailyMap = dailyMap, today = today)
        val streak = streakState.current
        if (streak > 0 && streak > _uiState.value.streakDays) {
            ProductMetricsStore.record(ctx, ProductMetricsStore.Event.STREAK_DAY)
        }
        val streamSubjects = AcademicStreams.getSubjectsForStream(prefs)
        val weeklyReport = StudyHistoryStore.weeklyReport(ctx, streamSubjects, today)
        val offerRecovery = StudyHistoryStore.shouldOfferStreakRecovery(ctx, today)
        val remainingRecoveries = StudyHistoryStore.remainingMonthlyRecoveries(ctx, today)
        val a11yEnabled = FocusAccessibilityService.isServiceEnabled(ctx)
        val hasUsage = FocusMonitorService.hasUsageStatsPermission(ctx)
        val hasOverlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(ctx)
        val strictPref = (prefs.getBoolean(KEY_STRICT_MODE, false) || FocusConfigStore.isStrictFocusMode(ctx)) && a11yEnabled
        _uiState.update { state ->
            state.copy(
                todayFocusMinutes = todayMins,
                streakDays = streak,
                studentInitials = prefs.getString(KEY_STUDENT_INITIALS, "OM") ?: "OM",
                streamSubjects = streamSubjects,
                accessibilityEnabled = a11yEnabled,
                hasUsagePermission = hasUsage,
                hasOverlayPermission = hasOverlay,
                strictModeEnabled = strictPref,
                allowYouTubeStudy = FocusConfigStore.isAllowYouTubeStudy(ctx),
                allowPhysicsWallah = FocusConfigStore.isAllowPhysicsWallah(ctx),
                blockShortsInFocus = FocusConfigStore.isBlockShorts(ctx),
                weeklyReport = weeklyReport,
                showStreakRecoveryPrompt = offerRecovery,
                remainingMonthlyRecoveries = remainingRecoveries
            )
        }
    }

    fun acceptStreakRecovery() {
        val ctx = getApplication<Application>()
        if (StudyHistoryStore.useMonthlyStreakRecovery(ctx)) {
            refreshFromPrefs()
        } else {
            _uiState.update { it.copy(showStreakRecoveryPrompt = false) }
        }
    }

    fun dismissStreakRecovery() {
        val ctx = getApplication<Application>()
        StudyHistoryStore.dismissRecoveryOffer(ctx)
        _uiState.update { it.copy(showStreakRecoveryPrompt = false) }
    }

    fun selectMode(mode: FocusMode) {
        if (_uiState.value.isRunning) return
        val durationMs = when (mode) {
            FocusMode.Pomodoro -> 25 * 60 * 1000L
            FocusMode.DeepWork -> 50 * 60 * 1000L
            FocusMode.Custom -> _uiState.value.customMinutes * 60 * 1000L
            FocusMode.Stopwatch -> 0L
        }
        _uiState.update {
            it.copy(
                mode = mode,
                totalDurationMs = durationMs,
                remainingMs = durationMs,
                elapsedMs = 0L,
                isPaused = false,
                sessionJustCompleted = false
            )
        }
    }

    fun selectPreset(preset: FocusPreset) {
        if (_uiState.value.isRunning) return
        when (preset) {
            FocusPreset.P25 -> selectMode(FocusMode.Pomodoro)
            FocusPreset.P50 -> selectMode(FocusMode.DeepWork)
            FocusPreset.P90 -> {
                val durationMs = 90 * 60 * 1000L
                _uiState.update {
                    it.copy(
                        mode = FocusMode.Custom,
                        customMinutes = 90,
                        totalDurationMs = durationMs,
                        remainingMs = durationMs,
                        elapsedMs = 0L,
                        isPaused = false,
                        sessionJustCompleted = false
                    )
                }
            }
            FocusPreset.FLOW -> selectMode(FocusMode.Stopwatch)
        }
    }

    fun adjustCustomMinutes(delta: Int) {
        if (_uiState.value.isRunning) return
        val updated = FocusBreakPolicy.normalizeFocusMinutes(_uiState.value.customMinutes + delta)
        prefs.edit { putInt(KEY_CUSTOM_MINUTES, updated) }
        val durationMs = updated * 60 * 1000L
        _uiState.update {
            if (it.mode == FocusMode.Custom) {
                it.copy(
                    customMinutes = updated,
                    totalDurationMs = durationMs,
                    remainingMs = durationMs,
                    isPaused = false
                )
            } else {
                it.copy(customMinutes = updated)
            }
        }
    }

    /** v3.6.20 G1: Sets an arbitrary custom focus duration in minutes with no upper cap. */
    fun setCustomFocusMinutes(minutes: Int) {
        if (_uiState.value.isRunning) return
        val updated = FocusBreakPolicy.normalizeFocusMinutes(minutes)
        prefs.edit { putInt(KEY_CUSTOM_MINUTES, updated) }
        val durationMs = updated * 60_000L
        _uiState.update {
            it.copy(
                mode = FocusMode.Custom,
                customMinutes = updated,
                totalDurationMs = durationMs,
                remainingMs = durationMs,
                elapsedMs = 0L,
                isPaused = false,
                sessionJustCompleted = false
            )
        }
    }

    /** v3.6.20 G1: Sets an arbitrary custom break duration in minutes with no upper cap. */
    fun setCustomBreakMinutes(minutes: Int) {
        val updated = FocusBreakPolicy.normalizeBreakMinutes(minutes)
        prefs.edit { putInt(KEY_CUSTOM_BREAK_MINUTES, updated) }
        _uiState.update {
            it.copy(
                customBreakMinutes = updated,
                powerBreakDurationMinutes = if (it.isPowerBreak) it.powerBreakDurationMinutes else updated,
                powerBreakRemainingMs = if (it.isPowerBreak) it.powerBreakRemainingMs else updated * 60_000L
            )
        }
    }

    /** v3.6.20 G1: Sets max breaks allowed per session (0 = unlimited, no upper cap). */
    fun setBreaksPerSessionLimit(limit: Int) {
        val updated = FocusBreakPolicy.normalizeBreaksPerSession(limit)
        prefs.edit { putInt(KEY_BREAKS_PER_SESSION_LIMIT, updated) }
        _uiState.update { it.copy(breaksPerSessionLimit = updated) }
    }

    fun adjustDurationMinutes(delta: Int) {
        if (delta == 0) return
        val current = _uiState.value
        if (current.mode == FocusMode.Stopwatch || current.isPowerBreak || current.strictLockActive) return
        val amount = delta * 60_000L
        val remaining = FocusTimerLogic.clampSessionDurationMs(current.remainingMs + amount)
        val total = FocusTimerLogic.clampSessionDurationMs(current.totalDurationMs + amount)
        if (current.isRunning) {
            val now = SystemClock.elapsedRealtime()
            val elapsed = (now - anchorElapsedRealtimeMs).coerceAtLeast(0L)
            anchorRemainingMs = remaining + elapsed
            FocusConfigStore.startSession(getApplication(), (remaining / 60_000L).toInt(), (remaining / 1000L).toInt(), null)
            val strictDeadline = if (current.strictLockActive) now + remaining else 0L
            if (strictDeadline > 0L) FocusConfigStore.setStrictDeadlineElapsedMs(getApplication(), strictDeadline)
            _uiState.update { it.copy(totalDurationMs = total, remainingMs = remaining, strictDeadlineElapsedMs = strictDeadline) }
        } else {
            _uiState.update { it.copy(totalDurationMs = total, remainingMs = remaining) }
        }
        // R4: keep the anchor in sync when a live session is adjusted.
        if (current.isRunning) FocusSessionStore.save(getApplication(), currentAnchor())
    }

    fun updateSubjectTag(tag: String) {
        val sanitized = tag.take(48)
        prefs.edit { putString(KEY_SUBJECT_TAG, sanitized) }
        _uiState.update { it.copy(subjectTag = sanitized) }
    }

    fun setAllowYouTubeStudy(enabled: Boolean) {
        val ctx = getApplication<Application>()
        FocusConfigStore.setAllowYouTubeStudy(ctx, enabled)
        _uiState.update { it.copy(allowYouTubeStudy = enabled) }
    }

    fun setAllowPhysicsWallah(enabled: Boolean) {
        val ctx = getApplication<Application>()
        FocusConfigStore.setAllowPhysicsWallah(ctx, enabled)
        _uiState.update { it.copy(allowPhysicsWallah = enabled) }
    }

    fun setBlockShortsInFocus(enabled: Boolean) {
        val ctx = getApplication<Application>()
        FocusConfigStore.setBlockShorts(ctx, enabled)
        _uiState.update { it.copy(blockShortsInFocus = enabled) }
    }

    fun setFloatingHudEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_FLOATING_HUD_ENABLED, enabled) }
        FocusSessionBridge.setFloatingHudEnabled(enabled)
        _uiState.update { it.copy(floatingHudEnabled = enabled) }
        FocusOverlayService.sync(getApplication())
    }

    fun setAppForeground(inForeground: Boolean) {
        FocusSessionBridge.setAppForeground(inForeground)
        FocusOverlayService.sync(getApplication())
    }

    fun setStrictMode(enabled: Boolean): Boolean {
        val ctx = getApplication<Application>()
        val a11yEnabled = FocusAccessibilityService.isServiceEnabled(ctx)
        if (enabled && !a11yEnabled) {
            return false // Caller should prompt/open Accessibility Setup Sheet
        }
        prefs.edit { putBoolean(KEY_STRICT_MODE, enabled) }
        FocusConfigStore.setStrictFocusMode(ctx, enabled)
        FocusConfigStore.setBlockShorts(ctx, enabled)
        // Do not force YouTube channel-only lockout when Study Apps Allowed mode is active
        if (!enabled) {
            FocusConfigStore.setYoutubeStudyOnly(ctx, false)
        }
        _uiState.update {
            it.copy(
                strictModeEnabled = enabled,
                accessibilityEnabled = a11yEnabled,
                blockShortsInFocus = FocusConfigStore.isBlockShorts(ctx)
            )
        }
        return true
    }

    fun logQuestionLap() {
        questionLapAccumulatedMs = 0L
        questionLapCuedForCurrentLap = false
        _uiState.update {
            it.copy(
                sessionQuestionsSolved = it.sessionQuestionsSolved + 1,
                questionLapElapsedMs = 0L,
                questionLapOverTwoMinutes = false
            )
        }
    }

    fun flagSessionMistake(note: String, errorClass: MistakeErrorClass = MistakeErrorClass.CONCEPT) {
        val clean = note.trim().take(120)
        if (clean.isEmpty()) return
        val formatted = StudyHistoryStore.formatMistakeWithClass(errorClass, clean)
        _uiState.update {
            it.copy(sessionMistakeNotes = it.sessionMistakeNotes + formatted)
        }
    }

    fun setLectureSession(enabled: Boolean) {
        _uiState.update { it.copy(isLectureSession = enabled) }
    }

    fun logLectureCheckpoint(prompt: String = "What can I derive without replay?") {
        val state = _uiState.value
        val elapsedSec = if (state.mode == FocusMode.Stopwatch) {
            (state.elapsedMs / 1000L).coerceAtLeast(0L)
        } else {
            ((state.totalDurationMs - state.remainingMs) / 1000L).coerceAtLeast(0L)
        }
        val elapsedLabel = String.format(Locale.US, "%02d:%02d", elapsedSec / 60L, elapsedSec % 60L)
        val checkpoint = StudyHistoryStore.recordLectureCheckpoint(
            ctx = getApplication(),
            subject = state.subjectTag.ifBlank { "Lecture" },
            elapsedLabel = elapsedLabel,
            prompt = prompt
        )
        _uiState.update {
            it.copy(
                lectureCheckpointsCount = it.lectureCheckpointsCount + 1,
                lastLectureCheckpointPrompt = "${checkpoint.elapsedLabel} • ${checkpoint.prompt}"
            )
        }
    }

    fun startPowerBreak(minutes: Int = _uiState.value.customBreakMinutes) {
        val state = _uiState.value
        if (state.isRunning || state.isPowerBreak) return
        if (!FocusBreakPolicy.canStartBreak(state.breaksUsedThisSession, state.breaksPerSessionLimit)) return
        val durationMinutes = FocusBreakPolicy.normalizeBreakMinutes(minutes)
        val breakDurationMs = durationMinutes * 60_000L
        powerBreakAnchorElapsedMs = SystemClock.elapsedRealtime()
        powerBreakAnchorRemainingMs = breakDurationMs
        val prevSubject = state.subjectTag.ifBlank { state.lastCompletedSubjectTag }
        FocusConfigStore.stopSession(getApplication())
        FocusConfigStore.clearStrictDeadline(getApplication())
        _uiState.update {
            it.copy(
                isPowerBreak = true,
                powerBreakRemainingMs = breakDurationMs,
                powerBreakDurationMinutes = durationMinutes,
                breaksUsedThisSession = it.breaksUsedThisSession + 1,
                lastCompletedSubjectTag = prevSubject,
                sessionJustCompleted = false
            )
        }
        // R4: persist the power-break anchor so a break survives process death / reboot.
        FocusSessionStore.save(getApplication(), currentAnchor())
        powerBreakJob?.cancel()
        FocusTimerService.sync(getApplication(), isActiveSession = true)
        powerBreakJob = viewModelScope.launch {
            while (true) {
                delay(500L)
                val delta = (SystemClock.elapsedRealtime() - powerBreakAnchorElapsedMs).coerceAtLeast(0L)
                val rem = (powerBreakAnchorRemainingMs - delta).coerceAtLeast(0L)
                if (rem <= 0L) {
                    StudyHistoryStore.recordPowerBreak(
                        ctx = getApplication(),
                        minutes = _uiState.value.powerBreakDurationMinutes,
                        subject = _uiState.value.lastCompletedSubjectTag
                    )
                    val subject = _uiState.value.lastCompletedSubjectTag
                    _uiState.update {
                        it.copy(isPowerBreak = false, powerBreakRemainingMs = 0L, subjectTag = subject.ifBlank { it.subjectTag })
                    }
                    FocusMonitorService.onPowerBreakCompleted(getApplication(), subject)
                    startOrResume()
                    break
                } else if ((rem + 999L) / 1000L != (_uiState.value.powerBreakRemainingMs + 999L) / 1000L) {
                    _uiState.update { it.copy(powerBreakRemainingMs = rem) }
                }
            }
        }
    }

    fun skipPowerBreak() {
        powerBreakJob?.cancel()
        val state = _uiState.value
        if (state.isPowerBreak) {
            val elapsedBreakMins = ((state.powerBreakDurationMinutes * 60_000L - state.powerBreakRemainingMs) / 60_000L).toInt()
            if (elapsedBreakMins > 0) {
                StudyHistoryStore.recordPowerBreak(
                    ctx = getApplication(),
                    minutes = elapsedBreakMins,
                    subject = state.lastCompletedSubjectTag
                )
            }
        }
        _uiState.update {
            it.copy(isPowerBreak = false, powerBreakRemainingMs = it.powerBreakDurationMinutes * 60_000L)
        }
        // R4: break ended — no active focus session to persist.
        FocusSessionStore.clear(getApplication())
        FocusTimerService.sync(getApplication(), _uiState.value.isRunning || _uiState.value.isPaused)
    }

    fun resumeSameSubjectFromBreak() {
        val savedSubject = _uiState.value.lastCompletedSubjectTag
        skipPowerBreak()
        if (savedSubject.isNotBlank()) {
            updateSubjectTag(savedSubject)
        }
        startOrResume()
    }

    fun emergencyExitStrictSession(reason: String = "Emergency exit") {
        val ctx = getApplication<Application>()
        FocusConfigStore.clearStrictDeadline(ctx)
        _uiState.update {
            it.copy(
                strictLockActive = false,
                strictDeadlineElapsedMs = 0L
            )
        }
        if (reason.isNotBlank()) {
            flagSessionMistake("Strict exit: ${reason.trim().take(60)}", MistakeErrorClass.TIME_PRESSURE)
        }
        reset()
    }

    /** Milestone C6: prefill subject + duration from the resume chip, then start. */
    fun resumeFromChip(subject: String, minutes: Int) {
        val state = _uiState.value
        if (state.isRunning) return
        val safeMinutes = minutes.coerceIn(5, 180)
        val totalMs = safeMinutes * 60_000L
        val subjectTag = subject.trim().ifBlank { "General" }
        prefs.edit { putString(KEY_SUBJECT_TAG, subjectTag) }
        _uiState.update {
            it.copy(
                mode = FocusMode.Custom,
                customMinutes = safeMinutes,
                totalDurationMs = totalMs,
                remainingMs = if (it.isPaused) it.remainingMs else totalMs,
                elapsedMs = if (it.isPaused) it.elapsedMs else 0L,
                subjectTag = subjectTag
            )
        }
        if (_uiState.value.isPaused) {
            startOrResume()
        } else {
            startOrResume()
        }
    }

    fun startOrResume() {
        val state = _uiState.value
        if (state.isRunning) return

        val now = SystemClock.elapsedRealtime()
        anchorElapsedRealtimeMs = now
        anchorRemainingMs = state.remainingMs
        anchorStopwatchMs = state.elapsedMs
        lastTickWallMs = now
        if (!state.isPaused) {
            sessionAccumulatedMs = 0L
            phoneDownAccumulatedMs = 0L
            sessionStartWallMs = System.currentTimeMillis()
        } else if (sessionStartWallMs <= 0L) {
            sessionStartWallMs = System.currentTimeMillis() - sessionAccumulatedMs
        }

        val ctx = getApplication<Application>()
        val mins = if (state.mode == FocusMode.Stopwatch) 240 else ((state.remainingMs / 60_000L).toInt().coerceAtLeast(1))
        val secs = if (state.mode == FocusMode.Stopwatch) 0 else ((state.remainingMs / 1000L).toInt().coerceAtLeast(60))
        FocusConfigStore.startSession(ctx, mins, secs, null)
        val newSessionId = if (!state.isPaused || state.sessionId.isBlank()) {
            "ses_${System.currentTimeMillis()}"
        } else state.sessionId
        val strictLock = state.strictModeEnabled && state.mode != FocusMode.Stopwatch
        val deadlineMs = if (strictLock) now + state.remainingMs.coerceAtLeast(60_000L) else 0L
        if (strictLock) {
            FocusConfigStore.setStrictDeadlineElapsedMs(ctx, deadlineMs)
        } else {
            FocusConfigStore.clearStrictDeadline(ctx)
        }
        powerBreakJob?.cancel()
        FocusMonitorService.refreshAllowlistInMemory(ctx)
        sendMonitorServiceAction(FocusMonitorService.ACTION_START)
        SoundscapeController.onFocusTimerStarted(ctx)
        EconomyAndPetStore.setPetMood(PetMood.STUDYING)
        phoneDownMonitor.startMonitoring()

        _uiState.update {
            it.copy(
                isRunning = true,
                isPaused = false,
                isPowerBreak = false,
                sessionJustCompleted = false,
                strictLockActive = strictLock,
                strictDeadlineElapsedMs = deadlineMs,
                phoneDownMinutesSession = (phoneDownAccumulatedMs / 60_000L).toInt(),
                sessionId = newSessionId,
                showGraceResumePrompt = false
            )
        }
        // R4: persist the anchor so the session survives process death / reboot.
        FocusSessionStore.save(getApplication(), currentAnchor())
        FocusSessionBridge.updateFromFocusState(
            mode = _uiState.value.mode,
            totalDurationMs = _uiState.value.totalDurationMs,
            remainingMs = _uiState.value.remainingMs,
            elapsedMs = _uiState.value.elapsedMs,
            progress = _uiState.value.progress,
            formattedTime = _uiState.value.formattedTime,
            isRunning = true,
            isPaused = false,
            subjectTag = _uiState.value.subjectTag,
            sessionQuestionsSolved = _uiState.value.sessionQuestionsSolved,
            questionLapElapsedMs = _uiState.value.questionLapElapsedMs,
            sessionMistakeNotesCount = _uiState.value.sessionMistakeNotes.size,
            floatingHudEnabled = _uiState.value.floatingHudEnabled,
            strictModeEnabled = _uiState.value.strictModeEnabled
        )
        FocusTimerService.sync(ctx, isActiveSession = true)
        FocusOverlayService.sync(ctx)
        app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playTimerStart(ctx)
        startTicker()
    }

    fun pause() {
        val state = _uiState.value
        if (!state.isRunning) return
        if (state.strictLockActive && FocusConfigStore.isStrictSessionLocked(getApplication())) {
            return
        }
        tickerJob?.cancel()
        val now = SystemClock.elapsedRealtime()
        val delta = (now - anchorElapsedRealtimeMs).coerceAtLeast(0L)
        sessionAccumulatedMs += delta
        phoneDownMonitor.stopMonitoring()

        FocusConfigStore.stopSession(getApplication())
        sendMonitorServiceAction(FocusMonitorService.ACTION_STOP)
        SoundscapeController.onFocusTimerPausedOrCompleted(getApplication())
        EconomyAndPetStore.setPetMood(PetMood.SLEEPING)

        _uiState.update { it.copy(isRunning = false, isPaused = true, isPhoneDownActive = false) }
        // R4: persist the anchor so a paused session survives process death / reboot.
        FocusSessionStore.save(getApplication(), currentAnchor())
        FocusTimerService.sync(getApplication(), isActiveSession = true)
        FocusOverlayService.sync(getApplication())
        app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playTap(getApplication())
    }

    /**
     * Milestone C7: app backgrounded. Record lastBackgroundMs in SP and start a 10s
     * grace job; if still backgrounded and running after 10s, pause the session.
     */
    fun onAppBackgrounded() {
        val state = _uiState.value
        if (!state.isRunning) return
        val app = getApplication<Application>()
        val now = System.currentTimeMillis()
        val sp = app.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
        sp.edit { putLong(GracePeriodLogic.KEY_LAST_BACKGROUND_MS, now); putLong(GracePeriodLogic.KEY_PAUSED_AT_MS, 0L); putBoolean(GracePeriodLogic.KEY_PAUSED_BY_GRACE, false) }
        graceJob?.cancel()
        graceJob = viewModelScope.launch {
            delay(GracePeriodLogic.GRACE_THRESHOLD_MS)
            if (!_uiState.value.isRunning) return@launch
            pause()
            if (!_uiState.value.isRunning && _uiState.value.isPaused) {
                app.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE).edit()
                    .putLong(GracePeriodLogic.KEY_PAUSED_AT_MS, System.currentTimeMillis())
                    .putBoolean(GracePeriodLogic.KEY_PAUSED_BY_GRACE, true)
                    .apply()
            }
        }
    }

    /**
     * Milestone C7: app returned to foreground.
     * <10s away: no-op. 10-30s: auto-resume if paused by grace. >30s: prompt "Resume?".
     */
    fun onAppForegrounded() {
        graceJob?.cancel()
        val app = getApplication<Application>()
        val sp = app.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
        val lastBg = sp.getLong(GracePeriodLogic.KEY_LAST_BACKGROUND_MS, 0L)
        if (lastBg <= 0L) return
        val pausedByGrace = sp.getBoolean(GracePeriodLogic.KEY_PAUSED_BY_GRACE, false)
        sp.edit { putLong(GracePeriodLogic.KEY_LAST_BACKGROUND_MS, 0L); putLong(GracePeriodLogic.KEY_PAUSED_AT_MS, 0L); putBoolean(GracePeriodLogic.KEY_PAUSED_BY_GRACE, false) }
        val gap = System.currentTimeMillis() - lastBg
        val state = _uiState.value
        val crossedGrace = gap >= GracePeriodLogic.GRACE_THRESHOLD_MS
        // Process-death fallback: if the grace job never got to pause the session,
        // pause it now when the user returns after the grace window.
        if (state.isRunning && crossedGrace) {
            pause()
        }
        val pausedNow = pausedByGrace || crossedGrace
        val nowState = _uiState.value
        when (GracePeriodLogic.classifyGap(gap)) {
            GracePeriodLogic.ForegroundAction.NO_OP -> Unit
            GracePeriodLogic.ForegroundAction.AUTO_RESUME -> {
                if (pausedNow && nowState.isPaused && !nowState.isRunning) startOrResume()
            }
            GracePeriodLogic.ForegroundAction.PROMPT_RESUME -> {
                if (pausedNow && nowState.isPaused && !nowState.isRunning) {
                    _uiState.update { it.copy(showGraceResumePrompt = true) }
                }
            }
        }
    }

    fun acceptGraceResume() {
        _uiState.update { it.copy(showGraceResumePrompt = false) }
        if (_uiState.value.isPaused && !_uiState.value.isRunning) startOrResume()
    }

    fun dismissGraceResume() {
        _uiState.update { it.copy(showGraceResumePrompt = false) }
    }

    /**
     * Milestone C15: on launch, if yesterday was missed and a freeze is banked,
     * auto-consume it and toast "Your shield saved your streak.".
     */
    private fun applyStreakFreezeMissedDay() {
        val app = getApplication<Application>()
        val today = StudyHistoryStore.todayKey()
        val state = StreakFreezeLogic.load(app)
        if (state.lastEvaluatedDate == today) return
        val yesterday = RetentionLogic.addDays(today, -1)
        val dailyMap = StudyHistoryStore.getDailyMinutesMap(app)
        val recovered = StudyHistoryStore.getRecoveredDates(app)
        val missedYesterday = (dailyMap[yesterday] ?: 0) <= 0 && yesterday !in recovered
        val result = if (missedYesterday && state.available > 0 && yesterday !in state.frozenDates) {
            StreakFreezeLogic.recordMissedDay(app, yesterday)
        } else {
            null
        }
        result?.toast?.let { msg ->
            runCatching { android.widget.Toast.makeText(app, msg, android.widget.Toast.LENGTH_SHORT).show() }
        }
    }

    fun reset() {
        val state = _uiState.value
        if (state.strictLockActive && FocusConfigStore.isStrictSessionLocked(getApplication())) {
            return
        }
        tickerJob?.cancel()
        FocusConfigStore.clearStrictDeadline(getApplication())
        if (state.isRunning) {
            val delta = (SystemClock.elapsedRealtime() - anchorElapsedRealtimeMs).coerceAtLeast(0L)
            sessionAccumulatedMs += delta
        }
        phoneDownMonitor.stopMonitoring()
        val completedMins = (sessionAccumulatedMs / 60_000L).toInt()
        val phoneDownMins = (phoneDownAccumulatedMs / 60_000L).toInt().coerceIn(0, completedMins.coerceAtLeast(0))
        val replaySummary = if (EconomyLogic.isPartialSessionEligible(completedMins)) {
            recordCompletedFocusMinutes(completedMins, phoneDownMins)
            val endWall = System.currentTimeMillis()
            val startWall = if (sessionStartWallMs > 0L) sessionStartWallMs else endWall - (completedMins * 60_000L)
            FocusReplayRepository.loadSessionReplay(getApplication(), startWall, endWall, state.subjectTag)
        } else null
        sessionAccumulatedMs = 0L
        phoneDownAccumulatedMs = 0L
        sessionStartWallMs = 0L
        questionLapAccumulatedMs = 0L
        questionLapCuedForCurrentLap = false

        FocusConfigStore.stopSession(getApplication())
        sendMonitorServiceAction(FocusMonitorService.ACTION_STOP)
        SoundscapeController.onFocusTimerPausedOrCompleted(getApplication())
        if (completedMins <= 0) {
            EconomyAndPetStore.setPetMood(PetMood.IDLE)
        }

        val resetDuration = when (state.mode) {
            FocusMode.Pomodoro -> 25 * 60 * 1000L
            FocusMode.DeepWork -> 50 * 60 * 1000L
            FocusMode.Custom -> state.customMinutes * 60 * 1000L
            FocusMode.Stopwatch -> 0L
        }
        _uiState.update {
            it.copy(
                totalDurationMs = resetDuration,
                remainingMs = resetDuration,
                elapsedMs = 0L,
                isRunning = false,
                isPaused = false,
                isPhoneDownActive = false,
                phoneDownMinutesSession = 0,
                sessionJustCompleted = false,
                sessionQuestionsSolved = 0,
                questionLapElapsedMs = 0L,
                questionLapOverTwoMinutes = false,
                sessionMistakeNotes = emptyList(),
                strictLockActive = false,
                strictDeadlineElapsedMs = 0L,
                lastSessionReplay = replaySummary,
                sessionId = "",
                breaksUsedThisSession = 0,
                showGraceResumePrompt = false
            )
        }
        // R4: session ended by the user — drop the saved anchor.
        FocusSessionStore.clear(getApplication())
        FocusTimerService.sync(getApplication(), isActiveSession = false)
        FocusOverlayService.sync(getApplication())
    }

    /**
     * Ticks at ~1Hz aligned to whole seconds to avoid 60Hz Compose recompositions
     * across the screen while the ring animates smoothly on the render thread.
     */
    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (true) {
                // Once the phone-down standby detector is active the screen is unattended.
                // Keep deadlines based on elapsed realtime, but reduce Compose-visible ticks.
                delay(if (phoneDownMonitor.isPhoneDownActive.value) 5_000L else 500L)
                val now = SystemClock.elapsedRealtime()
                val stepMs = (now - lastTickWallMs).coerceIn(0L, 5_000L)
                lastTickWallMs = now
                if (phoneDownMonitor.isPhoneDownActive.value) {
                    phoneDownAccumulatedMs += stepMs
                }
                questionLapAccumulatedMs += stepMs
                val lapOverTwoMins = questionLapAccumulatedMs >= 120_000L
                val shouldTriggerLapCue = lapOverTwoMins && !questionLapCuedForCurrentLap
                if (shouldTriggerLapCue) {
                    questionLapCuedForCurrentLap = true
                }
                val phoneDownMins = (phoneDownAccumulatedMs / 60_000L).toInt()
                val delta = (now - anchorElapsedRealtimeMs).coerceAtLeast(0L)
                val current = _uiState.value
                val lapSecChanged = (questionLapAccumulatedMs / 1000L) != (current.questionLapElapsedMs / 1000L)
                if (current.mode == FocusMode.Stopwatch) {
                    val nextElapsed = anchorStopwatchMs + delta
                    if (nextElapsed / 1000L != current.elapsedMs / 1000L ||
                        phoneDownMins != current.phoneDownMinutesSession ||
                        lapSecChanged ||
                        shouldTriggerLapCue
                    ) {
                        _uiState.update {
                            it.copy(
                                elapsedMs = nextElapsed,
                                phoneDownMinutesSession = phoneDownMins,
                                questionLapElapsedMs = questionLapAccumulatedMs,
                                questionLapOverTwoMinutes = lapOverTwoMins,
                                questionLapCueToken = if (shouldTriggerLapCue) it.questionLapCueToken + 1 else it.questionLapCueToken
                            )
                        }
                    }
                } else {
                    val remaining = (anchorRemainingMs - delta).coerceAtLeast(0L)
                    if (remaining <= 0L) {
                        onCountdownFinished()
                        break
                    } else if ((remaining + 999L) / 1000L != (current.remainingMs + 999L) / 1000L ||
                        phoneDownMins != current.phoneDownMinutesSession ||
                        lapSecChanged ||
                        shouldTriggerLapCue
                    ) {
                        _uiState.update {
                            it.copy(
                                remainingMs = remaining,
                                phoneDownMinutesSession = phoneDownMins,
                                questionLapElapsedMs = questionLapAccumulatedMs,
                                questionLapOverTwoMinutes = lapOverTwoMins,
                                questionLapCueToken = if (shouldTriggerLapCue) it.questionLapCueToken + 1 else it.questionLapCueToken
                            )
                        }
                    }
                }
            }
        }
    }

    private fun onCountdownFinished() {
        val state = _uiState.value
        val completedMinutes = (state.totalDurationMs / 60_000L).toInt().coerceAtLeast(1)
        val phoneDownMins = (phoneDownAccumulatedMs / 60_000L).toInt().coerceIn(0, completedMinutes)
        phoneDownMonitor.stopMonitoring()
        recordCompletedFocusMinutes(completedMinutes, phoneDownMins)
        EconomyAndPetStore.awardSessionCompletionBonus(getApplication())
        EconomyAndPetStore.checkAndAwardStreakMilestone(getApplication(), _uiState.value.streakDays)
        viewModelScope.launch {
            ReferralRepository.onFocusSessionCompleted(getApplication())
        }
        ExamCountdownWidgetProvider.updateAll(getApplication())
        app.omkar.lockedin.TodaysThreeWidgetProvider.updateAll(getApplication())
        val endWall = System.currentTimeMillis()
        val startWall = if (sessionStartWallMs > 0L) sessionStartWallMs else endWall - (completedMinutes * 60_000L)
        val replaySummary = FocusReplayRepository.loadSessionReplay(
            getApplication(),
            startWall,
            endWall,
            state.subjectTag
        )
        sessionAccumulatedMs = 0L
        phoneDownAccumulatedMs = 0L
        sessionStartWallMs = 0L
        questionLapAccumulatedMs = 0L
        questionLapCuedForCurrentLap = false

        FocusConfigStore.stopSession(getApplication())
        FocusConfigStore.clearStrictDeadline(getApplication())
        sendMonitorServiceAction(FocusMonitorService.ACTION_STOP)
        SoundscapeController.onFocusTimerPausedOrCompleted(getApplication())
        app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playTimerComplete(getApplication())
        ProductMetricsStore.record(getApplication(), ProductMetricsStore.Event.FOCUS_COMPLETE)

        val resetDuration = state.totalDurationMs
        _uiState.update {
            it.copy(
                remainingMs = resetDuration,
                isRunning = false,
                isPaused = false,
                isPhoneDownActive = false,
                phoneDownMinutesSession = 0,
                sessionJustCompleted = true,
                lastSessionReplay = replaySummary,
                lastCompletedSubjectTag = state.subjectTag.ifBlank { it.lastCompletedSubjectTag },
                strictLockActive = false,
                strictDeadlineElapsedMs = 0L,
                sessionQuestionsSolved = 0,
                questionLapElapsedMs = 0L,
                questionLapOverTwoMinutes = false,
                sessionMistakeNotes = emptyList()
            )
        }
        // R4: countdown reached zero — session complete, drop the saved anchor.
        FocusSessionStore.clear(getApplication())
        FocusTimerService.sync(getApplication(), isActiveSession = false)
        FocusOverlayService.sync(getApplication())
    }

    private fun recordCompletedFocusMinutes(minutes: Int, phoneDownMinutes: Int = 0) {
        if (minutes <= 0) return
        val state = _uiState.value
        val appCtx = getApplication<Application>()
        _pendingMicroRetroSessionId.value = "sess_${System.currentTimeMillis()}"
        viewModelScope.launch(Dispatchers.IO) {
            val (newTodayMins, streak) = StudyHistoryStore.recordSession(
                ctx = appCtx,
                minutes = minutes,
                subject = state.subjectTag,
                mode = state.mode.label,
                questionsSolved = state.sessionQuestionsSolved,
                mistakeNotes = state.sessionMistakeNotes
            )
            if (state.sessionMistakeNotes.isNotEmpty()) {
                runCatching { RevisionDeckStore.syncMistakeRevisionDeck(appCtx) }
            }
            // C6: remember last session for the resume chip.
            runCatching {
                LastSessionResumeLogic.saveLast(
                    appCtx,
                    LastSessionResumeLogic.LastSession(
                        subject = state.subjectTag.trim().ifBlank { "General" },
                        minutes = minutes,
                        mode = state.mode.label,
                        timestampMs = System.currentTimeMillis()
                    )
                )
            }
            // C15: clean day (studied minutes, zero flagged mistakes) advances freeze progress.
            if (state.sessionMistakeNotes.isEmpty() && minutes > 0) {
                runCatching { StreakFreezeLogic.recordCleanDay(appCtx, StudyHistoryStore.todayKey()) }
            }
            // C5 trigger: session recorded -> refresh cached student context.
            runCatching {
                (appCtx as? app.omkar.lockedin.Application)?.getContainer()?.studentContextRepository?.refresh()
            }
            EconomyAndPetStore.awardFocusCoins(appCtx, minutes, streak)
            if (streak > state.streakDays && streak in setOf(3, 7, 14, 21, 30, 50, 75, 100, 150, 200, 365)) {
                app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playStreakMilestone(appCtx)
            }
            leaderboardRepository.recordFocusSession(
                totalMinutes = minutes,
                phoneDownMinutes = phoneDownMinutes,
                subjectGoal = state.subjectTag,
                streak = streak
            )
            runCatching { leaderboardRepository.syncAndFetch(app.omkar.lockedin.nativeui.data.LeaderboardPeriod.DAILY) }

            kotlinx.coroutines.withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        todayFocusMinutes = newTodayMins,
                        streakDays = streak
                    )
                }
                // R2: recompute due cards / weak chapters / exam countdown after a session lands.
                refreshToday()
            }
        }
    }

    private fun sendMonitorServiceAction(action: String) {
        val ctx = getApplication<Application>()
        val svc = Intent(ctx, FocusMonitorService::class.java).apply {
            this.action = action
        }
        try {
            if (action == FocusMonitorService.ACTION_START && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ctx.startForegroundService(svc)
            } else {
                ctx.startService(svc)
            }
        } catch (_: Exception) {
        }
    }

    private fun todayString(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun dismissFocusReplay() {
        _uiState.update { it.copy(lastSessionReplay = null) }
    }

    override fun onCleared() {
        prefs.unregisterOnSharedPreferenceChangeListener(todayPrefsListener)
        tickerJob?.cancel()
        powerBreakJob?.cancel()
        phoneDownMonitor.stopMonitoring()
        super.onCleared()
    }
}
