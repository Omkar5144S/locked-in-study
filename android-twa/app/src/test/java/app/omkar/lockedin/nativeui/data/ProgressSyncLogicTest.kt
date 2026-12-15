package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.0.8 pure-logic tests: admin unlimited coins, unlock/reset helpers, and the
 * progress payload mapping + last-write-wins rule. org.json field building/parsing
 * is exercised on-device only (the android stub throws in local unit tests), so
 * this file tests the pure model functions only.
 */
class ProgressSyncLogicTest {

    @Test
    fun spendCoinsUnlimitedReturnsStateUnchanged() {
        val state = EconomyState(coins = 10, isAdminUnlimited = true)
        val result = EconomyLogic.spendCoins(state, priceCoins = 500)
        assertNotNull(result)
        assertEquals(state, result)
        assertEquals(10, result!!.coins)
    }

    @Test
    fun spendCoinsNegativePriceStillNullWhenUnlimited() {
        val state = EconomyState(coins = 10, isAdminUnlimited = true)
        assertNull(EconomyLogic.spendCoins(state, priceCoins = -1))
    }

    @Test
    fun spendCoinsNonAdminInsufficientStillNull() {
        val state = EconomyState(coins = 10, isAdminUnlimited = false)
        assertNull(EconomyLogic.spendCoins(state, priceCoins = 500))
        // Affordable spends still deduct for non-admins.
        assertEquals(4, EconomyLogic.spendCoins(state, priceCoins = 6)!!.coins)
    }

    @Test
    fun purchaseAccessoryUnlimitedSkipsLevelAndPrice() {
        // CROWN costs 120 coins and needs pet level 15; a level-1 broke admin still gets it.
        val state = EconomyState(coins = 0, petXp = 0, isAdminUnlimited = true)
        val result = EconomyLogic.purchaseAccessory(state, PetAccessory.CROWN)
        assertNotNull(result)
        assertTrue(PetAccessory.CROWN in result!!.unlockedAccessories)
        assertTrue(PetAccessory.CROWN in result.equippedAccessories)
        assertEquals(0, result.coins)
    }

    @Test
    fun purchaseAccessoryNonAdminLevelAndPriceGatesIntact() {
        val broke = EconomyState(coins = 0, petXp = 0, isAdminUnlimited = false)
        // Level gate: level 1 < 15.
        assertNull(EconomyLogic.purchaseAccessory(broke, PetAccessory.CROWN))
        // Price gate: CAT_EYES is level 1 but costs 40.
        assertNull(EconomyLogic.purchaseAccessory(broke, PetAccessory.CAT_EYES))
    }

    @Test
    fun unlockEverythingSetsAllSetsAndKeepsActiveSelection() {
        val state = EconomyState(
            coins = 77,
            activeTheme = AppThemeId.NORDIC_SLATE,
            activePet = StudyPetId.EMBER_FOX,
            equippedAccessories = setOf(PetAccessory.BOWTIE),
            unlockedAccessories = setOf(PetAccessory.BOWTIE)
        )
        val result = EconomyLogic.withEverythingUnlocked(state)
        assertEquals(AppThemeId.entries.toSet(), result.unlockedThemes)
        assertEquals(StudyPetId.entries.toSet(), result.unlockedPets)
        assertEquals(PetAccessory.entries.toSet(), result.unlockedAccessories)
        assertEquals(AppThemeId.NORDIC_SLATE, result.activeTheme)
        assertEquals(StudyPetId.EMBER_FOX, result.activePet)
        assertEquals(setOf(PetAccessory.BOWTIE), result.equippedAccessories)
        assertEquals(77, result.coins)
    }

    @Test
    fun resetToDefaultsRestoresStartingSetButPreservesAdminFlag() {
        val admin = EconomyState(
            coins = 999,
            petXp = 500,
            isAdminUnlimited = true,
            unlockedThemes = AppThemeId.entries.toSet()
        )
        val resetAdmin = EconomyLogic.resetToDefaults(admin)
        assertEquals(EconomyState(isAdminUnlimited = true), resetAdmin)

        val resetPlain = EconomyLogic.resetToDefaults(admin.copy(isAdminUnlimited = false))
        assertFalse(resetPlain.isAdminUnlimited)
        assertEquals(50, resetPlain.coins)
        assertEquals(EconomyState().unlockedThemes, resetPlain.unlockedThemes)
        assertEquals(EconomyState().unlockedPets, resetPlain.unlockedPets)
    }

