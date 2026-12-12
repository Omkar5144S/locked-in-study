package app.omkar.lockedin.nativeui.ui.notebook

import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import org.junit.Assert.assertEquals
import org.junit.Test

/** Pure, JVM-only tests: no Android or org.json code paths are exercised. */
class NotesPowerSyncTest {

    private fun page(id: String, stamp: Long = 0L, text: String = ""): NotePage = NotePage(
        pageId = id,
        recognizedText = text,
        updatedAtMs = stamp
    )

    private fun deck(id: String, stamp: Long, vararg pages: NotePage): NoteDeck = NoteDeck(
        id = id,
        folderName = "Physics",
        title = id,
        pages = pages.toList(),
        updatedAtMs = stamp
    )

    @Test
    fun syncFileNameSanitizesUnsafeCharacters() {
        assertEquals("notes_sync_deckid42.json.gz", NotesPowerSync.syncFileName("deck id/42"))
        assertEquals("notes_sync_A_b-9.json.gz", NotesPowerSync.syncFileName("A_b-9"))
    }

    @Test
    fun syncFileNameFallsBackWhenNothingIsSafe() {
        assertEquals("notes_sync_unknown.json.gz", NotesPowerSync.syncFileName("!!!@@@"))
        assertEquals("notes_sync_unknown.json.gz", NotesPowerSync.syncFileName(""))
    }

    @Test
    fun mergePreservesLocalPageOrderEvenWhenRemoteWinsOne() {
        val local = deck("d", 1000L, page("a"), page("b"), page("c"))
        val remote = deck("d", 5000L, page("c", 2000L), page("a", 100L))
        val result = NotesPowerSync.mergeDecks(local, remote)
        assertEquals(listOf("a", "b", "c"), result.pages.map { it.pageId })
    }

    @Test
    fun mergeAppendsRemoteOnlyPagesAfterLocalPages() {
        val local = deck("d", 1000L, page("a"))
        val remote = deck("d", 2000L, page("z", 5L), page("y", 6L))
        val result = NotesPowerSync.mergeDecks(local, remote)
        assertEquals(listOf("a", "z", "y"), result.pages.map { it.pageId })
        assertEquals(0, result.decisions.size)
        assertEquals(0, result.conflicts)
    }

    @Test
    fun sharedPageWithNewerRemoteStampWins() {
        val local = deck("d", 10L, page("p", 100L, "local"))
        val remote = deck("d", 20L, page("p", 200L, "remote"))
        val result = NotesPowerSync.mergeDecks(local, remote)
        assertEquals("remote", result.pages.first().recognizedText)
        assertEquals("remote", result.decisions.first().winner)
        assertEquals(100L, result.decisions.first().localStamp)
        assertEquals(200L, result.decisions.first().remoteStamp)
    }

    @Test
    fun tieOnSharedPageGoesToLocal() {
        val local = deck("d", 10L, page("p", 300L, "local"))
        val remote = deck("d", 10L, page("p", 300L, "remote"))
        val result = NotesPowerSync.mergeDecks(local, remote)
        assertEquals("local", result.pages.first().recognizedText)
        assertEquals("local", result.decisions.first().winner)
    }

    @Test
    fun zeroPageStampsFallBackToDeckTimestamps() {
        val local = deck("d", 10_000L, page("p", 0L, "local"))
        val remote = deck("d", 20_000L, page("p", 0L, "remote"))
        val result = NotesPowerSync.mergeDecks(local, remote)
        assertEquals(10_000L, result.decisions.first().localStamp)
        assertEquals(20_000L, result.decisions.first().remoteStamp)
        assertEquals("remote", result.decisions.first().winner)
        assertEquals("remote", result.pages.first().recognizedText)

        val localNewer = NotesPowerSync.mergeDecks(deck("d", 30_000L, page("p")), remote)
        assertEquals("local", localNewer.decisions.first().winner)
        assertEquals(30_000L, localNewer.decisions.first().localStamp)
    }

    @Test
    fun conflictsCountedOnlyForNearSimultaneousNonZeroStamps() {
        val local = deck(
            "d", 0L,
            page("near", 1000L),
            page("far", 1000L),
            page("zeroLocal", 0L),
            page("same", 2000L)
        )
        val remote = deck(
            "d", 0L,
            page("near", 1500L),
            page("far", 100_000L),
            page("zeroLocal", 5000L),
            page("same", 2000L)
        )
        val result = NotesPowerSync.mergeDecks(local, remote)
        assertEquals(1, result.conflicts)
        assertEquals(listOf("near", "far", "zeroLocal", "same"), result.decisions.map { it.pageId })
    }

    @Test
    fun conflictSummaryFormatsMergedAndConflictCounts() {
        val local = deck("d", 0L, page("near", 1000L), page("other", 500L))
        val remote = deck("d", 0L, page("near", 1200L), page("other", 5000L))
        val result = NotesPowerSync.mergeDecks(local, remote)
        assertEquals(
            "2 page(s) merged automatically; 1 near-simultaneous conflict(s)",
            NotesPowerSync.conflictSummary(result)
        )
    }

    @Test
    fun statusLabelsCoverAllFourStates() {
        assertEquals("Synced", NotesPowerSync.statusLabel(NotesSyncState.SYNCED))
        assertEquals("Syncing…", NotesPowerSync.statusLabel(NotesSyncState.SYNCING))
        assertEquals("Offline", NotesPowerSync.statusLabel(NotesSyncState.OFFLINE))
        assertEquals("Conflicts", NotesPowerSync.statusLabel(NotesSyncState.CONFLICT))
    }

    @Test
    fun decisionsRecordEverySharedPageInLocalOrder() {
        val local = deck("d", 0L, page("a", 10L), page("b", 20L), page("c", 30L))
        val remote = deck("d", 0L, page("c", 40L), page("b", 15L), page("a", 5L))
        val result = NotesPowerSync.mergeDecks(local, remote)
        assertEquals(3, result.decisions.size)
        assertEquals(listOf("a", "b", "c"), result.decisions.map { it.pageId })
        assertEquals(listOf("local", "local", "remote"), result.decisions.map { it.winner })
    }
}
