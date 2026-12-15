package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure JVM tests for the account-sync merge rules. No Android or network code is touched. */
class AccountSyncMergeTest {

    private fun entry(id: String, ts: Long, payload: String = "{\"id\":\"$id\"}"): SyncEntry =
        SyncEntry(id = id, timestampMs = ts, payload = payload)

    private fun snapshot(
        sessions: Map<String, List<SyncEntry>> = emptyMap(),
        daily: Map<String, Int> = emptyMap(),
        settings: Map<String, StampedValue> = emptyMap(),
        economy: EconomySyncData = EconomySyncData(),
        checkpoints: Map<String, List<SyncEntry>> = emptyMap()
    ) = AccountSyncSnapshot(
        study = StudySyncData(
            dailyMinutes = daily,
            sessions = sessions,
            checkpoints = checkpoints
        ),
        settings = settings,
        economy = economy
    )

    @Test
    fun mergeKeepsBothDevicesSessions() {
        val local = snapshot(sessions = mapOf("2026-12-14" to listOf(entry("a", 100L))))
        val remote = snapshot(sessions = mapOf("2026-12-14" to listOf(entry("b", 200L))))
        val outcome = AccountSyncMerge.merge(local, remote, nowMs = 5L, localPristine = false)
        val ids = outcome.snapshot.study.sessions["2026-12-14"]?.map { it.id }
        assertEquals(listOf("a", "b"), ids)
        assertEquals(1, outcome.studyEntriesAdded)
    }

    @Test
    fun duplicateIdKeepsNewerRecord() {
        val local = snapshot(sessions = mapOf("d" to listOf(entry("x", 100L, "old"))))
        val remote = snapshot(sessions = mapOf("d" to listOf(entry("x", 300L, "new"))))
        val outcome = AccountSyncMerge.merge(local, remote, nowMs = 1L, localPristine = false)
        assertEquals("new", outcome.snapshot.study.sessions["d"]?.single()?.payload)
        assertEquals(0, outcome.studyEntriesAdded)
    }

    @Test
    fun dailyMinutesNeverGoDown() {
        val local = snapshot(daily = mapOf("2026-12-14" to 90, "2026-12-15" to 0))
        val remote = snapshot(daily = mapOf("2026-12-14" to 40, "2026-12-15" to 25))
        val merged = AccountSyncMerge.merge(local, remote, nowMs = 1L, localPristine = false)
        assertEquals(90, merged.snapshot.study.dailyMinutes["2026-12-14"])
        assertEquals(25, merged.snapshot.study.dailyMinutes["2026-12-15"])
    }

    @Test
    fun pristineDeviceAdoptsCloudSettingsAndEconomy() {
        val local = snapshot(settings = mapOf(
            "file|goal" to StampedValue(AccountSyncMerge.encodeInt(4), 9_000L)
        ))
        val remote = snapshot(
            settings = mapOf("file|goal" to StampedValue(AccountSyncMerge.encodeInt(6), 1_000L)),
            economy = EconomySyncData(updatedAtMs = 500L, backupJson = "{\"coins\":120}", progressPoints = 120)
        )
        val outcome = AccountSyncMerge.merge(local, remote, nowMs = 10_000L, localPristine = true)
        assertEquals(
            AccountSyncMerge.encodeInt(6),
            outcome.snapshot.settings["file|goal"]?.value
        )
        assertEquals(120, outcome.snapshot.economy.progressPoints)
    }

    @Test
    fun newerLocalSettingWinsOnNonPristineDevice() {
        val local = snapshot(settings = mapOf(
            "file|theme" to StampedValue(AccountSyncMerge.encodeString("cyber"), 5_000L)
        ))
        val remote = snapshot(settings = mapOf(
            "file|theme" to StampedValue(AccountSyncMerge.encodeString("sakura"), 1_000L)
        ))
        val outcome = AccountSyncMerge.merge(local, remote, nowMs = 6_000L, localPristine = false)
        assertEquals(
            AccountSyncMerge.encodeString("cyber"),
            outcome.snapshot.settings["file|theme"]?.value
        )
    }

