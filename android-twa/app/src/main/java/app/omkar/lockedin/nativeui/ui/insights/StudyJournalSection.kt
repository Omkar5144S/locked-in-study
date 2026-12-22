package app.omkar.lockedin.nativeui.ui.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.Application as LockedInApplication
import app.omkar.lockedin.nativeui.data.ClassLevelFilter
import app.omkar.lockedin.nativeui.data.JournalDaySummary
import app.omkar.lockedin.nativeui.data.RetentionLogic
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.data.StudyJournalEngine
import app.omkar.lockedin.nativeui.ui.home.FocusViewModel
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Read-only Auto Study Journal section for Insights (Milestone B5).
 * Displays Today + past 6 days; tap any row to expand breakdown.
 */
@Composable
fun StudyJournalSection(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var entries by remember { mutableStateOf<List<JournalDaySummary>>(emptyList()) }
    var expandedDateKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        entries = withContext(Dispatchers.IO) {
            runCatching {
                val todayKey = StudyHistoryStore.todayKey()
                val dateKeys = (0..6).map { offset -> RetentionLogic.addDays(todayKey, -offset) }
                val dailyMap = StudyHistoryStore.getDailyMinutesMap(context)
                val sessionCounts = dateKeys.associateWith { key ->
                    StudyHistoryStore.getSessionsForDate(context, key).size
                }
                val app = context.applicationContext as? LockedInApplication
                val container = app?.getContainer()
                val attempts = container?.pyqAttemptRepository?.getAll().orEmpty()
                val imported = context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, android.content.Context.MODE_PRIVATE)
                    .getBoolean("syllabus_imported_jee_main", false)
                val syllabusPct = if (imported && container != null) {
                    val classConfig = ClassLevelFilter.readConfig(context)
                    runCatching {
                        container.syllabusRepository.getCompletion(
                            chapterFilter = { ClassLevelFilter.isVisible(it.classLevel, classConfig) }
                        ).masteryPercent
                    }.getOrNull()
                } else null
                val streak = context.getSharedPreferences(FocusViewModel.PREFS_NAME, android.content.Context.MODE_PRIVATE)
                    .getInt("streak_days", 0)
                StudyJournalEngine.buildLastDays(
                    dateKeysDesc = dateKeys,
                    dailyMinutes = dailyMap,
                    sessionCountsByDate = sessionCounts,
                    attempts = attempts,
                    syllabusCompletionPct = syllabusPct,
                    streakDays = streak
                )
            }.getOrDefault(emptyList())
        }
    }

    if (entries.isEmpty()) return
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
        Text(
            text = "Study Journal",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Auto-generated from your focus sessions and PYQ attempts.",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )

        entries.forEach { day ->
            val isExpanded = expandedDateKey == day.dateKey
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(SlateBorder.copy(alpha = 0.14f))
                    .clickable {
                        expandedDateKey = if (isExpanded) null else day.dateKey
                    }
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = day.oneLineSummary(),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (day.label == "Today") TextPrimary else TextSecondary,
                    fontWeight = if (day.label == "Today") FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = if (isExpanded) 3 else 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isExpanded) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Sessions: ${day.sessionsCount}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text("Correct: ${day.questionsCorrect}/${day.questionsAttempted}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    if (day.syllabusCompletionPct != null || day.streakDays > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            day.syllabusCompletionPct?.let {
                                Text("Syllabus: $it%", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            if (day.streakDays > 0) {
                                Text("Streak: ${day.streakDays}d", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}