    @Test
    fun progressRoundtripPreservesPayloadAndCurrentAdminFlag() {
        val original = EconomyState(
            coins = 321,
            petXp = 250,
            activeTheme = AppThemeId.SAKURA_DUSK,
            unlockedThemes = setOf(AppThemeId.MIDNIGHT_OBSIDIAN, AppThemeId.SAKURA_DUSK),
            activePet = StudyPetId.CYBER_CAT,
            unlockedPets = setOf(StudyPetId.EMBER_FOX, StudyPetId.CYBER_CAT),
            unlockedAccessories = setOf(PetAccessory.BERET, PetAccessory.BOWTIE),
            equippedAccessories = setOf(PetAccessory.BOWTIE),
            isAdminUnlimited = true
        )
        val payload = original.toProgressData(
            streakDays = 12,
            totalFocusMinutes = 1840,
            lastStudyDate = "2026-12-14",
            updatedAtMs = 1_700_000_000_000L
        )
        assertEquals(321, payload.coins)
        assertEquals(250, payload.petXp)
        assertEquals("sakura_dusk", payload.activeTheme)
        assertEquals("cyber_cat", payload.activePet)
        assertEquals(setOf("beret", "bowtie"), payload.unlockedAccessories)
        assertEquals(setOf("bowtie"), payload.equippedAccessories)
        assertEquals(12, payload.streakDays)
        assertEquals(1840, payload.totalFocusMinutes)
        assertEquals("2026-12-14", payload.lastStudyDate)

        // Restore onto a non-admin local state: the payload carries no admin flag.
        val restored = payload.toEconomyState(EconomyState(isAdminUnlimited = false))
        assertNotNull(restored)
        assertEquals(321, restored!!.coins)
        assertEquals(250, restored.petXp)
        assertEquals(3, restored.petLevel) // derived from petXp: 1 + 250/100
        assertEquals(AppThemeId.SAKURA_DUSK, restored.activeTheme)
        assertEquals(StudyPetId.CYBER_CAT, restored.activePet)
        assertEquals(original.unlockedThemes, restored.unlockedThemes)
        assertEquals(original.unlockedPets, restored.unlockedPets)
        assertEquals(original.unlockedAccessories, restored.unlockedAccessories)
        assertEquals(original.equippedAccessories, restored.equippedAccessories)
        assertEquals(1_700_000_000_000L, restored.updatedAtMs)
        assertFalse(restored.isAdminUnlimited)

        // Restore onto an admin local state keeps the local flag.
        val restoredAdmin = payload.toEconomyState(EconomyState(isAdminUnlimited = true))
        assertTrue(restoredAdmin!!.isAdminUnlimited)
    }

    @Test
    fun toEconomyStateUnknownIdsFallBackSafely() {
        val payload = ProgressData(
            coins = 5,
            petXp = 0,
            activeTheme = "no_such_theme",
            activePet = "no_such_pet",
            unlockedThemes = setOf("no_such_theme", "nordic_slate"),
            unlockedPets = setOf("no_such_pet"),
            unlockedAccessories = setOf("no_such_hat", "beret"),
            equippedAccessories = setOf("no_such_hat", "beret", "crown"),
            streakDays = 0,
            totalFocusMinutes = 0,
            lastStudyDate = "",
            updatedAtMs = 42L
        )
        val restored = payload.toEconomyState(EconomyState())
        assertNotNull(restored)
        assertEquals(AppThemeId.MIDNIGHT_OBSIDIAN, restored!!.activeTheme)
        assertEquals(StudyPetId.EMBER_FOX, restored.activePet)
        assertEquals(setOf(AppThemeId.MIDNIGHT_OBSIDIAN, AppThemeId.NORDIC_SLATE), restored.unlockedThemes)
        assertEquals(setOf(StudyPetId.EMBER_FOX), restored.unlockedPets)
        assertEquals(setOf(PetAccessory.BERET), restored.unlockedAccessories)
        // Crown is known but not unlocked, so it cannot stay equipped.
        assertEquals(setOf(PetAccessory.BERET), restored.equippedAccessories)
        assertEquals(42L, restored.updatedAtMs)
    }

    @Test
    fun shouldRestoreCloudRequiresStrictlyNewerCloud() {
        assertTrue(shouldRestoreCloud(localUpdatedAtMs = 100L, cloudUpdatedAtMs = 101L))
        assertFalse(shouldRestoreCloud(localUpdatedAtMs = 100L, cloudUpdatedAtMs = 99L))
        assertFalse(shouldRestoreCloud(localUpdatedAtMs = 100L, cloudUpdatedAtMs = 100L))
        assertTrue(shouldRestoreCloud(localUpdatedAtMs = 0L, cloudUpdatedAtMs = 1L))
    }

