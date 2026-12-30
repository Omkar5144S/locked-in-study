package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.DefinitionBankDao
import app.omkar.lockedin.data.db.DefinitionEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefinitionBankRepositoryTest {
    private class FakeDao : DefinitionBankDao {
        val rows = linkedMapOf<String, DefinitionEntity>()
        override suspend fun upsert(entry: DefinitionEntity) { rows[entry.id] = entry }
        override suspend fun listAll(): List<DefinitionEntity> = rows.values.sortedByDescending { it.createdAt }
        override suspend fun getBySubject(subject: String): List<DefinitionEntity> =
            rows.values.filter { it.subject == subject }
        override suspend fun search(query: String): List<DefinitionEntity> =
            rows.values.filter {
                it.term.contains(query, ignoreCase = true) ||
                    it.definition.contains(query, ignoreCase = true)
            }
        override suspend fun findByTermAndSubject(term: String, subject: String): DefinitionEntity? =
            rows.values.firstOrNull { it.term.equals(term, true) && it.subject.equals(subject, true) }
        override suspend fun upsertAll(entries: List<DefinitionEntity>) { entries.forEach { rows[it.id] = it } }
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
    fun dedupsAndSearchesDefinitions() = runBlocking {
        val repo = DefinitionBankRepository(FakeDao())
        assertTrue(repo.addIfMissing("Impulse", "Change in momentum", "Physics"))
        assertFalse(repo.addIfMissing("impulse", "Duplicate", "physics"))
        assertTrue(repo.addIfMissing("Molarity", "Moles per liter", "Chemistry"))
        assertEquals(2, repo.listAll().size)
        assertEquals(listOf("Impulse"), repo.search("momentum").map { it.term })
    }

    @Test
    fun extractsFromNotePatterns() {
        val pairs = DefinitionBankRepository.extractFromNote(
            "Velocity = rate of change of displacement\nTorque: rotational force\nplain text line"
        )
        assertEquals(2, pairs.size)
        assertEquals("Velocity", pairs[0].first)
        assertEquals("Torque", pairs[1].first)
    }
}
