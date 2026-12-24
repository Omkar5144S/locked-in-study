package app.omkar.lockedin.nativeui.focus

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings

/**
 * Pure monotonic clock state for lock-screen-safe focus timer persistence.
 * Uses [SystemClock.elapsedRealtime] so Doze/deep sleep and wall-clock changes
 * never introduce drift.
 */
interface TimerKeyValueStore {
    fun getLong(key: String, default: Long): Long
    fun getBoolean(key: String, default: Boolean): Boolean
    fun getString(key: String, default: String): String
    fun putState(
        active: Boolean,
        paused: Boolean,
        startRealtimeMs: Long,
        pausedAccumMs: Long,
        targetDurationMs: Long,
        sessionId: String,
        subjectTag: String
    )
    fun putBoolean(key: String, value: Boolean)
    fun clearSession()
}

class SharedPrefsTimerStore(private val prefs: SharedPreferences) : TimerKeyValueStore {
    override fun getLong(key: String, default: Long): Long = prefs.getLong(key, default)
    override fun getBoolean(key: String, default: Boolean): Boolean = prefs.getBoolean(key, default)
    override fun getString(key: String, default: String): String = prefs.getString(key, default).orEmpty()

    override fun putState(
        active: Boolean,
        paused: Boolean,
        startRealtimeMs: Long,
        pausedAccumMs: Long,
        targetDurationMs: Long,
        sessionId: String,
        subjectTag: String
    ) {
        prefs.edit()
            .putBoolean(FocusTimerPersistence.KEY_ACTIVE, active)
            .putBoolean(FocusTimerPersistence.KEY_PAUSED, paused)
            .putLong(FocusTimerPersistence.KEY_START_REALTIME_MS, startRealtimeMs)
            .putLong(FocusTimerPersistence.KEY_PAUSED_ACCUM_MS, pausedAccumMs)
            .putLong(FocusTimerPersistence.KEY_TARGET_DURATION_MS, targetDurationMs)
            .putString(FocusTimerPersistence.KEY_SESSION_ID, sessionId)
            .putString(FocusTimerPersistence.KEY_SUBJECT_TAG, subjectTag)
            .apply()
    }

    override fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    override fun clearSession() {
        prefs.edit()
            .remove(FocusTimerPersistence.KEY_ACTIVE)
            .remove(FocusTimerPersistence.KEY_PAUSED)
            .remove(FocusTimerPersistence.KEY_START_REALTIME_MS)
            .remove(FocusTimerPersistence.KEY_PAUSED_ACCUM_MS)
            .remove(FocusTimerPersistence.KEY_TARGET_DURATION_MS)
            .remove(FocusTimerPersistence.KEY_SESSION_ID)
            .remove(FocusTimerPersistence.KEY_SUBJECT_TAG)
            .apply()
    }
}

data class PersistedTimerState(
    val active: Boolean = false,
    val paused: Boolean = false,
    val sessionStartRealtimeMs: Long = 0L,
    val sessionPausedAccumMs: Long = 0L,
    val targetDurationMs: Long = 0L,
    val sessionId: String = "",
    val subjectTag: String = ""
) {
    fun elapsedMs(nowRealtimeMs: Long): Long {
        if (!active) return 0L
        return if (paused) {
            sessionPausedAccumMs.coerceAtLeast(0L)
        } else {
            val runningDelta = (nowRealtimeMs - sessionStartRealtimeMs).coerceAtLeast(0L)
            (sessionPausedAccumMs + runningDelta).coerceAtLeast(0L)
        }
    }

    fun elapsedSeconds(nowRealtimeMs: Long): Long = elapsedMs(nowRealtimeMs) / 1000L

    fun remainingMs(nowRealtimeMs: Long): Long {
        if (targetDurationMs <= 0L) return 0L
        return (targetDurationMs - elapsedMs(nowRealtimeMs)).coerceAtLeast(0L)
    }

    fun remainingSeconds(nowRealtimeMs: Long): Long = remainingMs(nowRealtimeMs) / 1000L

    fun isCompleted(nowRealtimeMs: Long): Boolean {
        return active && !paused && targetDurationMs > 0L && elapsedMs(nowRealtimeMs) >= targetDurationMs
    }
}

