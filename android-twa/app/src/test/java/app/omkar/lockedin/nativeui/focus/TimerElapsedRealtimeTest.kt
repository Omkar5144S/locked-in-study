package app.omkar.lockedin.nativeui.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InMemoryTimerStore : TimerKeyValueStore {
    private val map = mutableMapOf<String, Any>()

    override fun getLong(key: String, default: Long): Long = map[key] as? Long ?: default
    override fun getBoolean(key: String, default: Boolean): Boolean = map[key] as? Boolean ?: default
    override fun getString(key: String, default: String): String = map[key] as? String ?: default

    override fun putState(
        active: Boolean,
        paused: Boolean,
        startRealtimeMs: Long,
        pausedAccumMs: Long,
        targetDurationMs: Long,
        sessionId: String,
        subjectTag: String
    ) {
        map[FocusTimerPersistence.KEY_ACTIVE] = active
        map[FocusTimerPersistence.KEY_PAUSED] = paused
        map[FocusTimerPersistence.KEY_START_REALTIME_MS] = startRealtimeMs
        map[FocusTimerPersistence.KEY_PAUSED_ACCUM_MS] = pausedAccumMs
        map[FocusTimerPersistence.KEY_TARGET_DURATION_MS] = targetDurationMs
        map[FocusTimerPersistence.KEY_SESSION_ID] = sessionId
        map[FocusTimerPersistence.KEY_SUBJECT_TAG] = subjectTag
    }

    override fun putBoolean(key: String, value: Boolean) {
        map[key] = value
    }

    override fun clearSession() {
        map.remove(FocusTimerPersistence.KEY_ACTIVE)
        map.remove(FocusTimerPersistence.KEY_PAUSED)
        map.remove(FocusTimerPersistence.KEY_START_REALTIME_MS)
        map.remove(FocusTimerPersistence.KEY_PAUSED_ACCUM_MS)
        map.remove(FocusTimerPersistence.KEY_TARGET_DURATION_MS)
        map.remove(FocusTimerPersistence.KEY_SESSION_ID)
        map.remove(FocusTimerPersistence.KEY_SUBJECT_TAG)
    }
}

class TimerElapsedRealtimeTest {

    @Test
    fun elapsedRealtime_hasZeroDriftAcrossLockAndPauseResume() {
        var nowMs = 1_000_000L
        val persistence = FocusTimerPersistence(InMemoryTimerStore()) { nowMs }

        val started = persistence.start("s1", targetDurationMs = 25 * 60_000L, subjectTag = "Physics")
        assertTrue(started.active)
        assertFalse(started.paused)

        // Simulate 5-minute lock screen with zero drift
        nowMs += 300_000L
        assertEquals(300L, persistence.restore().elapsedSeconds(nowMs))

        // Pause for 2 minutes
        persistence.pause(nowMs)
        nowMs += 120_000L
        assertEquals(300L, persistence.restore().elapsedSeconds(nowMs))

        // Resume and run another 1 minute
        persistence.resume(nowMs)
        nowMs += 60_000L
        assertEquals(360L, persistence.restore().elapsedSeconds(nowMs))
    }

    @Test
    fun batteryOptInPrompt_triggersOnceWhenNotIgnoring() {
        assertTrue(FocusTimerPersistence.shouldPromptBatteryOptIn(false, false))
        assertFalse(FocusTimerPersistence.shouldPromptBatteryOptIn(true, false))
        assertFalse(FocusTimerPersistence.shouldPromptBatteryOptIn(false, true))
    }
}
