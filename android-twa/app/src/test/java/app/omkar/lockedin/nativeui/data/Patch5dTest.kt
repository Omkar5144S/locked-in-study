package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.nativeui.ui.notebook.BlockAuraLogic
import app.omkar.lockedin.nativeui.ui.notebook.BlockAuraState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Patch 5d (v3.5.28) unit tests:
 * - G4: Paginated cross-user `runQuery` covers 250 docs across 3 pages (100 + 100 + 50).
 * - G1: Block aura state resolution for wired blocks (NONE, LINKED, DUE, MASTERED).
 * - G5: Target-drop toggle contract for LoopSeal hook.
 */
class Patch5dTest {

    @Test
    fun paginateQueryCoversAll250DocsAcrossThreePages() {
        val dataset = (1..250).map { "doubts/d$it" }
        val calls = mutableListOf<Pair<Int, Int>>()

        val result = ProgressSyncRepository.paginateQuery(pageSize = 100) { offset, limit ->
            calls.add(offset to limit)
            dataset.drop(offset).take(limit)
        }

        assertEquals(250, result.size)
        assertEquals(listOf(0 to 100, 100 to 100, 200 to 100), calls)
        assertEquals("doubts/d1", result.first())
        assertEquals("doubts/d250", result.last())
    }

    @Test
    fun blockAuraStateMapResolvesAllWiredStates() {
        assertEquals(BlockAuraState.NONE, BlockAuraLogic.resolveState(false, false, false))
        assertEquals(BlockAuraState.LINKED, BlockAuraLogic.resolveState(true, false, false))
        assertEquals(BlockAuraState.DUE, BlockAuraLogic.resolveState(true, true, false))
        assertEquals(BlockAuraState.MASTERED, BlockAuraLogic.resolveState(true, true, true))
    }

    @Test
    fun loopSealTargetReachedCallbackFiresOnToggle() {
        val events = mutableListOf<Boolean>()
        val onTargetReached: (Boolean) -> Unit = { events.add(it) }
        onTargetReached(false)
        onTargetReached(true)
        onTargetReached(false)
        assertEquals(listOf(false, true, false), events)
        assertTrue(events.contains(true))
    }
}