class FocusTimerPersistence(
    private val store: TimerKeyValueStore,
    private val clock: () -> Long = { SystemClock.elapsedRealtime() }
) {
    companion object {
        const val PREFS_NAME = "focus_timer_state"
        const val KEY_ACTIVE = "timer_active"
        const val KEY_PAUSED = "timer_paused"
        const val KEY_START_REALTIME_MS = "sessionStartRealtimeMs"
        const val KEY_PAUSED_ACCUM_MS = "sessionPausedAccumMs"
        const val KEY_TARGET_DURATION_MS = "sessionTargetDurationMs"
        const val KEY_SESSION_ID = "sessionId"
        const val KEY_SUBJECT_TAG = "subjectTag"
        const val KEY_BATTERY_OPT_PROMPTED = "battery_opt_in_prompted"

        fun fromContext(context: Context): FocusTimerPersistence {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return FocusTimerPersistence(SharedPrefsTimerStore(prefs))
        }

        fun shouldPromptBatteryOptIn(
            isIgnoringBatteryOptimizations: Boolean,
            alreadyPrompted: Boolean
        ): Boolean = !isIgnoringBatteryOptimizations && !alreadyPrompted

        fun isIgnoringBatteryOptimizations(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
            return pm.isIgnoringBatteryOptimizations(context.packageName)
        }

        fun batteryOptimizationSettingsIntent(): Intent {
            return Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun start(
        sessionId: String,
        targetDurationMs: Long,
        subjectTag: String = "Focus",
        nowRealtimeMs: Long = clock()
    ): PersistedTimerState {
        val state = PersistedTimerState(
            active = true,
            paused = false,
            sessionStartRealtimeMs = nowRealtimeMs,
            sessionPausedAccumMs = 0L,
            targetDurationMs = targetDurationMs,
            sessionId = sessionId,
            subjectTag = subjectTag
        )
        persist(state)
        return state
    }

    fun pause(nowRealtimeMs: Long = clock()): PersistedTimerState {
        val current = restore()
        if (!current.active || current.paused) return current
        val accum = current.elapsedMs(nowRealtimeMs)
        val next = current.copy(
            paused = true,
            sessionPausedAccumMs = accum
        )
        persist(next)
        return next
    }

    fun resume(nowRealtimeMs: Long = clock()): PersistedTimerState {
        val current = restore()
        if (!current.active || !current.paused) return current
        val next = current.copy(
            paused = false,
            sessionStartRealtimeMs = nowRealtimeMs
        )
        persist(next)
        return next
    }

    fun restore(): PersistedTimerState {
        val active = store.getBoolean(KEY_ACTIVE, false)
        if (!active) return PersistedTimerState()
        return PersistedTimerState(
            active = true,
            paused = store.getBoolean(KEY_PAUSED, false),
            sessionStartRealtimeMs = store.getLong(KEY_START_REALTIME_MS, 0L),
            sessionPausedAccumMs = store.getLong(KEY_PAUSED_ACCUM_MS, 0L),
            targetDurationMs = store.getLong(KEY_TARGET_DURATION_MS, 0L),
            sessionId = store.getString(KEY_SESSION_ID, ""),
            subjectTag = store.getString(KEY_SUBJECT_TAG, "Focus")
        )
    }

    fun checkAndCompleteIfElapsed(
        onCompleted: (PersistedTimerState) -> Unit,
        nowRealtimeMs: Long = clock()
    ): Boolean {
        val current = restore()
        if (!current.isCompleted(nowRealtimeMs)) return false
        clear()
        onCompleted(current)
        return true
    }

    fun clear() {
        store.clearSession()
    }

    fun markBatteryOptInPrompted() {
        store.putBoolean(KEY_BATTERY_OPT_PROMPTED, true)
    }

    fun hasPromptedBatteryOptIn(): Boolean = store.getBoolean(KEY_BATTERY_OPT_PROMPTED, false)

    private fun persist(state: PersistedTimerState) {
        store.putState(
            active = state.active,
            paused = state.paused,
            startRealtimeMs = state.sessionStartRealtimeMs,
            pausedAccumMs = state.sessionPausedAccumMs,
            targetDurationMs = state.targetDurationMs,
            sessionId = state.sessionId,
            subjectTag = state.subjectTag
        )
    }
}
