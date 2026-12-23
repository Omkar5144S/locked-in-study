package app.omkar.lockedin.nativeui.data

import android.content.Context
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.BodyCheckInEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Pure scoring & streak logic for Body stats (v3.3.0.4 Group 1).
 */
object BodyLogic {
    const val MAX_DAILY_XP = 20
    const val MIN_SLEEP_HRS = 0f
    const val MAX_SLEEP_HRS = 12f
    const val MIN_WATER_GLASSES = 0
    const val MAX_WATER_GLASSES = 12
    const val MIN_EXERCISE_MIN = 0
    const val MAX_EXERCISE_MIN = 120

    val SLEEP_CHIPS = listOf(6f, 7f, 8f, 9f)
    val WATER_CHIPS = listOf(4, 6, 8, 10)
    val EXERCISE_CHIPS = listOf(0, 15, 30, 60, 90)

    private val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun formatDate(date: LocalDate): String = date.format(DATE_FMT)

    fun parseDate(date: String): LocalDate? = runCatching { LocalDate.parse(date, DATE_FMT) }.getOrNull()

    fun todayDateKey(): String = formatDate(LocalDate.now())

    /**
     * Pure daily XP formula:
     * - sleep: >= 7h -> 5, 6..<7h -> 3, < 6h -> 1
     * - water: >= 8 -> 5, 4..7 -> 3, < 4 -> 1
     * - exercise: >= 30min -> 10, 15..<30 -> 6, < 15 -> 2
     * Capped at [MAX_DAILY_XP] (20).
     */
    fun bodyXpFor(sleepHrs: Float, waterGlasses: Int, exerciseMin: Int): Int {
        val sleepXp = when {
            sleepHrs >= 7f -> 5
            sleepHrs >= 6f -> 3
            else -> 1
        }
        val waterXp = when {
            waterGlasses >= 8 -> 5
            waterGlasses >= 4 -> 3
            else -> 1
        }
        val exerciseXp = when {
            exerciseMin >= 30 -> 10
            exerciseMin >= 15 -> 6
            else -> 2
        }
        return minOf(sleepXp + waterXp + exerciseXp, MAX_DAILY_XP)
    }

    /** Computes signed XP delta when editing an existing check-in (may be negative). */
    fun computeXpDelta(oldXp: Int, newXp: Int): Int = newXp - oldXp

    /**
     * Computes consecutive-day wellness streak ending at [today].
     * - Missing [today] -> 0
     * - Present [today], missing yesterday -> 1
     * - Consecutive days going back until first gap.
     */
    fun computeWellnessStreakFromDates(
        dates: Set<String>,
        today: LocalDate = LocalDate.now()
    ): Int {
        if (formatDate(today) !in dates) return 0
        var streak = 0
        var cursor = today
        while (formatDate(cursor) in dates) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    /** Inclusive [start, end] date keys for the last [days] days ending on [today]. */
    fun recentDateWindow(days: Int, today: LocalDate = LocalDate.now()): Pair<String, String> {
        val safeDays = days.coerceAtLeast(1)
        val start = today.minusDays((safeDays - 1).toLong())
        return formatDate(start) to formatDate(today)
    }

    /** List of all [days] LocalDate entries ending on [today], oldest first. */
    fun recentDates(days: Int, today: LocalDate = LocalDate.now()): List<LocalDate> {
        val safeDays = days.coerceAtLeast(1)
        val start = today.minusDays((safeDays - 1).toLong())
        return (0 until safeDays).map { start.plusDays(it.toLong()) }
    }
}

/**
 * Top-level helper matching the spec signature.
 */
fun bodyXpFor(sleepHrs: Float, waterGlasses: Int, exerciseMin: Int): Int =
    BodyLogic.bodyXpFor(sleepHrs, waterGlasses, exerciseMin)

/**
 * v3.3.0.4 Group 1: Offline-first Body stats repository.
 * Wellness streak is recomputed on read from Room `body_checkins` (no duplicate cache).
 * Writes route through [FirestoreSyncManager.notifyLocalWrite] + SyncRoomBridge (`body_checkins`).
 */
object BodyRepository {
    const val SYNC_TAG = "body_checkin"

    @Volatile
    var dbProviderOverride: ((Context) -> AppDatabase?)? = null

    @Volatile
    var xpDeltaSinkOverride: ((Int) -> Unit)? = null

