package app.omkar.lockedin.nativeui.habits

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import app.omkar.lockedin.nativeui.haptics.Haptics
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.ui.theme.ElevationLevel
import app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles
import app.omkar.lockedin.nativeui.ui.theme.LocalRadius
import app.omkar.lockedin.nativeui.ui.theme.LocalSpacing
import app.omkar.lockedin.nativeui.ui.theme.NoiseOverlay
import app.omkar.lockedin.nativeui.ui.theme.elevationSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class AchievementEvent(
    val type: String,
    val message: String,
    val timestampMs: Long = System.currentTimeMillis()
)

enum class AchievementTrigger(val type: String) {
    CHAPTER_COMPLETED("chapter_completed"),
    CARD_MASTERED("card_mastered"),
    MOCK_ACED("mock_aced"),
    STREAK_HIT("streak_hit"),
    FIRST_CARD_TODAY("first_card_today")
}

/**
 * G5: Non-blocking achievement moments engine with SharedPrefs JSON history (`achievements_history`).
 */
object AchievementEngine {
    const val PREFS_NAME = "lockedin_achievements_prefs"
    const val KEY_HISTORY_JSON = "achievements_history"
    const val KEY_FIRST_CARD_DATE = "achievement_first_card_date"
    const val KEY_LAST_STREAK_MILESTONE = "achievement_last_streak_milestone"
    const val MASTERY_REPS_THRESHOLD = 3
    const val MOCK_ACE_PERCENT_THRESHOLD = 80
    val STREAK_MILESTONES = intArrayOf(7, 30, 100)

    private val _currentEvent = MutableStateFlow<AchievementEvent?>(null)
    val currentEvent: StateFlow<AchievementEvent?> = _currentEvent.asStateFlow()

    /** Optional main-safe dispatcher override for JVM tests or custom UI routing. */
    @Volatile
    var eventDispatcher: ((() -> Unit) -> Unit)? = null

    internal fun postEvent(event: AchievementEvent?) {
        val dispatcher = eventDispatcher
        if (dispatcher != null) {
            dispatcher { _currentEvent.tryEmit(event) }
            return
        }
        // MutableStateFlow.tryEmit is atomic and thread-safe from IO or Main threads.
        _currentEvent.tryEmit(event)
    }

    /** Pure evaluator returning an event for chapter completion. */
    fun evaluateChapterCompleted(chapterTitle: String, nowMs: Long = System.currentTimeMillis()): AchievementEvent =
        AchievementEvent(
            type = AchievementTrigger.CHAPTER_COMPLETED.type,
            message = "Chapter completed: ${chapterTitle.trim().ifBlank { "Done" }}",
            timestampMs = nowMs
        )

    /** Pure evaluator returning an event when a card hits mastery streak threshold. */
    fun evaluateCardMastered(repetitions: Int, nowMs: Long = System.currentTimeMillis()): AchievementEvent? =
        if (repetitions >= MASTERY_REPS_THRESHOLD) {
            AchievementEvent(
                type = AchievementTrigger.CARD_MASTERED.type,
                message = "Card mastered!",
                timestampMs = nowMs
            )
        } else null

    /** Pure evaluator returning an event when mock score reaches threshold. */
    fun evaluateMockAced(percentScore: Int, nowMs: Long = System.currentTimeMillis()): AchievementEvent? =
        if (percentScore >= MOCK_ACE_PERCENT_THRESHOLD) {
            AchievementEvent(
                type = AchievementTrigger.MOCK_ACED.type,
                message = "Mock aced ($percentScore%)!",
                timestampMs = nowMs
            )
        } else null

    /** Pure evaluator returning an event on 7, 30, or 100 day streak hits. */
    fun evaluateStreakMilestone(
        streakDays: Int,
        lastCelebratedMilestone: Int,
        nowMs: Long = System.currentTimeMillis()
    ): AchievementEvent? {
        val hit = STREAK_MILESTONES.lastOrNull { streakDays >= it && it > lastCelebratedMilestone }
            ?: return null
        return AchievementEvent(
            type = AchievementTrigger.STREAK_HIT.type,
            message = "$hit-day streak achieved!",
            timestampMs = nowMs
        )
    }

    /** Pure evaluator for first card reviewed on a given date key. */
    fun evaluateFirstCardToday(
        todayKey: String,
        lastFirstCardDate: String?,
        nowMs: Long = System.currentTimeMillis()
    ): AchievementEvent? =
        if (todayKey != lastFirstCardDate) {
            AchievementEvent(
                type = AchievementTrigger.FIRST_CARD_TODAY.type,
                message = "First card reviewed today!",
                timestampMs = nowMs
            )
        } else null

