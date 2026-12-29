package app.omkar.lockedin.nativeui.data

import android.app.Application
import android.content.Context
import app.omkar.lockedin.nativeui.ui.notebook.BlockAuraLogic
import app.omkar.lockedin.nativeui.ui.notebook.BlockAuraState
import app.omkar.lockedin.nativeui.ui.notebook.HighlighterBloomLogic
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Patch 5c (v3.5.27) unit tests:
 * - G1: H-02 completion (doubts, answers, guilds, guild_invites, rooms participants/members + quota guard).
 * - G3: Batch 5 aura state determination + presentation-only highlighter bloom curve.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class Patch5cTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        ProgressSyncRepository.resetDeleteHooksForTest()
    }

    @After
    fun tearDown() {
        ProgressSyncRepository.resetDeleteHooksForTest()
    }

    @Test
    fun h02DeletesCrossUserCollectionsAndRoomsBeforeParentUserDoc() = runBlocking {
        val queried = mutableListOf<String>()
        val deleted = mutableListOf<String>()

        ProgressSyncRepository.listDocsHook = { _, _, colPath ->
            when (colPath) {
                "doubts/d1/answers" -> listOf("a_other")
                "guilds/g1/members" -> listOf("u_member")
                "rooms" -> listOf("r1")
                else -> emptyList()
            }
        }
        ProgressSyncRepository.runQueryHook = { _, _, colId, field, value, allDesc ->
            queried.add("$colId:$field=$value:desc=$allDesc")
            when (colId) {
                "doubts" -> listOf("doubts/d1")
                "answers" -> listOf("doubts/d9/answers/a_mine")
                "guilds" -> listOf("guilds/g1")
                "guild_invites" -> listOf("guild_invites/INV1")
                else -> emptyList()
            }
        }
        ProgressSyncRepository.deleteDocHook = { _, _, path ->
            deleted.add(path)
            true
        }

        val ok = ProgressSyncRepository.deleteAllCloudData(context, "u1", "tok")
        assertTrue(ok)

        assertTrue(queried.contains("doubts:authorUid=u1:desc=false"))
        assertTrue(queried.contains("answers:authorUid=u1:desc=true"))
        assertTrue(queried.contains("guilds:ownerUid=u1:desc=false"))
        assertTrue(queried.contains("guild_invites:ownerUid=u1:desc=false"))

        assertTrue(deleted.contains("doubts/d1/answers/a_other"))
        assertTrue(deleted.contains("doubts/d1"))
        assertTrue(deleted.contains("doubts/d9/answers/a_mine"))
        assertTrue(deleted.contains("guilds/g1/members/u_member"))
        assertTrue(deleted.contains("guilds/g1"))
        assertTrue(deleted.contains("guild_invites/INV1"))

        val partIdx = deleted.indexOf("rooms/r1/participants/u1")
        val memIdx = deleted.indexOf("rooms/r1/members/u1")
        assertTrue("participants must be deleted before members", partIdx in 0 until memIdx)
        assertEquals("users/u1", deleted.last())
    }

    @Test
    fun h02QuotaGuardStopsAt15kWrites() = runBlocking {
        val hugeIds = (1..15_050).map { "s$it" }
        ProgressSyncRepository.listDocsHook = { _, _, colPath ->
            if (colPath.endsWith("/sessions")) hugeIds else emptyList()
        }
        ProgressSyncRepository.runQueryHook = { _, _, _, _, _, _ -> emptyList() }
        var deleteCalls = 0
        ProgressSyncRepository.deleteDocHook = { _, _, _ ->
            deleteCalls++
            true
        }

        val ok = ProgressSyncRepository.deleteAllCloudData(context, "u_heavy", "tok")
        assertFalse("Should report incomplete when quota cap hit", ok)
        assertEquals(ProgressSyncRepository.MAX_DELETE_WRITES_PER_RUN, deleteCalls)
        val telemetry = ProgressSyncRepository.deletionTelemetry()
        assertEquals(ProgressSyncRepository.MAX_DELETE_WRITES_PER_RUN.toLong(), telemetry["deleted_docs"])
        assertTrue((telemetry["remaining_docs"] ?: 0L) > 0L)
    }

    @Test
    fun blockAuraResolvesLinkedDueMasteredAndNone() {
        assertEquals(BlockAuraState.NONE, BlockAuraLogic.resolveState(false, isDue = false, isMastered = false))
        assertEquals(BlockAuraState.LINKED, BlockAuraLogic.resolveState(true, isDue = false, isMastered = false))
        assertEquals(BlockAuraState.DUE, BlockAuraLogic.resolveState(true, isDue = true, isMastered = false))
        assertEquals(BlockAuraState.MASTERED, BlockAuraLogic.resolveState(true, isDue = true, isMastered = true))
    }

    @Test
    fun highlighterBloomTransitionsOver100ms() {
        val start = HighlighterBloomLogic.computeBloom(elapsedMs = 0L, baseWidthPx = 20f, baseAlpha = 1.0f)
        assertEquals(24f, start.widthPx, 0.01f) // 120% width
        assertEquals(0.5f, start.alpha, 0.01f)

        val mid = HighlighterBloomLogic.computeBloom(elapsedMs = 50L, baseWidthPx = 20f, baseAlpha = 1.0f)
        assertEquals(22f, mid.widthPx, 0.01f)
        assertEquals(0.75f, mid.alpha, 0.01f)

        val settled = HighlighterBloomLogic.computeBloom(elapsedMs = 100L, baseWidthPx = 20f, baseAlpha = 1.0f)
        assertEquals(20f, settled.widthPx, 0.01f)
        assertEquals(1.0f, settled.alpha, 0.01f)
    }
}
