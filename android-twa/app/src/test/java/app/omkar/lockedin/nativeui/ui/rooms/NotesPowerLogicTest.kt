package app.omkar.lockedin.nativeui.ui.rooms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/** R3: pure search-index, version-history and audio-naming logic (no Android stubs). */
class NotesPowerLogicTest {

    private fun entry(
        deckId: String,
        pageIndex: Int,
        text: String,
        updatedAtMs: Long
    ) = NoteSearchEntry(
        deckId = deckId,
        folderName = "Physics",
        deckTitle = "Notes",
        pageId = "page-$deckId-$pageIndex",
        pageIndex = pageIndex,
        text = text,
        updatedAtMs = updatedAtMs
    )

    // ---- normalizeForSearch ------------------------------------------------------------------

    @Test
    fun normalizeForSearchLowercasesCollapsesWhitespaceAndTrims() {
        assertEquals(
            "hello world again",
            NotesPowerStore.normalizeForSearch("  Hello \t WORLD\n again  ")
        )
        assertEquals("a b c", NotesPowerStore.normalizeForSearch("a   b\t\tc"))
        assertEquals("", NotesPowerStore.normalizeForSearch("  \t\n "))
    }

    // ---- findMatch ---------------------------------------------------------------------------

    @Test
    fun findMatchReturnsOriginalOffsetsWithUppercaseAndMultipleSpaces() {
        val text = "Alpha   BETA  gamma"
        val match = NotesPowerStore.findMatch(text, "BETA")
        assertEquals(8 to 12, match)
        assertEquals("BETA", match?.let { text.substring(it.first, it.second) })
    }

    @Test
    fun findMatchIgnoresWhitespaceShapeAndCase() {
        val text = "Newton's   THIRD Law of Motion"
        val match = NotesPowerStore.findMatch(text, "  third  ")
        assertEquals("THIRD", match?.let { text.substring(it.first, it.second) })
    }

    @Test
    fun findMatchRejectsBlankAndMissingQuery() {
        assertNull(NotesPowerStore.findMatch("hello world", "   "))
        assertNull(NotesPowerStore.findMatch("hello world", ""))
        assertNull(NotesPowerStore.findMatch("hello world", "quantum"))
    }

    // ---- makeSnippet -------------------------------------------------------------------------

    @Test
    fun makeSnippetCollapsesWhitespaceAndMarksClippedEdges() {
        val text = "prefix words   around the TARGET phrase and more suffix text"
        val match = NotesPowerStore.findMatch(text, "TARGET")!!
        val snippet = NotesPowerStore.makeSnippet(text, match.first, match.second, radius = 6)
        assertTrue(snippet.startsWith("…"))
        assertTrue(snippet.endsWith("…"))
        assertTrue(snippet.contains("TARGET"))
        assertFalse(snippet.contains("   "))
    }

    @Test
    fun makeSnippetOmitsEllipsisAtTextEdges() {
        val snippet = NotesPowerStore.makeSnippet("TARGET at the very beginning", 0, 6, radius = 4)
        assertFalse(snippet.startsWith("…"))
        assertTrue(snippet.endsWith("…"))
        assertTrue(snippet.contains("TARGET"))
    }

    // ---- searchEntries -----------------------------------------------------------------------

    @Test
    fun searchEntriesRanksNewestFirstAndRespectsLimit() {
        val entries = listOf(
            entry("d1", 0, "oldest MATCH here", 100L),
            entry("d2", 0, "newest MATCH here", 300L),
            entry("d3", 0, "middle MATCH here", 200L)
        )
        assertEquals(
            listOf("d2", "d3", "d1"),
            NotesPowerStore.searchEntries(entries, "match").map { it.deckId }
        )
        assertEquals(2, NotesPowerStore.searchEntries(entries, "match", limit = 2).size)
    }

    @Test
    fun searchEntriesTieBreaksByDeckIdThenPageIndex() {
        val entries = listOf(
            entry("b", 2, "MATCH value", 500L),
            entry("a", 1, "MATCH value", 500L),
            entry("a", 0, "MATCH value", 500L)
        )
        assertEquals(
            listOf("a" to 0, "a" to 1, "b" to 2),
            NotesPowerStore.searchEntries(entries, "match").map { it.deckId to it.pageIndex }
        )
    }

    @Test
    fun searchEntriesBlankQueryReturnsEmpty() {
        val entries = listOf(entry("a", 0, "match me", 1L))
        assertTrue(NotesPowerStore.searchEntries(entries, "  \t ").isEmpty())
        assertTrue(NotesPowerStore.searchEntries(entries, "", limit = 0).isEmpty())
    }

