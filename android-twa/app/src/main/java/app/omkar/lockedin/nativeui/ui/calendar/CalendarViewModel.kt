package app.omkar.lockedin.nativeui.ui.calendar

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import app.omkar.lockedin.nativeui.data.AcademicStreams
import app.omkar.lockedin.nativeui.data.DayStudySummary
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.ui.home.FocusViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class CalendarViewMode {
    Heatmap12Weeks,
    Monthly
}

data class CalendarUiState(
    val dailyMinutes: Map<String, Int> = emptyMap(),
    val selectedDateKey: String = StudyHistoryStore.todayKey(),
    val selectedDaySummary: DayStudySummary = DayStudySummary(
        dateKey = StudyHistoryStore.todayKey(),
        totalMinutes = 0,
        sessions = emptyList(),
        subjectMinutes = emptyMap()
    ),
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val total12WeekMinutes: Int = 0,
    val activeDays12Weeks: Int = 0,
    val viewMode: CalendarViewMode = CalendarViewMode.Heatmap12Weeks,
    val displayedYear: Int = Calendar.getInstance().get(Calendar.YEAR),
    val displayedMonth: Int = Calendar.getInstance().get(Calendar.MONTH),
    val streamSubjects: List<String> = AcademicStreams.SCIENCE_STREAM.subjects
)

class CalendarViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(CalendarUiState())
    val uiState: StateFlow<CalendarUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        val ctx = getApplication<Application>()
        val dailyMap = StudyHistoryStore.getDailyMinutesMap(ctx)
        val today = StudyHistoryStore.todayKey()
        val selectedKey = _uiState.value.selectedDateKey.ifBlank { today }
        val summary = StudyHistoryStore.getDaySummary(ctx, selectedKey)

        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        var total12W = 0
        var active12W = 0
        for (i in 0 until 84) {
            val k = fmt.format(cal.time)
            val m = dailyMap[k] ?: 0
            if (m > 0) {
                total12W += m
                active12W++
            }
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }

        val prefs = ctx.getSharedPreferences(FocusViewModel.PREFS_NAME, Context.MODE_PRIVATE)
        val subjects = AcademicStreams.getSubjectsForStream(prefs)

        _uiState.update {
            it.copy(
                dailyMinutes = dailyMap,
                selectedDateKey = selectedKey,
                selectedDaySummary = summary,
                currentStreak = StudyHistoryStore.computeCurrentStreak(
                    dailyMap,
                    today,
                    StudyHistoryStore.getRecoveredDates(ctx)
                ),
                longestStreak = StudyHistoryStore.computeLongestStreak(dailyMap),
                total12WeekMinutes = total12W,
                activeDays12Weeks = active12W,
                streamSubjects = subjects
            )
        }
    }

    fun selectDate(dateKey: String) {
        val summary = StudyHistoryStore.getDaySummary(getApplication(), dateKey)
        _uiState.update {
            it.copy(
                selectedDateKey = dateKey,
                selectedDaySummary = summary
            )
        }
    }

    fun setViewMode(mode: CalendarViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
    }

    fun shiftMonth(delta: Int) {
        val current = _uiState.value
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, current.displayedYear)
            set(Calendar.MONTH, current.displayedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        _uiState.update {
            it.copy(
                displayedYear = cal.get(Calendar.YEAR),
                displayedMonth = cal.get(Calendar.MONTH)
            )
        }
    }

    fun logManualSession(dateKey: String, minutes: Int, subject: String) {
        if (minutes <= 0) return
        val appCtx = getApplication<Application>()
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            StudyHistoryStore.recordSession(
                ctx = appCtx,
                dateKey = dateKey,
                minutes = minutes,
                subject = subject,
                mode = "Quick Log"
            )
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                refresh()
            }
        }
    }
}
