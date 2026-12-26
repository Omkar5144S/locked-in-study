package app.omkar.lockedin.nativeui.ui.habits

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.ReviewScheduler
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class WelcomeBackSnapshot(
    val streakDays: Int,
    val dueCardCount: Int
)

/**
 * Pure JVM-testable return-from-absence detection logic (v3.4.1.6 G6).
 */
object WelcomeBackLogic {
    const val PREFS_NAME = "lockedin_welcome_back_prefs"
    const val KEY_LAST_OPEN_TS = "last_open_ts"
    const val KEY_SHOWN_PREFIX = "welcome_back_shown_"
    const val ABSENCE_THRESHOLD_MS = 48L * 60L * 60L * 1000L

    fun dateKey(nowMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(nowMs))

    fun shouldShow(
        lastOpenTs: Long,
        nowMs: Long,
        hasAnyHistory: Boolean,
        alreadyShownToday: Boolean
    ): Boolean {
        if (!hasAnyHistory || alreadyShownToday || lastOpenTs <= 0L) return false
        return (nowMs - lastOpenTs) > ABSENCE_THRESHOLD_MS
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Checks absence BEFORE updating `last_open_ts`, then ALWAYS updates `last_open_ts`.
     * Returns [WelcomeBackSnapshot] once per absence when user has prior history.
     */
    fun checkAndUpdateOnOpen(
        context: Context,
        nowMs: Long = System.currentTimeMillis()
    ): WelcomeBackSnapshot? {
        val p = prefs(context)
        val lastOpenTs = p.getLong(KEY_LAST_OPEN_TS, 0L)
        val today = dateKey(nowMs)
        val shownKey = "$KEY_SHOWN_PREFIX$today"
        val alreadyShown = p.getBoolean(shownKey, false)

        // Always update last_open_ts on every app open
        p.edit { putLong(KEY_LAST_OPEN_TS, nowMs) }

        val dailyMap = StudyHistoryStore.getDailyMinutesMap(context)
        val decks = RevisionDeckStore.loadAllDecks(context)
        val hasHistory = dailyMap.values.any { it > 0 } || decks.any { it.cards.isNotEmpty() }

        if (!shouldShow(lastOpenTs, nowMs, hasHistory, alreadyShown)) {
            return null
        }

        val todayKey = StudyHistoryStore.todayKey()
        val streak = StudyHistoryStore.computeCurrentStreak(
            dailyMap,
            todayKey,
            StudyHistoryStore.getRecoveredDates(context)
        )
        val dueCards = decks.sumOf { ReviewScheduler.dueCards(it.cards, nowMs).size }
        p.edit { putBoolean(shownKey, true) }
        return WelcomeBackSnapshot(streakDays = streak, dueCardCount = dueCards)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WelcomeBackSheet(
    snapshot: WelcomeBackSnapshot,
    onStartToday: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.welcome_back_title),
                style = MaterialTheme.typography.headlineLarge,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.welcome_back_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Text(
                text = if (snapshot.streakDays > 0) {
                    stringResource(R.string.welcome_back_streak_at_risk, snapshot.streakDays)
                } else {
                    stringResource(R.string.welcome_back_fresh_start)
                },
                style = MaterialTheme.typography.titleMedium,
                color = palette.primary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.welcome_back_due_cards, snapshot.dueCardCount),
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textPrimary
            )
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = onStartToday,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.welcome_back_start_today))
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