    @Test
    fun newerRemoteSettingWinsOnNonPristineDevice() {
        val local = snapshot(settings = mapOf(
            "file|goal" to StampedValue(AccountSyncMerge.encodeInt(3), 1_000L)
        ))
        val remote = snapshot(settings = mapOf(
            "file|goal" to StampedValue(AccountSyncMerge.encodeInt(8), 4_000L)
        ))
        val outcome = AccountSyncMerge.merge(local, remote, nowMs = 6_000L, localPristine = false)
        assertEquals(AccountSyncMerge.encodeInt(8), outcome.snapshot.settings["file|goal"]?.value)
        assertEquals(1, outcome.settingsChanged)
    }

    @Test
    fun resolvedMistakesAreUnioned() {
        val local = snapshot().copy(
            study = StudySyncData(resolvedMistakes = setOf("a"))
        )
        val remote = snapshot().copy(
            study = StudySyncData(resolvedMistakes = setOf("b"))
        )
        val outcome = AccountSyncMerge.merge(local, remote, nowMs = 1L, localPristine = false)
        assertEquals(setOf("a", "b"), outcome.snapshot.study.resolvedMistakes)
    }

    @Test
    fun mergeWithoutRemoteReturnsLocal() {
        val local = snapshot(daily = mapOf("2026-12-14" to 30))
        val outcome = AccountSyncMerge.merge(local, null, nowMs = 42L)
        assertEquals(30, outcome.snapshot.study.dailyMinutes["2026-12-14"])
        assertEquals(42L, outcome.snapshot.updatedAtMs)
        assertFalse(outcome.remoteContributed)
    }

    @Test
    fun meaningfulDataDetectionCoversStudyAndEconomy() {
        assertFalse(AccountSyncMerge.hasMeaningfulLocalData(snapshot()))
        assertTrue(AccountSyncMerge.hasMeaningfulLocalData(snapshot(daily = mapOf("d" to 5))))
        assertTrue(
            AccountSyncMerge.hasMeaningfulLocalData(
                snapshot(economy = EconomySyncData(progressPoints = 10, backupJson = "{}"))
            )
        )
    }

    @Test
    fun settingsKeyRoundTrip() {
        val composite = AccountSyncMerge.settingKey("lockedin_native_focus", "daily_goal_hours")
        val (file, key) = AccountSyncMerge.splitSettingKey(composite)!!
        assertEquals("lockedin_native_focus", file)
        assertEquals("daily_goal_hours", key)
        assertNull(AccountSyncMerge.splitSettingKey("nonsense"))
    }

    @Test
    fun taggedValueHelpersRoundTrip() {
        assertEquals(7, AccountSyncMerge.decodeInt(AccountSyncMerge.encodeInt(7)))
        assertEquals(true, AccountSyncMerge.decodeBoolean(AccountSyncMerge.encodeBoolean(true)))
        assertEquals("hi", AccountSyncMerge.decodeString(AccountSyncMerge.encodeString("hi")))
        assertEquals(
            setOf("b", "a"),
            AccountSyncMerge.decodeStringSet(AccountSyncMerge.encodeStringSet(setOf("a", "b")))
        )
        assertTrue(AccountSyncMerge.isSupportedValue(AccountSyncMerge.encodeLong(9L)))
        assertFalse(AccountSyncMerge.isSupportedValue("garbage"))
    }

    @Test
    fun dropOldestStudyDayRemovesEarliestDate() {
        val snapshot = snapshot(
            sessions = mapOf(
                "2026-12-10" to listOf(entry("a", 100L)),
                "2026-12-14" to listOf(entry("b", 900L))
            ),
            daily = mapOf("2026-12-10" to 20, "2026-12-14" to 40)
        )
        val trimmed = AccountSyncMerge.dropOldestStudyDay(snapshot)!!
        assertNull(trimmed.study.sessions["2026-12-10"])
        assertNull(trimmed.study.dailyMinutes["2026-12-10"])
        assertEquals(40, trimmed.study.dailyMinutes["2026-12-14"])
    }

    @Test
    fun dropOldestStudyDayReturnsNullWhenEmpty() {
        assertNull(AccountSyncMerge.dropOldestStudyDay(snapshot()))
    }
}
