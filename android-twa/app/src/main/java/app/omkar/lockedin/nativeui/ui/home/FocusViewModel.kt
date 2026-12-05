package app.omkar.lockedin.nativeui.ui.home

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.omkar.lockedin.FocusAccessibilityService
import app.omkar.lockedin.FocusConfigStore
import app.omkar.lockedin.FocusMonitorService
import app.omkar.lockedin.nativeui.audio.SoundscapeController
import app.omkar.lockedin.nativeui.data.AcademicStreams
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.data.PetMood
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class FocusMode(val label: String, val defaultMinutes: Int) {
    Pomodoro("Pomodoro 25m", 25),
    DeepWork("Deep Work 50m", 50),
    Custom("Custom", 35),
    Stopwatch("Stopwatch", 0)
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
    val streakDays: Int = 0,
    val todayFocusMinutes: Int = 0,
    val studentInitials: String = "OM",
    val streamSubjects: List<String> = AcademicStreams.SCIENCE_STREAM.subjects,
    val sessionJustCompleted: Boolean = false
) {
    val progress: Float
        get() = when {
            mode == FocusMode.Stopwatch -> ((elapsedMs % 60_000L) / 60_000f).coerceIn(0f, 1f)
            totalDurationMs <= 0L -> 0f
            else -> ((totalDurationMs - remainingMs).toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
        }

    val formattedTime: String
        get() {
            val ms = if (mode == FocusMode.Stopwatch) elapsedMs else remainingMs
            val totalSeconds = (ms.coerceAtLeast(0L) + 999L) / 1000L
            val displaySeconds = if (mode == FocusMode.Stopwatch) ms / 1000L else totalSeconds
            val hours = displaySeconds / 3600L
            val minutes = (displaySeconds % 3600L) / 60L
            val seconds = displaySeconds % 60L
            return if (hours > 0L) {
                String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format(Locale.US, "%02d:%02d", minutes, seconds)
            }
        }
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
        const val KEY_STRICT_MODE = "strict_focus_mode"
        const val KEY_STUDENT_INITIALS = "student_initials"
        const val KEY_STUDENT_NAME = "student_display_name"
        const val KEY_STUDENT_TARGET = "student_exam_target"
    }

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<FocusUiState> = _uiState.asStateFlow()

    private var tickerJob: Job? = null
    private var anchorElapsedRealtimeMs: Long = 0L
    private var anchorRemainingMs: Long = 0L
    private var anchorStopwatchMs: Long = 0L
    private var sessionAccumulatedMs: Long = 0L

    private fun loadInitialState(): FocusUiState {
        val today = todayString()
        val savedDate = prefs.getString(KEY_TODAY_DATE, "") ?: ""
        val todayMins = if (savedDate == today) prefs.getInt(KEY_TODAY_MINUTES, 0) else 0
        if (savedDate != today) {
            prefs.edit().putString(KEY_TODAY_DATE, today).putInt(KEY_TODAY_MINUTES, 0).apply()
        }

        val customMins = prefs.getInt(KEY_CUSTOM_MINUTES, 35).coerceIn(5, 180)
        val a11yEnabled = FocusAccessibilityService.isServiceEnabled(getApplication())
        val strictPref = prefs.getBoolean(KEY_STRICT_MODE, false) && a11yEnabled

        return FocusUiState(
            mode = FocusMode.Pomodoro,
            customMinutes = customMins,
            totalDurationMs = 25 * 60 * 1000L,
            remainingMs = 25 * 60 * 1000L,
            subjectTag = prefs.getString(KEY_SUBJECT_TAG, "") ?: "",
            strictModeEnabled = strictPref,
            accessibilityEnabled = a11yEnabled,
            streakDays = prefs.getInt(KEY_STREAK_DAYS, 0),
            todayFocusMinutes = todayMins,
            studentInitials = prefs.getString(KEY_STUDENT_INITIALS, "OM") ?: "OM",
            streamSubjects = AcademicStreams.getSubjectsForStream(prefs)
        )
    }

    fun refreshAccessibilityStatus() {
        val ctx = getApplication<Application>()
        val a11yEnabled = FocusAccessibilityService.isServiceEnabled(ctx)
        val strictPref = (prefs.getBoolean(KEY_STRICT_MODE, false) || FocusConfigStore.isStrictFocusMode(ctx)) && a11yEnabled
        _uiState.update { state ->
            state.copy(
                accessibilityEnabled = a11yEnabled,
                strictModeEnabled = if (!a11yEnabled) false else strictPref
            )
        }
    }

    fun refreshFromPrefs() {
        val ctx = getApplication<Application>()
        val today = todayString()
        val dailyMap = StudyHistoryStore.getDailyMinutesMap(ctx)
        val todayMins = dailyMap[today] ?: prefs.getInt(KEY_TODAY_MINUTES, 0)
        val streak = StudyHistoryStore.computeCurrentStreak(dailyMap, today)
            .coerceAtLeast(prefs.getInt(KEY_STREAK_DAYS, 0))
        val a11yEnabled = FocusAccessibilityService.isServiceEnabled(ctx)
        val strictPref = (prefs.getBoolean(KEY_STRICT_MODE, false) || FocusConfigStore.isStrictFocusMode(ctx)) && a11yEnabled
        _uiState.update { state ->
            state.copy(
                todayFocusMinutes = todayMins,
                streakDays = streak,
                studentInitials = prefs.getString(KEY_STUDENT_INITIALS, "OM") ?: "OM",
                streamSubjects = AcademicStreams.getSubjectsForStream(prefs),
                accessibilityEnabled = a11yEnabled,
                strictModeEnabled = strictPref
            )
        }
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

    fun adjustCustomMinutes(delta: Int) {
        if (_uiState.value.isRunning) return
        val updated = (_uiState.value.customMinutes + delta).coerceIn(5, 180)
        prefs.edit().putInt(KEY_CUSTOM_MINUTES, updated).apply()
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

    fun updateSubjectTag(tag: String) {
        val sanitized = tag.take(48)
        prefs.edit().putString(KEY_SUBJECT_TAG, sanitized).apply()
        _uiState.update { it.copy(subjectTag = sanitized) }
    }

    fun setStrictMode(enabled: Boolean): Boolean {
        val ctx = getApplication<Application>()
        val a11yEnabled = FocusAccessibilityService.isServiceEnabled(ctx)
        if (enabled && !a11yEnabled) {
            return false // Caller should prompt/open Accessibility Settings
        }
        prefs.edit().putBoolean(KEY_STRICT_MODE, enabled).apply()
        FocusConfigStore.setStrictFocusMode(ctx, enabled)
        FocusConfigStore.setBlockShorts(ctx, enabled)
        FocusConfigStore.setYoutubeStudyOnly(ctx, enabled)
        _uiState.update {
            it.copy(strictModeEnabled = enabled, accessibilityEnabled = a11yEnabled)
        }
        return true
    }

    fun startOrResume() {
        val state = _uiState.value
        if (state.isRunning) return

        val now = SystemClock.elapsedRealtime()
        anchorElapsedRealtimeMs = now
        anchorRemainingMs = state.remainingMs
        anchorStopwatchMs = state.elapsedMs
        if (!state.isPaused) {
            sessionAccumulatedMs = 0L
        }

        val ctx = getApplication<Application>()
        val mins = if (state.mode == FocusMode.Stopwatch) 120 else ((state.remainingMs / 60_000L).toInt().coerceAtLeast(1))
        val secs = if (state.mode == FocusMode.Stopwatch) 0 else ((state.remainingMs / 1000L).toInt().coerceAtLeast(60))
        FocusConfigStore.startSession(ctx, mins, secs, null)
        FocusMonitorService.refreshAllowlistInMemory(ctx)
        sendMonitorServiceAction(FocusMonitorService.ACTION_START)
        SoundscapeController.onFocusTimerStarted(ctx)
        EconomyAndPetStore.setPetMood(PetMood.STUDYING)

        _uiState.update { it.copy(isRunning = true, isPaused = false, sessionJustCompleted = false) }
        startTicker()
    }

    fun pause() {
        val state = _uiState.value
        if (!state.isRunning) return
        tickerJob?.cancel()
        val delta = (SystemClock.elapsedRealtime() - anchorElapsedRealtimeMs).coerceAtLeast(0L)
        sessionAccumulatedMs += delta

        FocusConfigStore.stopSession(getApplication())
        sendMonitorServiceAction(FocusMonitorService.ACTION_STOP)
        SoundscapeController.onFocusTimerPausedOrCompleted(getApplication())
        EconomyAndPetStore.setPetMood(PetMood.SLEEPING)

        _uiState.update { it.copy(isRunning = false, isPaused = true) }
    }

    fun reset() {
        tickerJob?.cancel()
        val state = _uiState.value
        if (state.isRunning) {
            val delta = (SystemClock.elapsedRealtime() - anchorElapsedRealtimeMs).coerceAtLeast(0L)
            sessionAccumulatedMs += delta
        }
        val completedMins = (sessionAccumulatedMs / 60_000L).toInt()
        if (completedMins > 0 && state.mode == FocusMode.Stopwatch) {
            recordCompletedFocusMinutes(completedMins)
        }
        sessionAccumulatedMs = 0L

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
                sessionJustCompleted = false
            )
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (true) {
                val now = SystemClock.elapsedRealtime()
                val delta = (now - anchorElapsedRealtimeMs).coerceAtLeast(0L)
                val current = _uiState.value
                if (current.mode == FocusMode.Stopwatch) {
                    _uiState.update { it.copy(elapsedMs = anchorStopwatchMs + delta) }
                } else {
                    val remaining = (anchorRemainingMs - delta).coerceAtLeast(0L)
                    if (remaining <= 0L) {
                        onCountdownFinished()
                        break
                    } else {
                        _uiState.update { it.copy(remainingMs = remaining) }
                    }
                }
                delay(16L) // ~60–120Hz smooth ring interpolation
            }
        }
    }

    private fun onCountdownFinished() {
        val state = _uiState.value
        val completedMinutes = (state.totalDurationMs / 60_000L).toInt().coerceAtLeast(1)
        recordCompletedFocusMinutes(completedMinutes)
        sessionAccumulatedMs = 0L

        FocusConfigStore.stopSession(getApplication())
        sendMonitorServiceAction(FocusMonitorService.ACTION_STOP)
        SoundscapeController.onFocusTimerPausedOrCompleted(getApplication())

        val resetDuration = state.totalDurationMs
        _uiState.update {
            it.copy(
                remainingMs = resetDuration,
                isRunning = false,
                isPaused = false,
                sessionJustCompleted = true
            )
        }
    }

    private fun recordCompletedFocusMinutes(minutes: Int) {
        if (minutes <= 0) return
        val state = _uiState.value
        val (newTodayMins, streak) = StudyHistoryStore.recordSession(
            ctx = getApplication(),
            minutes = minutes,
            subject = state.subjectTag,
            mode = state.mode.label
        )
        EconomyAndPetStore.awardFocusCoins(getApplication(), minutes, streak)

        _uiState.update {
            it.copy(
                todayFocusMinutes = newTodayMins,
                streakDays = streak
            )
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

    private fun yesterdayString(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    override fun onCleared() {
        tickerJob?.cancel()
        super.onCleared()
    }
}
