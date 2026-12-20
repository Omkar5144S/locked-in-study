package app.omkar.lockedin.nativeui.data

import android.content.Context
import androidx.core.content.edit

enum class DailyQuestId(
    val id: String,
    val title: String,
    val target: Int,
    val rewardCoins: Int,
    val rewardPetXp: Int
) {
    REVIEW_CARDS("review_cards", "Review 10 due cards", 10, 20, 25),
    FOCUS_25M("focus_25m", "Complete 25m focus", 25, 25, 30),
    PYQ_10("pyq_10", "Solve 10 PYQs", 10, 25, 30)
}

data class DailyQuestProgress(
    val dayKey: String,
    val reviewCards: Int = 0,
    val focusMinutes: Int = 0,
    val pyqSolved: Int = 0,
    val claimedIds: Set<DailyQuestId> = emptySet()
)

data class DailyQuestItem(
    val quest: DailyQuestId,
    val progress: Int,
    val target: Int,
    val completed: Boolean,
    val claimed: Boolean
)

data class PetReactionMessage(
    val title: String,
    val subtitle: String,
    val celebrate: Boolean
)

/**
 * Pure-JVM daily quest, streak milestone, and pet reaction logic.
 * Coins remain strictly cosmetic (themes/pets/accessories/treats); no pay-to-win.
 */
object DailyQuestEngine {
    val STREAK_MILESTONES = listOf(3, 7, 14, 30, 60, 100)

    fun evaluateQuests(progress: DailyQuestProgress): List<DailyQuestItem> =
        DailyQuestId.entries.map { q ->
            val raw = when (q) {
                DailyQuestId.REVIEW_CARDS -> progress.reviewCards
                DailyQuestId.FOCUS_25M -> progress.focusMinutes
                DailyQuestId.PYQ_10 -> progress.pyqSolved
            }.coerceAtLeast(0)
            val clamped = raw.coerceAtMost(q.target)
            DailyQuestItem(
                quest = q,
                progress = clamped,
                target = q.target,
                completed = raw >= q.target,
                claimed = q in progress.claimedIds
            )
        }

    fun nextStreakMilestone(streakDays: Int): Int? =
        STREAK_MILESTONES.firstOrNull { it > streakDays.coerceAtLeast(0) }

    fun newlyReachedMilestone(streakDays: Int, claimedMilestones: Set<Int>): Int? =
        STREAK_MILESTONES.lastOrNull { it <= streakDays && it !in claimedMilestones }

    fun streakMilestoneCoins(milestoneDays: Int): Int = (milestoneDays * 5).coerceIn(15, 250)

    fun streakMilestonePetXp(milestoneDays: Int): Int = (milestoneDays * 3).coerceIn(15, 150)

    fun reactionForMock(accuracyPercent: Int, answeredCount: Int): PetReactionMessage = when {
        answeredCount <= 0 -> PetReactionMessage(
            title = "Ready when you are",
            subtitle = "Try a 15-minute drill to warm up.",
            celebrate = false
        )
        accuracyPercent >= 75 -> PetReactionMessage(
            title = "Sharp accuracy ($accuracyPercent%)",
            subtitle = "Lock in your winning pattern and review the few misses.",
            celebrate = true
        )
        accuracyPercent >= 50 -> PetReactionMessage(
            title = "Solid rep ($accuracyPercent%)",
            subtitle = "Tag your silly mistakes in Autopsy to turn 50s into 80s.",
            celebrate = true
        )
        else -> PetReactionMessage(
            title = "Tough set — good data",
            subtitle = "Your weak chapters are mapped. One 10m repair session next.",
            celebrate = false
        )
    }

    fun reactionForReview(cardsReviewed: Int): PetReactionMessage = if (cardsReviewed >= 10) {
        PetReactionMessage(
            title = "$cardsReviewed cards locked in",
            subtitle = "Memory decay pushed back for today.",
            celebrate = true
        )
    } else {
        PetReactionMessage(
            title = "$cardsReviewed cards reviewed",
            subtitle = "Every quick recall keeps the curve flat.",
            celebrate = cardsReviewed > 0
        )
    }
}

