package app.omkar.lockedin.nativeui.ui.analytics

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.data.StudySessionRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Snapshot of the existing read-only study stores. Held so the screen can build heatmaps without
 * re-reading SharedPreferences, and so a trend-range switch never touches disk.
 */
data class AnalyticsSourceData(
    val todayKey: String = "",
    val dailyMinutes: Map<String, Int> = emptyMap(),
    val sessionsByDate: Map<String, List<StudySessionRecord>> = emptyMap(),
    val recoveredDates: Set<String> = emptySet()
)

data class AnalyticsUiState(
    val isLoading: Boolean = true,
    val window: AnalyticsEngine.TrendWindow = AnalyticsEngine.TrendWindow.WEEK,
    val source: AnalyticsSourceData = AnalyticsSourceData(),
    val report: AnalyticsEngine.AnalyticsReport? = null
)

/**
 * Analytics is strictly read-only: it reads [StudyHistoryStore] and never writes, so the timer,
 * backup and sync owners keep full ownership of study history.
 */
class AnalyticsViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(AnalyticsUiState())
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        refresh()
    }

    /** Rebuilds the report for a new rolling range from the in-memory snapshot (no disk I/O). */
    fun selectWindow(window: AnalyticsEngine.TrendWindow) {
        val current = _uiState.value
        if (current.window == window) return
        _uiState.value = current.copy(
            window = window,
            report = if (current.source.todayKey.isEmpty()) {
                current.report
            } else {
                AnalyticsEngine.buildReport(
                    dailyMinutes = current.source.dailyMinutes,
                    sessionsByDate = current.source.sessionsByDate,
                    window = window,
                    todayKey = current.source.todayKey,
                    recoveredDates = current.source.recoveredDates
                )
            }
        )
    }

    /** Reloads the snapshot. Concurrent calls collapse into the in-flight load. */
    fun refresh() {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            val source = withContext(Dispatchers.IO) { readSource() }
            val current = _uiState.value
            _uiState.value = current.copy(
                isLoading = false,
                source = source,
                report = AnalyticsEngine.buildReport(
                    dailyMinutes = source.dailyMinutes,
                    sessionsByDate = source.sessionsByDate,
                    window = current.window,
                    todayKey = source.todayKey,
                    recoveredDates = source.recoveredDates
                )
            )
        }
    }

    private fun readSource(): AnalyticsSourceData {
        val context = getApplication<Application>()
        return try {
            AnalyticsSourceData(
                todayKey = StudyHistoryStore.todayKey(),
                dailyMinutes = StudyHistoryStore.getDailyMinutesMap(context),
                sessionsByDate = StudyHistoryStore.getAllSessionsByDate(context),
                recoveredDates = StudyHistoryStore.getRecoveredDates(context)
            )
        } catch (_: Exception) {
            AnalyticsSourceData(todayKey = StudyHistoryStore.todayKey())
        }
    }
}
