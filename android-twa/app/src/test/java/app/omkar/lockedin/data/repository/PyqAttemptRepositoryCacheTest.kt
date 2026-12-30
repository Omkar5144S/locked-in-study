package app.omkar.lockedin.data.repository

import app.omkar.lockedin.data.db.ChapterStatsDao
import app.omkar.lockedin.data.db.ChapterStatsEntity
import app.omkar.lockedin.data.db.PyqAttemptEntity
import app.omkar.lockedin.data.db.PyqAttemptEntityDao
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pure-JVM verification for PyqAttemptRepository's in-memory chapter accuracy cache.
 * Runs locally without native SQLite.
 */
class PyqAttemptRepositoryCacheTest {

    private class FakePyqAttemptDao : PyqAttemptEntityDao {
        val rows = mutableListOf<PyqAttemptEntity>()
        override suspend fun insert(entity: PyqAttemptEntity) { rows.add(entity) }
        override suspend fun insertAll(entities: List<PyqAttemptEntity>) { rows.addAll(entities) }
        override suspend fun getByQuestionId(questionId: String): List<PyqAttemptEntity> =
            rows.filter { it.questionId == questionId }
        override suspend fun getRecent(limit: Int): List<PyqAttemptEntity> =
            rows.sortedByDescending { it.timestampMs }.take(limit)
        override suspend fun getAll(): List<PyqAttemptEntity> = rows.toList()
        override suspend fun count(): Int = rows.size
        override suspend fun softDeleteById(id: String, deletedAtHlc: String) {
            val idx = rows.indexOfFirst { it.id == id }
            if (idx >= 0) rows[idx] = rows[idx].copy(deletedAtHlc = deletedAtHlc)
        }
        override suspend fun purgeTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int {
            val before = rows.size
            rows.removeAll { it.deletedAtHlc != null && it.deletedAtHlc!! < cutoffHlc && it.deletedAtHlc!! <= confirmedSyncHlc }
            return before - rows.size
        }
        override suspend fun clear() { rows.clear() }
    }

    private class FakeChapterStatsDao : ChapterStatsDao() {
        val stats = linkedMapOf<Pair<String, String>, ChapterStatsEntity>()
        var getAllCallCount: Int = 0

        override suspend fun get(subject: String, chapter: String): ChapterStatsEntity? =
            stats[subject to chapter]

        override suspend fun getAll(): List<ChapterStatsEntity> {
            getAllCallCount++
            return stats.values.toList()
        }

        override suspend fun upsert(entity: ChapterStatsEntity) {
            stats[entity.subject to entity.chapter] = entity
        }

        override suspend fun upsertAll(entities: List<ChapterStatsEntity>) {
            entities.forEach { upsert(it) }
        }

        override suspend fun count(): Int = stats.size

        override suspend fun countMastered(): Int =
            stats.values.count { it.totalCount >= 5 && (it.correctCount * 100 / it.totalCount) >= 80 }

        override suspend fun clear() { stats.clear() }
    }

    @Test
    fun repeatedCallsHitCacheWithoutRequeryingRoom() = runBlocking {
        val attemptDao = FakePyqAttemptDao()
        val statsDao = FakeChapterStatsDao().apply {
            upsert(ChapterStatsEntity("Physics", "Kinematics", correctCount = 3, totalCount = 4, lastUpdatedMs = 100L))
        }
        val repo = PyqAttemptRepository(attemptDao, statsDao, database = null)

        val first = repo.getCachedChapterAccuracyMap()
        val second = repo.getCachedChapterAccuracyMap()
        val third = repo.getChapterAccuracy()

        assertEquals(1, statsDao.getAllCallCount)
        assertEquals(75, first["Physics" to "Kinematics"]?.accuracyPercent)
        assertEquals(75, second["Physics" to "Kinematics"]?.accuracyPercent)
        assertEquals(1, third.size)
    }

    @Test
    fun recordAttemptInvalidatesCacheAndReflectsUpdatedStats() = runBlocking {
        val attemptDao = FakePyqAttemptDao()
        val statsDao = FakeChapterStatsDao().apply {
            upsert(ChapterStatsEntity("Physics", "Optics", correctCount = 1, totalCount = 2, lastUpdatedMs = 100L))
        }
        val repo = PyqAttemptRepository(attemptDao, statsDao, database = null)

        val before = repo.getCachedChapterAccuracyMap()
        assertEquals(50, before["Physics" to "Optics"]?.accuracyPercent)
        assertEquals(1, statsDao.getAllCallCount)

        repo.recordAttempt(
            questionId = "q-optics-3",
            subject = "Physics",
            chapter = "Optics",
            correct = true,
            timeMs = 12_000L,
            timestampMs = 200L,
            sourceScreen = "PracticeMode"
        )

        val after = repo.getCachedChapterAccuracyMap()
        assertEquals(2, statsDao.getAllCallCount)
        assertEquals(3, after["Physics" to "Optics"]?.attempted)
        assertEquals(2, after["Physics" to "Optics"]?.correct)
        assertEquals(66, after["Physics" to "Optics"]?.accuracyPercent)
    }
}
