package app.omkar.lockedin.nativeui.ui.habits

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.ReviewScheduler
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.ui.theme.ElevationLevel
import app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles
import app.omkar.lockedin.nativeui.ui.theme.LocalElevation
import app.omkar.lockedin.nativeui.ui.theme.LocalSpacing
import app.omkar.lockedin.nativeui.ui.theme.NoiseOverlay
import app.omkar.lockedin.nativeui.ui.theme.tintedSurfaceColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class WelcomeBackSnapshot(
    val streakDays: Int,
    val dueCardCount: Int,
    val daysAway: Int = 0,
    val previousStreakDays: Int = 0
)

/**
 * Pure JVM-testable return-from-absence detection logic (v3.4.1.6 G6).
 */
object WelcomeBackLogic {
    const val PREFS_NAME = "lockedin_welcome_back_prefs"
    const val KEY_LAST_OPEN_TS = "last_open_ts"
    const val KEY_SHOWN_PREFIX = "welcome_back_shown_"
    const val ABSENCE_THRESHOLD_MS = 48L * 60L * 60L * 1000L
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun computeDaysAway(lastOpenTs: Long, nowMs: Long): Int {
        if (lastOpenTs <= 0L || nowMs <= lastOpenTs) return 0
        return ((nowMs - lastOpenTs) / DAY_MS).toInt().coerceAtLeast(1)
    }

    /**
     * Returns the length of the most recent consecutive positive-study run in [dailyMap]
     * (used to tell returning users "Your N-day streak ended" when streakDays == 0).
     */
    fun computeLastRunStreak(dailyMap: Map<String, Int>): Int {
        val activeDates = dailyMap.filterValues { it > 0 }.keys.sorted()
        if (activeDates.isEmpty()) return 0
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        var run = 1
        for (i in activeDates.lastIndex downTo 1) {
            val curr = runCatching { sdf.parse(activeDates[i])?.time }.getOrNull() ?: break
            val prev = runCatching { sdf.parse(activeDates[i - 1])?.time }.getOrNull() ?: break
            val diffDays = ((curr - prev) + (DAY_MS / 2)) / DAY_MS
            if (diffDays == 1L) run++ else break
        }
        return run
    }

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
        val daysAway = computeDaysAway(lastOpenTs, nowMs)
        val previousStreak = if (streak == 0) computeLastRunStreak(dailyMap) else 0
        p.edit { putBoolean(shownKey, true) }
        return WelcomeBackSnapshot(
            streakDays = streak,
            dueCardCount = dueCards,
            daysAway = daysAway,
            previousStreakDays = previousStreak
        )
    }
}

internal object WelcomeBackMotion {
    const val SPRING_STIFFNESS: Float = 200f
    const val SPRING_DAMPING: Float = 0.85f
    const val SLIDE_START_DP: Float = 48f
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WelcomeBackSheet(
    snapshot: WelcomeBackSnapshot,
    onStartToday: () -> Unit,
    onDismiss: () -> Unit
) {
    val roles = LocalColorRoles.current
    val spacing = LocalSpacing.current
    val reducedMotion = LocalReducedMotion.current
    val l3Spec = LocalElevation.current.specFor(ElevationLevel.L3)
    val sheetSurface = tintedSurfaceColor(roles.surface, roles.surfaceTint, l3Spec.tintAlpha)
    val startOffsetPx = with(LocalDensity.current) { WelcomeBackMotion.SLIDE_START_DP.dp.toPx() }
    val slideOffsetPx = remember { Animatable(0f) }
    LaunchedEffect(reducedMotion, startOffsetPx) {
        if (reducedMotion) {
            slideOffsetPx.snapTo(0f)
        } else {
            slideOffsetPx.snapTo(startOffsetPx)
            slideOffsetPx.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    stiffness = WelcomeBackMotion.SPRING_STIFFNESS,
                    dampingRatio = WelcomeBackMotion.SPRING_DAMPING
                )
            )
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = sheetSurface,
        tonalElevation = l3Spec.shadowDp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationY = slideOffsetPx.value }
        ) {
            NoiseOverlay(
                modifier = Modifier.matchParentSize(),
                alpha = 0.035f
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.xl, vertical = spacing.m),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.welcome_back_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = roles.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (snapshot.daysAway > 0) {
                        stringResource(R.string.welcome_back_away_days, snapshot.daysAway)
                    } else {
                        stringResource(R.string.welcome_back_subtitle)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = roles.onSurfaceVariant
                )
                Text(
                    text = when {
                        snapshot.streakDays > 0 -> stringResource(R.string.welcome_back_streak_at_risk, snapshot.streakDays)
                        snapshot.previousStreakDays > 0 -> stringResource(R.string.welcome_back_streak_ended, snapshot.previousStreakDays)
                        else -> stringResource(R.string.welcome_back_fresh_start)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = roles.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.welcome_back_due_cards, snapshot.dueCardCount),
                    style = MaterialTheme.typography.bodyLarge,
                    color = roles.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = onStartToday,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.welcome_back_start_today))
                }
                Spacer(Modifier.height(spacing.l))
            }
        }
    }
}
