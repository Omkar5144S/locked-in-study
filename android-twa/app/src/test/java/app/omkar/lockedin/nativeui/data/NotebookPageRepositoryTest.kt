package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.NotebookPageDao
import app.omkar.lockedin.data.db.NotebookPageEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class NotebookPageRepositoryTest {
    private class FakeDao : NotebookPageDao {
        val rows = linkedMapOf<String, NotebookPageEntity>()
        override suspend fun upsert(page: NotebookPageEntity) { rows[page.id] = page }
        override suspend fun listAll(): List<NotebookPageEntity> = rows.values.sortedByDescending { it.savedAtMs }
        override suspend fun search(query: String): List<NotebookPageEntity> =
            listAll().filter {
                it.pageText.contains(query, ignoreCase = true) ||
                    it.subject.contains(query, ignoreCase = true)
            }
        override suspend fun deleteById(id: String) { rows.remove(id) }
        override suspend fun upsertAll(pages: List<NotebookPageEntity>) { pages.forEach { rows[it.id] = it } }
        override suspend fun softDeleteById(id: String, deletedAtHlc: String) {
            rows[id]?.let { rows[id] = it.copy(deletedAtHlc = deletedAtHlc) }
        }
        override suspend fun purgeTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int {
            val keys = rows.values.filter { it.deletedAtHlc != null && it.deletedAtHlc!! < cutoffHlc && it.deletedAtHlc!! <= confirmedSyncHlc }.map { it.id }
            keys.forEach { rows.remove(it) }
            return keys.size
        }
        override suspend fun clear() { rows.clear() }
    }

    @Test
    fun saveAndSearchFiltersPages() = runBlocking {
        var now = 1000L
        val repo = NotebookPageRepository(FakeDao(), nowMs = { now })
        repo.savePage("Physics", "Kinematics", "v = u + at", id = "p1")
        now = 2000L
        repo.savePage("Chemistry", "Equilibrium", "Kc = [C]/[A]", id = "p2")

        assertEquals(2, repo.listAll().size)
        assertEquals("p2", repo.listAll().first().id)
        assertEquals(listOf("p1"), repo.search("u + at").map { it.id })
        assertEquals(listOf("p2"), repo.search("chem").map { it.id })
        repo.delete("p1")
        assertEquals(1, repo.listAll().size)
    }
}