    fun appendHistoryJson(existingJson: String?, event: AchievementEvent, maxItems: Int = 100): String {
        val arr = runCatching {
            if (existingJson.isNullOrBlank()) JSONArray() else JSONArray(existingJson)
        }.getOrDefault(JSONArray())
        arr.put(
            JSONObject().apply {
                put("type", event.type)
                put("message", event.message)
                put("timestamp", event.timestampMs)
            }
        )
        val trimmed = JSONArray()
        val start = (arr.length() - maxItems).coerceAtLeast(0)
        for (i in start until arr.length()) {
            trimmed.put(arr.get(i))
        }
        return trimmed.toString()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun emit(context: Context, event: AchievementEvent) {
        val p = prefs(context)
        val nextJson = appendHistoryJson(p.getString(KEY_HISTORY_JSON, null), event)
        p.edit { putString(KEY_HISTORY_JSON, nextJson) }
        postEvent(event)
    }

    fun dismissCurrent() {
        postEvent(null)
    }

    fun onChapterCompleted(context: Context, chapterTitle: String) {
        emit(context, evaluateChapterCompleted(chapterTitle))
    }

    fun onCardReviewed(context: Context, todayKey: String, repetitions: Int, isGoodOrEasy: Boolean) {
        val p = prefs(context)
        evaluateFirstCardToday(todayKey, p.getString(KEY_FIRST_CARD_DATE, null))?.let {
            p.edit { putString(KEY_FIRST_CARD_DATE, todayKey) }
            emit(context, it)
        }
        if (isGoodOrEasy) {
            evaluateCardMastered(repetitions)?.let { emit(context, it) }
        }
    }

    fun onMockCompleted(context: Context, percentScore: Int) {
        evaluateMockAced(percentScore)?.let { emit(context, it) }
    }

    fun onStreakUpdated(context: Context, streakDays: Int) {
        val p = prefs(context)
        val last = p.getInt(KEY_LAST_STREAK_MILESTONE, 0)
        evaluateStreakMilestone(streakDays, last)?.let { event ->
            val milestone = STREAK_MILESTONES.lastOrNull { streakDays >= it } ?: streakDays
            p.edit { putInt(KEY_LAST_STREAK_MILESTONE, milestone) }
            emit(context, event)
        }
    }

    fun loadHistory(context: Context): List<AchievementEvent> {
        val raw = prefs(context).getString(KEY_HISTORY_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        AchievementEvent(
                            type = obj.optString("type", ""),
                            message = obj.optString("message", ""),
                            timestampMs = obj.optLong("timestamp", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * Non-blocking animated celebration toast at bottom of screen (3s auto-dismiss, respects reduced motion).
 */
@Composable
fun AchievementToastHost(modifier: Modifier = Modifier) {
    val event by AchievementEngine.currentEvent.collectAsState()
    val roles = LocalColorRoles.current
    val radius = LocalRadius.current
    val spacing = LocalSpacing.current
    val reducedMotion = LocalReducedMotion.current
    val view = LocalView.current

    LaunchedEffect(event?.timestampMs) {
        if (event != null) {
            delay(120L)
            runCatching { Haptics.celebrate(view) }
            delay(2_880L)
            AchievementEngine.dismissCurrent()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = 96.dp, start = 20.dp, end = 20.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = event != null,
            enter = if (reducedMotion) fadeIn(spring(stiffness = Spring.StiffnessHigh))
            else scaleIn(
                initialScale = 0.8f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(),
            exit = if (reducedMotion) fadeOut(spring(stiffness = Spring.StiffnessHigh))
            else scaleOut(targetScale = 0.9f) + fadeOut()
        ) {
            val active = event ?: return@AnimatedVisibility
            val toastShape = RoundedCornerShape(radius.l)
            Box(
                modifier = Modifier.elevationSurface(
                    level = ElevationLevel.L4,
                    shape = toastShape,
                    surfaceColor = roles.surface,
                    borderColor = roles.primary.copy(alpha = 0.5f)
                )
            ) {
                NoiseOverlay(
                    modifier = Modifier.matchParentSize(),
                    alpha = 0.045f
                )
                Row(
                    modifier = Modifier.padding(horizontal = spacing.l, vertical = spacing.m),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = roles.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = active.message,
                        style = MaterialTheme.typography.titleSmall,
                        color = roles.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
