package app.omkar.lockedin.nativeui.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ui.notebook.ConfidenceMeter
import app.omkar.lockedin.nativeui.ui.notebook.XRayController
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.UUID

/**
 * Patch 5h (v3.5.32) unit tests:
 * - G1: H-05 Step 3 economy dual-write round-trip, read preference (`economy > progress > sync`),
 *       and stale `/sync/state` fallback ignored.
 * - G3: Rec #2 H-02 deletion list includes `"economy"` without duplicates.
 * - G4: Pure X-Ray logic (`XRayController`) and `ConfidenceMeter` persistence/scoring.
 */
@RunWith(RobolectricTestRunner::class)
class Patch5hTest {

    @Test
    fun economyRoundTripExcludesAdminUnlimitedAndMatchesPayload() {
        val state = EconomyState(
            coins = 420,
            petXp = 250,
            activeTheme = AppThemeId.CYBER_EMERALD,
            activePet = StudyPetId.ZEN_OWL,
            unlockedThemes = setOf(AppThemeId.MIDNIGHT_OBSIDIAN, AppThemeId.CYBER_EMERALD),
            unlockedPets = setOf(StudyPetId.EMBER_FOX, StudyPetId.ZEN_OWL),
            isAdminUnlimited = true,
            updatedAtMs = 12_345L
        )
        val record = EconomySyncLogic.buildEconomyRecord(
            state = state,
            streakDays = 14,
            totalFocusMinutes = 600,
            lastStudyDate = "2026-12-30",
            updatedAtMs = 12_345L
        )
        assertEquals(FirestoreDocCodec.DOC_ECONOMY_SINGLETON, record.id)
        assertFalse("isAdminUnlimited must never serialize to cloud", record.payloadJson.contains("isAdminUnlimited"))

        val parsed = EconomySyncLogic.parseEconomyRecord(record)
        assertNotNull(parsed)
        assertEquals(420, parsed!!.coins)
        assertEquals(250, parsed.petXp)
        assertEquals(14, parsed.streakDays)
        assertEquals(600, parsed.totalFocusMinutes)
        assertEquals(12_345L, parsed.updatedAtMs)
    }

    @Test
    fun economyReadPreferenceAndStaleSyncFallback() {
        assertEquals(
            EconomySyncLogic.EconomySource.ECONOMY_STATE,
            EconomySyncLogic.resolveEconomyReadSource(
                hasEconomyState = true, hasProgressState = true, hasSyncState = true,
                syncStateUpdatedAtMs = 999L, localUpdatedAtMs = 100L
            )
        )
        assertEquals(
            EconomySyncLogic.EconomySource.PROGRESS_STATE,
            EconomySyncLogic.resolveEconomyReadSource(
                hasEconomyState = false, hasProgressState = true, hasSyncState = true,
                syncStateUpdatedAtMs = 999L, localUpdatedAtMs = 100L
            )
        )
        assertEquals(
            EconomySyncLogic.EconomySource.SYNC_STATE,
            EconomySyncLogic.resolveEconomyReadSource(
                hasEconomyState = false, hasProgressState = false, hasSyncState = true,
                syncStateUpdatedAtMs = 500L, localUpdatedAtMs = 100L
            )
        )
        assertEquals(
            EconomySyncLogic.EconomySource.NONE,
            EconomySyncLogic.resolveEconomyReadSource(
                hasEconomyState = false, hasProgressState = false, hasSyncState = true,
                syncStateUpdatedAtMs = 50L, localUpdatedAtMs = 100L
            )
        )
    }

    @Test
    fun userSubcollectionsForDeletionIncludesEconomyWithoutDuplicates() {
        val subs = ProgressSyncRepository.userSubcollectionsForDeletion()
        assertTrue("economy must be in FirestoreDocCodec.COLLECTIONS", "economy" in FirestoreDocCodec.COLLECTIONS)
        assertEquals("economy must appear exactly once", 1, subs.count { it == "economy" })
        assertEquals(30, FirestoreDocCodec.COLLECTIONS.size)
        assertEquals(34, subs.size)
    }

    @Test
    fun xRayControllerIdentifiesTargetsSkipsEmptyAndGuardsBlurRegions() {
        val strokeId = UUID.randomUUID()
        val stroke = SharedStroke(
            id = strokeId.toString(),
            colorArgb = 0xFFFFFFFFL,
            thickness = 2f,
            points = listOf(NormalizedPoint(0.1f, 0.2f), NormalizedPoint(0.5f, 0.6f))
        )
        val linkedBlock = ExtraBlock.ErrorTagBlock(
            id = "b_linked", x = 0.1f, y = 0.2f, width = 0.4f, height = 0.4f,
            label = "Linked", errorTagId = "e1", strokeIds = listOf(strokeId)
        )
        val emptyBlock = ExtraBlock.ErrorTagBlock(
            id = "b_empty", x = 0.0f, y = 0.0f, width = 0.2f, height = 0.2f,
            label = "Empty", errorTagId = "e2", strokeIds = emptyList()
        )
        val controller = XRayController()
        val targets = controller.identifyTargets(listOf(linkedBlock, emptyBlock), listOf(stroke))
        assertEquals(1, targets.size)
        assertEquals(listOf(strokeId.toString()), targets[0].strokeIds)
        assertEquals(0.1f, targets[0].boundingBox.left, 0.001f)
        assertEquals(0.2f, targets[0].boundingBox.top, 0.001f)
        assertEquals(0.5f, targets[0].boundingBox.right, 0.001f)
        assertEquals(0.6f, targets[0].boundingBox.bottom, 0.001f)

        assertFalse(controller.isActive())
        assertTrue(controller.getBlurRegions().isEmpty())

        controller.toggleXRay(true)
        assertTrue(controller.isActive())
        assertEquals(1, controller.getBlurRegions().size)

        controller.toggleXRay(false)
        assertTrue(controller.getBlurRegions().isEmpty())
    }

    @Test
    fun confidenceMeterScoringPenaltyPersistenceAndClear() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val meter = ConfidenceMeter(ctx)
        meter.clearAll()

        // Fast peek (<2s) -> low score
        meter.onXRayToggled(true, nowMs = 1_000L)
        meter.onXRayToggled(false, nowMs = 2_000L)
        val fastScore = meter.computeConfidenceScore("b_fast")
        assertTrue("fast peek should be low, got $fastScore", fastScore <= 0.30)

        // Slow peek (>10s) -> high score
        meter.onXRayToggled(true, nowMs = 10_000L)
        meter.onXRayToggled(false, nowMs = 25_000L)
        val slowScore = meter.computeConfidenceScore("b_slow")
        assertTrue("slow peek should be high, got $slowScore", slowScore >= 0.85)

        // AGAIN after high peek -> mismatch penalty
        meter.onAnswerGraded(ReviewGrade.AGAIN, blockId = "b_penalty", peekDurationMs = 15_000L)
        val penalized = meter.computeConfidenceScore("b_penalty")
        assertTrue("AGAIN after slow peek must penalize score, got $penalized", penalized < slowScore && penalized in 0.0..1.0)

        // Persistence round-trip via fresh instance
        val reloaded = ConfidenceMeter(ctx)
        assertEquals(penalized, reloaded.computeConfidenceScore("b_penalty"), 0.01)

        // Clear all resets stored values
        reloaded.clearAll()
        assertEquals(0.5, reloaded.computeConfidenceScore("b_penalty"), 0.001)
    }
}