    @Test
    fun searchHitCarriesSnippetDeckMetadataAndOriginalIndices() {
        val entry = entry("deck-1", 3, "visible  QUANTUM result text", 10L)
        val hit = NotesPowerStore.searchEntries(listOf(entry), "quantum").single()
        assertEquals("Physics", hit.folderName)
        assertEquals("Notes", hit.deckTitle)
        assertEquals(3, hit.pageIndex)
        assertEquals("QUANTUM", entry.text.substring(hit.matchStart, hit.matchEnd))
        assertTrue(hit.snippet.contains("QUANTUM"))
    }

    // ---- upsert / remove ---------------------------------------------------------------------

    @Test
    fun upsertDeckEntriesReplacesDeckAndReadsRecognizedText() {
        val existing = listOf(
            entry("target", 0, "stale text", 1L),
            entry("other", 0, "keep me", 2L)
        )
        val deck = NoteDeck(
            id = "target",
            folderName = "Physics",
            title = "Electrostatics",
            updatedAtMs = 999L,
            pages = listOf(
                NotePage(pageId = "p1", recognizedText = "Coulomb law", updatedAtMs = 700L),
                NotePage(pageId = "p2", recognizedText = "   ", updatedAtMs = 800L),
                NotePage(pageId = "p3", recognizedText = "Gauss theorem", updatedAtMs = 0L)
            )
        )
        val result = NotesPowerStore.upsertDeckEntries(existing, deck)
        assertEquals(3, result.size)
        assertFalse(result.any { it.deckId == "target" && it.text == "stale text" })
        assertEquals("keep me", result.single { it.deckId == "other" }.text)

        val first = result.single { it.pageId == "p1" }
        assertEquals("Coulomb law", first.text)
        assertEquals("Physics", first.folderName)
        assertEquals("Electrostatics", first.deckTitle)
        assertEquals(0, first.pageIndex)
        assertEquals(700L, first.updatedAtMs)

        val fallback = result.single { it.pageId == "p3" }
        assertEquals(999L, fallback.updatedAtMs)
        assertFalse(result.any { it.pageId == "p2" })
    }

    @Test
    fun removeDeckEntriesDropsOnlyRequestedDeck() {
        val entries = listOf(
            entry("a", 0, "x", 1L),
            entry("b", 0, "y", 2L),
            entry("a", 1, "z", 3L)
        )
        assertEquals(listOf("b"), NotesPowerStore.removeDeckEntries(entries, "a").map { it.deckId })
        assertEquals(3, NotesPowerStore.removeDeckEntries(entries, "none").size)
    }

    // ---- pruneVersions -----------------------------------------------------------------------

    @Test
    fun pruneVersionsOrdersNewestFirstCapsCountAndClampsKeep() {
        val versions = listOf(
            NoteVersion("old", 100L, 10L),
            NoteVersion("new", 300L, 30L),
            NoteVersion("mid", 200L, 20L)
        )
        assertEquals(
            listOf("new", "mid", "old"),
            NotesPowerStore.pruneVersions(versions).map { it.id }
        )
        assertEquals(listOf("new", "mid"), NotesPowerStore.pruneVersions(versions, 2).map { it.id })
        assertEquals(listOf("new"), NotesPowerStore.pruneVersions(versions, 0).map { it.id })
        assertEquals(listOf("new"), NotesPowerStore.pruneVersions(versions, -5).map { it.id })
    }

    // ---- versionLabel ------------------------------------------------------------------------

    @Test
    fun versionLabelFormatsAsYearMonthDayHourMinute() {
        val cal = Calendar.getInstance(TimeZone.getDefault()).apply {
            clear()
            set(2026, Calendar.DECEMBER, 12, 9, 7, 0)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals("2026-12-12 09:07", NotesPowerStore.versionLabel(cal.timeInMillis))
    }

    // ---- audio naming ------------------------------------------------------------------------

    @Test
    fun pageAudioFileNameSanitizesPageIdAndKeepsTimestamp() {
        assertEquals("note_audio_abc_1234.m4a", NotesPowerStore.pageAudioFileName("abc", 1234L))
        assertEquals("note_audio_unknown_0.m4a", NotesPowerStore.pageAudioFileName("!!!", 0L))
        assertEquals("note_audio_A_b-9_7.m4a", NotesPowerStore.pageAudioFileName("A_b-9", 7L))
    }

    @Test
    fun formatAudioDurationProducesMinutesAndPaddedSeconds() {
        assertEquals("0:00", NotesPowerStore.formatAudioDuration(0L))
        assertEquals("0:05", NotesPowerStore.formatAudioDuration(5_000L))
        assertEquals("1:02", NotesPowerStore.formatAudioDuration(62_350L))
        assertEquals("12:09", NotesPowerStore.formatAudioDuration(729_000L))
        assertEquals("0:00", NotesPowerStore.formatAudioDuration(-1L))
    }
}
