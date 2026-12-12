package app.omkar.lockedin.nativeui.ui.rooms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** R2 Step 2: library sort + trash-retention pure logic. */
class LibrarySortTest {

    private fun deck(
        id: String,
        title: String,
        updatedAtMs: Long,
        favourite: Boolean = false,
        order: Int = 0,
        size: Long = 0L,
        trashed: Boolean = false,
        trashedAtMs: Long = 0L
    ) = NoteDeck(
        id = id,
        folderName = "Physics",
        title = title,
        updatedAtMs = updatedAtMs,
        isFavourite = favourite,
        librarySortOrder = order,
        fileSizeBytes = size,
        isTrashed = trashed,
        trashedAtMs = trashedAtMs
    )

    @Test
    fun favouritesPinToTopInEveryMode() {
        val decks = listOf(
            deck("a", "Alpha", updatedAtMs = 300),
            deck("b", "Beta", updatedAtMs = 100, favourite = true),
            deck("c", "Gamma", updatedAtMs = 200)
        )
        for (mode in LibrarySortMode.entries) {
            assertEquals("b", NotesStorage.sortDecksForLibrary(decks, mode).first().id)
        }
    }

    @Test
    fun recentSortsByUpdatedDesc() {
        val decks = listOf(
            deck("a", "Alpha", updatedAtMs = 100),
            deck("b", "Beta", updatedAtMs = 300),
            deck("c", "Gamma", updatedAtMs = 200)
        )
        assertEquals(listOf("b", "c", "a"), NotesStorage.sortDecksForLibrary(decks, LibrarySortMode.RECENT).map { it.id })
    }

    @Test
    fun nameSortsCaseInsensitiveAsc() {
        val decks = listOf(
            deck("a", "beta", updatedAtMs = 1),
            deck("b", "Alpha", updatedAtMs = 2),
            deck("c", "gamma", updatedAtMs = 3)
        )
        assertEquals(listOf("b", "a", "c"), NotesStorage.sortDecksForLibrary(decks, LibrarySortMode.NAME).map { it.id })
    }

    @Test
    fun sizeSortsByFileBytesDesc() {
        val decks = listOf(
            deck("a", "Alpha", updatedAtMs = 1, size = 10),
            deck("b", "Beta", updatedAtMs = 2, size = 99),
            deck("c", "Gamma", updatedAtMs = 3, size = 50)
        )
        assertEquals(listOf("b", "c", "a"), NotesStorage.sortDecksForLibrary(decks, LibrarySortMode.SIZE).map { it.id })
    }

    @Test
    fun customSortsByLibraryOrderThenRecent() {
        val decks = listOf(
            deck("a", "Alpha", updatedAtMs = 300, order = 2),
            deck("b", "Beta", updatedAtMs = 100, order = 1),
            deck("c", "Gamma", updatedAtMs = 200, order = 0)
        )
        // order 0 (never reordered) sorts first, then explicit orders ascending.
        assertEquals(listOf("c", "b", "a"), NotesStorage.sortDecksForLibrary(decks, LibrarySortMode.CUSTOM).map { it.id })
    }

    @Test
    fun trashExpiresAfterThirtyDays() {
        val now = 100L * 24 * 60 * 60 * 1000
        val fresh = deck("a", "Alpha", 0, trashed = true, trashedAtMs = now - 29L * 24 * 60 * 60 * 1000)
        val stale = deck("b", "Beta", 0, trashed = true, trashedAtMs = now - 30L * 24 * 60 * 60 * 1000)
        val live = deck("c", "Gamma", 0, trashed = false, trashedAtMs = now - 90L * 24 * 60 * 60 * 1000)
        assertFalse(NotesStorage.isTrashExpired(fresh, now))
        assertTrue(NotesStorage.isTrashExpired(stale, now))
        assertFalse(NotesStorage.isTrashExpired(live, now))
    }
}