    @Test
    fun sameProgressPayloadIgnoresOnlyTheStamp() {
        val a = ProgressData(1, 2, "midnight_obsidian", "ember_fox", emptySet(), emptySet(), emptySet(), emptySet(), 0, 0, "", 100L)
        assertTrue(sameProgressPayload(a, a.copy(updatedAtMs = 999L)))
        assertFalse(sameProgressPayload(a, a.copy(coins = 2, updatedAtMs = 999L)))
    }

    @Test
    fun ledgerMoodOnlyChangesDoNotStampButProgressChangesDo() {
        val ledger = EconomyLedger(EconomyState(coins = 50))
        assertEquals(0L, ledger.value.updatedAtMs)

        // Mood-only flip (both ledger paths): emits/persists, stamp stays 0.
        ledger.update { it.copy(petMoodRaw = PetMood.STUDYING) }
        assertEquals(PetMood.STUDYING, ledger.value.petMoodRaw)
        assertEquals(0L, ledger.value.updatedAtMs)

        ledger.updateWithResult { cur ->
            cur.copy(petMoodRaw = PetMood.CELEBRATING, petCelebratingSinceMs = 999L) to Unit
        }
        assertEquals(PetMood.CELEBRATING, ledger.value.petMoodRaw)
        assertEquals(0L, ledger.value.updatedAtMs)

        // Progress-relevant change stamps.
        ledger.update { it.copy(coins = 60) }
        assertTrue(ledger.value.updatedAtMs > 0L)
    }

    @Test
    fun adjustedDailyMinutesAddsDiffToLastStudyDateBucket() {
        // Existing bucket preserved + diff.
        assertEquals(
            mapOf("2026-12-10" to 100),
            StudyHistoryStore.adjustedDailyMinutes(mapOf("2026-12-10" to 60), cloudTotal = 100, lastStudyDate = "2026-12-10")
        )
        // New bucket for the cloud's last study date.
        assertEquals(
            mapOf("2026-12-01" to 30, "2026-12-14" to 70),
            StudyHistoryStore.adjustedDailyMinutes(mapOf("2026-12-01" to 30), cloudTotal = 100, lastStudyDate = "2026-12-14")
        )
        // Empty local history: whole cloud total lands on lastStudyDate.
        assertEquals(
            mapOf("2026-12-14" to 100),
            StudyHistoryStore.adjustedDailyMinutes(emptyMap(), cloudTotal = 100, lastStudyDate = "2026-12-14")
        )
    }

    @Test
    fun adjustedDailyMinutesNeverDecreasesAndSkipsBlankDate() {
        val current = mapOf("2026-12-10" to 60, "2026-12-11" to 40)
        // Cloud total below/equal to local sum: unchanged.
        assertEquals(current, StudyHistoryStore.adjustedDailyMinutes(current, cloudTotal = 80, lastStudyDate = "2026-12-14"))
        assertEquals(current, StudyHistoryStore.adjustedDailyMinutes(current, cloudTotal = 100, lastStudyDate = "2026-12-14"))
        // Blank date: unchanged even when cloud total is larger (documented rule).
        assertEquals(current, StudyHistoryStore.adjustedDailyMinutes(current, cloudTotal = 500, lastStudyDate = ""))
        assertEquals(current, StudyHistoryStore.adjustedDailyMinutes(current, cloudTotal = 500, lastStudyDate = "  "))
    }

    @Test
    fun snapshotMergeHelpersUseMaxAndLaterDateSemantics() {
        assertEquals(12, StudyHistoryStore.mergedStreakDays(existing = 3, cloud = 12))
        assertEquals(12, StudyHistoryStore.mergedStreakDays(existing = 12, cloud = 3))
        assertEquals("2026-12-14", StudyHistoryStore.mergedLastStudyDate(existing = "2026-12-01", cloud = "2026-12-14"))
        assertEquals("2026-12-14", StudyHistoryStore.mergedLastStudyDate(existing = "2026-12-14", cloud = "2026-12-01"))
        assertEquals("2026-12-01", StudyHistoryStore.mergedLastStudyDate(existing = "2026-12-01", cloud = ""))
        assertEquals("2026-12-14", StudyHistoryStore.mergedLastStudyDate(existing = "", cloud = "2026-12-14"))
    }

    @Test
    fun ledgerStampsLocalMutationsButSyncReplaceKeepsCloudStamp() {
        val ledger = EconomyLedger(EconomyState(coins = 50))
        ledger.update { it.copy(coins = 60) }
        assertTrue(ledger.value.updatedAtMs > 0L)

        val cloud = EconomyState(coins = 70, updatedAtMs = 123_456L)
        ledger.replaceFromSync(cloud)
        assertEquals(123_456L, ledger.value.updatedAtMs)
        assertEquals(70, ledger.value.coins)
    }
}
