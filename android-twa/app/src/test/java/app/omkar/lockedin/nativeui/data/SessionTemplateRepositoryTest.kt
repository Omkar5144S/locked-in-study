package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.SessionTemplateDao
import app.omkar.lockedin.data.db.SessionTemplateEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionTemplateRepositoryTest {

    private class FakeSessionTemplateDao : SessionTemplateDao {
        private val rows = linkedMapOf<String, SessionTemplateEntity>()

        override suspend fun upsert(entity: SessionTemplateEntity) {
            rows[entity.id] = entity
        }

        override suspend fun upsertAll(entities: List<SessionTemplateEntity>) {
            entities.forEach { rows[it.id] = it }
        }

        override suspend fun getRecent(limit: Int): List<SessionTemplateEntity> =
            rows.values.sortedByDescending { it.createdAt }.take(limit)

        override suspend fun getAll(): List<SessionTemplateEntity> =
            rows.values.sortedByDescending { it.createdAt }

        override suspend fun getById(id: String): SessionTemplateEntity? = rows[id]

        override suspend fun deleteById(id: String) {
            rows.remove(id)
        }

        override suspend fun count(): Int = rows.size

        override suspend fun clear() {
            rows.clear()
        }

        override suspend fun softDeleteById(id: String, deletedAtHlc: String) {
            rows[id]?.let { rows[id] = it.copy(deletedAtHlc = deletedAtHlc) }
        }

        override suspend fun purgeTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int {
            val keys = rows.values.filter { it.deletedAtHlc != null && it.deletedAtHlc!! < cutoffHlc && it.deletedAtHlc!! <= confirmedSyncHlc }.map { it.id }
            keys.forEach { rows.remove(it) }
            return keys.size
        }
    }

    @Test
    fun saveUsesDefaultNameWhenBlank() = runBlocking {
        val repo = SessionTemplateRepository(FakeSessionTemplateDao())
        val saved = repo.save(subject = "Chemistry", workMin = 45, breakMin = 10, cycles = 2, name = "  ")
        assertEquals("Chemistry 45m", saved.name)
        assertEquals(1, repo.getAll().size)
    }

    @Test
    fun crudAndLaunchPrefillsExactValues() = runBlocking {
        val repo = SessionTemplateRepository(FakeSessionTemplateDao())
        val t1 = repo.save("Physics", 25, 5, 4, "Morning Sprint", id = "t1", nowMs = 100L)
        val t2 = repo.save("Maths", 50, 10, 2, null, id = "t2", nowMs = 200L)

        val all = repo.getAll()
        assertEquals(listOf("t2", "t1"), all.map { it.id })

        val launch = repo.launch(t1)
        assertEquals("Physics", launch.subject)
        assertEquals(25, launch.workMin)
        assertEquals(5, launch.breakMin)
        assertEquals(4, launch.cycles)

        repo.delete(t2.id)
        assertEquals(1, repo.getAll().size)
        assertTrue(repo.getAll().none { it.id == "t2" })
    }
}