    @Volatile
    var notifyLocalWriteOverride: ((Context, String) -> Unit)? = null

    private fun db(context: Context): AppDatabase? =
        dbProviderOverride?.invoke(context) ?: runCatching { AppDatabase.build(context) }.getOrNull()

    private fun applyXpDelta(context: Context, delta: Int) {
        val override = xpDeltaSinkOverride
        if (override != null) {
            override(delta)
        } else {
            EconomyAndPetStore.addXp(delta, context)
        }
    }

    private fun notifySync(context: Context) {
        val override = notifyLocalWriteOverride
        if (override != null) {
            override(context, SYNC_TAG)
        } else {
            runCatching { FirestoreSyncManager.notifyLocalWrite(context, SYNC_TAG) }
        }
    }

    /**
     * Inserts or updates a check-in for [date] ("YYYY-MM-DD").
     * Computes `xpAwarded = bodyXpFor(...)`, applies `delta = newXp - oldXp` to EconomyAndPetStore
     * (may be negative to prevent farming), writes Room, and notifies FirestoreSyncManager.
     *
     * @return Pair of saved entity and XP delta applied.
     */
    suspend fun upsertCheckIn(
        context: Context,
        date: String,
        sleepHrs: Float,
        waterGlasses: Int,
        exerciseMin: Int,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<BodyCheckInEntity, Int> = withContext(Dispatchers.IO) {
        val safeSleep = sleepHrs.coerceIn(BodyLogic.MIN_SLEEP_HRS, BodyLogic.MAX_SLEEP_HRS)
        val safeWater = waterGlasses.coerceIn(BodyLogic.MIN_WATER_GLASSES, BodyLogic.MAX_WATER_GLASSES)
        val safeExercise = exerciseMin.coerceIn(BodyLogic.MIN_EXERCISE_MIN, BodyLogic.MAX_EXERCISE_MIN)

        val dao = db(context)?.bodyCheckInDao()
        val existing = dao?.getByDate(date)
        val oldXp = existing?.xpAwarded ?: 0
        val newXp = BodyLogic.bodyXpFor(safeSleep, safeWater, safeExercise)
        val delta = BodyLogic.computeXpDelta(oldXp, newXp)

        val entity = BodyCheckInEntity(
            date = date,
            sleepHrs = safeSleep,
            waterGlasses = safeWater,
            exerciseMin = safeExercise,
            xpAwarded = newXp,
            checkedInAt = nowMs
        )
        dao?.upsert(entity)
        if (delta != 0) {
            applyXpDelta(context, delta)
        }
        notifySync(context)
        entity to delta
    }

    suspend fun getByDate(context: Context, date: String): BodyCheckInEntity? =
        withContext(Dispatchers.IO) { db(context)?.bodyCheckInDao()?.getByDate(date) }

    suspend fun hasCheckInForDate(context: Context, date: String): Boolean =
        getByDate(context, date) != null

    /** Returns entries within `[today - (days - 1), today]` inclusive, ordered ascending by date. */
    suspend fun getRecent(
        context: Context,
        days: Int,
        today: LocalDate = LocalDate.now()
    ): List<BodyCheckInEntity> = withContext(Dispatchers.IO) {
        val (start, end) = BodyLogic.recentDateWindow(days, today)
        db(context)?.bodyCheckInDao()?.getRange(start, end).orEmpty()
    }

    suspend fun getRange(
        context: Context,
        startDate: String,
        endDate: String
    ): List<BodyCheckInEntity> = withContext(Dispatchers.IO) {
        db(context)?.bodyCheckInDao()?.getRange(startDate, endDate).orEmpty()
    }

    fun observeRecent(context: Context, limit: Int): Flow<List<BodyCheckInEntity>> =
        db(context)?.bodyCheckInDao()?.observeRecent(limit) ?: emptyFlow()

    /** Recomputes consecutive-day wellness streak from Room rows ending at [today]. */
    suspend fun computeWellnessStreak(
        context: Context,
        today: LocalDate = LocalDate.now()
    ): Int = withContext(Dispatchers.IO) {
        val dates = db(context)?.bodyCheckInDao()?.listAll()
            ?.map { it.date }
            ?.toSet()
            .orEmpty()
        BodyLogic.computeWellnessStreakFromDates(dates, today)
    }
}