object DailyQuestStore {
    private const val PREFS = "lockedin_daily_quests"
    private const val KEY_DAY = "day_key"
    private const val KEY_REVIEW = "review_cards"
    private const val KEY_FOCUS = "focus_minutes"
    private const val KEY_PYQ = "pyq_solved"
    private const val KEY_CLAIMED = "claimed_ids"
    private const val KEY_MILESTONES = "claimed_milestones"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun readProgress(context: Context, todayKey: String = StudyHistoryStore.todayKey()): DailyQuestProgress {
        val p = prefs(context)
        if (p.getString(KEY_DAY, null) != todayKey) {
            p.edit()
                .putString(KEY_DAY, todayKey)
                .putInt(KEY_REVIEW, 0)
                .putInt(KEY_FOCUS, 0)
                .putInt(KEY_PYQ, 0)
                .putStringSet(KEY_CLAIMED, emptySet())
                .apply()
            return DailyQuestProgress(dayKey = todayKey)
        }
        val claimed = (p.getStringSet(KEY_CLAIMED, emptySet()) ?: emptySet())
            .mapNotNull { id -> DailyQuestId.entries.firstOrNull { it.id == id } }
            .toSet()
        return DailyQuestProgress(
            dayKey = todayKey,
            reviewCards = p.getInt(KEY_REVIEW, 0).coerceAtLeast(0),
            focusMinutes = p.getInt(KEY_FOCUS, 0).coerceAtLeast(0),
            pyqSolved = p.getInt(KEY_PYQ, 0).coerceAtLeast(0),
            claimedIds = claimed
        )
    }

    @Synchronized
    fun recordFocusMinutes(context: Context, minutes: Int, todayKey: String = StudyHistoryStore.todayKey()): DailyQuestProgress {
        val cur = readProgress(context, todayKey)
        if (minutes <= 0) return cur
        val next = cur.focusMinutes + minutes
        prefs(context).edit { putInt(KEY_FOCUS, next) }
        return cur.copy(focusMinutes = next)
    }

    @Synchronized
    fun recordReviewCards(context: Context, cards: Int, todayKey: String = StudyHistoryStore.todayKey()): DailyQuestProgress {
        val cur = readProgress(context, todayKey)
        if (cards <= 0) return cur
        val next = cur.reviewCards + cards
        prefs(context).edit { putInt(KEY_REVIEW, next) }
        return cur.copy(reviewCards = next)
    }

    @Synchronized
    fun recordPyqSolved(context: Context, count: Int, todayKey: String = StudyHistoryStore.todayKey()): DailyQuestProgress {
        val cur = readProgress(context, todayKey)
        if (count <= 0) return cur
        val next = cur.pyqSolved + count
        prefs(context).edit { putInt(KEY_PYQ, next) }
        return cur.copy(pyqSolved = next)
    }

    @Synchronized
    fun markQuestClaimed(context: Context, questId: DailyQuestId, todayKey: String = StudyHistoryStore.todayKey()): Boolean {
        val cur = readProgress(context, todayKey)
        if (questId in cur.claimedIds) return false
        val item = DailyQuestEngine.evaluateQuests(cur).firstOrNull { it.quest == questId } ?: return false
        if (!item.completed) return false
        val nextClaimed = (cur.claimedIds + questId).map { it.id }.toSet()
        prefs(context).edit { putStringSet(KEY_CLAIMED, nextClaimed) }
        return true
    }

    @Synchronized
    fun getClaimedMilestones(context: Context): Set<Int> =
        (prefs(context).getStringSet(KEY_MILESTONES, emptySet()) ?: emptySet())
            .mapNotNull { it.toIntOrNull() }
            .toSet()

    @Synchronized
    fun markMilestoneClaimed(context: Context, milestoneDays: Int): Boolean {
        val current = getClaimedMilestones(context)
        if (milestoneDays in current) return false
        val next = (current + milestoneDays).map { it.toString() }.toSet()
        prefs(context).edit { putStringSet(KEY_MILESTONES, next) }
        return true
    }
}
