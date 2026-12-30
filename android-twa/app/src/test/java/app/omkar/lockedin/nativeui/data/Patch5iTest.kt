package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Patch 5i (v3.5.33) — H-05 Step 4 unit tests:
 * (a) Lazy importer triggers exactly once when `economy/state` is missing.
 * (b) `ProgressSyncCoordinator` skips economy sync when `FirestoreSyncManager` is active.
 * (c) Lazy importer never overwrites existing or newer `economy/state` with stale `progress/state`.
 */
@RunWith(RobolectricTestRunner::class)
class Patch5iTest {

    private fun sampleProgressDoc(
        coins: Int = 350,
        petXp: Int = 180,
        streakDays: Int = 9,
        totalFocusMinutes: Int = 420,
        updatedAt: Long = 1_000L
    ): Map<String, Any?> = mapOf(
        "coins" to coins,
        "petXp" to petXp,
        "activeTheme" to AppThemeId.CYBER_EMERALD.id,
        "activePet" to StudyPetId.ZEN_OWL.id,
        "unlockedThemes" to listOf(AppThemeId.MIDNIGHT_OBSIDIAN.id, AppThemeId.CYBER_EMERALD.id),
        "unlockedPets" to listOf(StudyPetId.EMBER_FOX.id, StudyPetId.ZEN_OWL.id),
        "unlockedAccessories" to emptyList<String>(),
        "equippedAccessories" to emptyList<String>(),
        "streakDays" to streakDays,
        "totalFocusMinutes" to totalFocusMinutes,
        "lastStudyDate" to "2026-12-29",
        "updatedAt" to updatedAt
    )

    @Test
    fun lazyImporterTriggersExactlyOnceWhenEconomyStateMissing() {
        assertTrue(EconomySyncLogic.shouldRunLazyEconomyImport(cloudEconomyRecord = null, migrationAlreadyDone = false))
        assertFalse(EconomySyncLogic.shouldRunLazyEconomyImport(cloudEconomyRecord = null, migrationAlreadyDone = true))

        val progressRec = EconomySyncLogic.mapProgressDocToRecord(
            docId = EconomySyncLogic.DOC_PROGRESS_SINGLETON,
            docData = sampleProgressDoc(coins = 350, petXp = 180, streakDays = 9, updatedAt = 1_000L)
        )
        assertNotNull(progressRec)

        // First run: cloud economy missing, local empty -> import & mark done
        val first = EconomySyncLogic.resolveLazyEconomyImport(
            localEconomy = null,
            cloudEconomy = null,
            cloudProgress = progressRec,
            migrationAlreadyDone = false
        )
        assertTrue(first.shouldImport)
        assertTrue(first.markMigrationDone)
        assertNotNull(first.recordToWrite)
        assertEquals(FirestoreDocCodec.DOC_ECONOMY_SINGLETON, first.recordToWrite!!.id)
        assertFalse(first.recordToWrite!!.payloadJson.contains("isAdminUnlimited"))

        val parsed = EconomySyncLogic.parseEconomyRecord(first.recordToWrite!!)
        assertNotNull(parsed)
        assertEquals(350, parsed!!.coins)
        assertEquals(180, parsed.petXp)
        assertEquals(9, parsed.streakDays)
        assertEquals(1_000L, parsed.updatedAtMs)

        // Second run after migration flag set -> no-op
        val second = EconomySyncLogic.resolveLazyEconomyImport(
            localEconomy = null,
            cloudEconomy = null,
            cloudProgress = progressRec,
            migrationAlreadyDone = true
        )
        assertFalse(second.shouldImport)
        assertNull(second.recordToWrite)
        assertTrue(second.markMigrationDone)
    }

    @Test
    fun lazyImporterDoesNotOverwriteExistingOrNewerEconomyState() {
        val staleProgress = EconomySyncLogic.mapProgressDocToRecord(
            docId = EconomySyncLogic.DOC_PROGRESS_SINGLETON,
            docData = sampleProgressDoc(coins = 100, petXp = 20, streakDays = 2, updatedAt = 500L)
        )
        val newerEconomy = EconomySyncLogic.buildEconomyRecord(
            state = EconomyState(coins = 999, petXp = 500, updatedAtMs = 5_000L),
            streakDays = 20,
            totalFocusMinutes = 1_200,
            lastStudyDate = "2026-12-30",
            updatedAtMs = 5_000L
        )

        // Case 1: cloud economy/state already exists -> never import from progress/state
        assertFalse(
            EconomySyncLogic.shouldRunLazyEconomyImport(
                cloudEconomyRecord = newerEconomy,
                migrationAlreadyDone = false
            )
        )
        val cloudExistsDecision = EconomySyncLogic.resolveLazyEconomyImport(
            localEconomy = null,
            cloudEconomy = newerEconomy,
            cloudProgress = staleProgress,
            migrationAlreadyDone = false
        )
        assertFalse(cloudExistsDecision.shouldImport)
        assertNull(cloudExistsDecision.recordToWrite)
        assertTrue(cloudExistsDecision.markMigrationDone)

        // Case 2: cloud economy/state missing, local economy/state is newer/dirty -> keep local & promote it
        val localNewerDecision = EconomySyncLogic.resolveLazyEconomyImport(
            localEconomy = newerEconomy,
            cloudEconomy = null,
            cloudProgress = staleProgress,
            cloudEconomyServerMs = 0L,
            localLastSyncedServerMs = 1_000L,
            migrationAlreadyDone = false
        )
        assertFalse("must not import stale progress/state over newer local economy", localNewerDecision.shouldImport)
        assertTrue(localNewerDecision.markMigrationDone)
        assertNotNull(localNewerDecision.recordToWrite)
        val chosen = EconomySyncLogic.parseEconomyRecord(localNewerDecision.recordToWrite!!)
        assertNotNull(chosen)
        assertEquals(999, chosen!!.coins)
        assertEquals(500, chosen.petXp)
        assertEquals(20, chosen.streakDays)
        assertEquals(5_000L, chosen.updatedAtMs)
    }

    @Test
    fun progressSyncCoordinatorSkipsEconomySyncWhenFirestoreActive() {
        assertFalse(ProgressSyncCoordinator.shouldSyncEconomyViaProgress(firestoreActive = true))
        assertTrue(ProgressSyncCoordinator.shouldSyncEconomyViaProgress(firestoreActive = false))
    }
}
