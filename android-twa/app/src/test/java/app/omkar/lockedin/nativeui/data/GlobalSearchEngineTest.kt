package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.nativeui.data.GlobalSearchEngine.Item
import app.omkar.lockedin.nativeui.data.GlobalSearchEngine.ResultType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalSearchEngineTest {

    private val items = listOf(
        Item("n1", ResultType.NOTE, "Electrostatics notes", "Gauss law", "electric field", 2),
        Item("p1", ResultType.PYQ, "Rotational Motion PYQ", "JEE Main 2023", "torque angular momentum", 5),
        Item("d1", ResultType.DECK, "Electrostatics cards", "10 cards", "formula", 9),
        Item("c1", ResultType.COMMAND, "Open AI Doubt", "Ask a question", "chat tutor", 30),
        Item("v1", ResultType.VIDEO, "Rotational Motion lecture", "Physics", "kinematics", 12)
    )

    @Test
    fun `normalize trims lowercases and collapses whitespace`() {
        assertEquals("rotational motion", GlobalSearchEngine.normalize("  Rotational   Motion \n"))
    }

    @Test
    fun `empty query returns recent items in recency order`() {
        val results = GlobalSearchEngine.rank("", items, recentIds = listOf("d1", "n1"))
        assertEquals(listOf("d1", "n1"), results.map { it.item.id })
        assertTrue(results.all { it.score == 0 })
    }

    @Test
    fun `exact title match outranks prefix and substring matches`() {
        val index = items + Item("n2", ResultType.NOTE, "Electrostatics", "short", "", 30)
        val results = GlobalSearchEngine.rank("Electrostatics", index)
        assertEquals("n2", results.first().item.id)
        assertTrue(results.first().score >= GlobalSearchEngine.EXACT_TITLE)
    }

    @Test
    fun `recently used item gets a ranking boost`() {
        val plain = GlobalSearchEngine.rank("electrostatics", items).first { it.item.id == "n1" }.score
        val boosted = GlobalSearchEngine.rank("electrostatics", items, recentIds = listOf("n1")).first { it.item.id == "n1" }.score
        assertEquals(GlobalSearchEngine.RECENT_BOOST, boosted - plain)
    }

    @Test
    fun `token overlap across title keywords and subtitle contributes score`() {
        val results = GlobalSearchEngine.rank("angular momentum", items)
        assertTrue(results.any { it.item.id == "p1" })
        val pyq = results.first { it.item.id == "p1" }
        assertTrue(pyq.score > GlobalSearchEngine.KEYWORD_TOKEN)
    }

    @Test
    fun `limit is respected and no results for empty index`() {
        assertEquals(3, GlobalSearchEngine.rank("motion", items, limit = 3).size)
        assertTrue(GlobalSearchEngine.rank("motion", emptyList()).isEmpty())
        assertTrue(GlobalSearchEngine.rank("motion", items, limit = 0).isEmpty())
    }

    @Test
    fun `ordering is deterministic for equal scores`() {
        val a = GlobalSearchEngine.rank("lecture", items).map { it.item.id }
        assertEquals(a, GlobalSearchEngine.rank("lecture", items).map { it.item.id })
    }
}
