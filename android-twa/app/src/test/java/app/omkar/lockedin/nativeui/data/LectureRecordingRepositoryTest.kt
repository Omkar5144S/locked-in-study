package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.LectureRecordingDao
import app.omkar.lockedin.data.db.LectureRecordingEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class LectureRecordingRepositoryTest {
    private class FakeDao : LectureRecordingDao {
        val rows = linkedMapOf<String, LectureRecordingEntity>()
        override suspend fun upsert(recording: LectureRecordingEntity) { rows[recording.id] = recording }
        override suspend fun listAll(): List<LectureRecordingEntity> = rows.values.sortedByDescending { it.createdAt }
        override suspend fun deleteById(id: String) { rows.remove(id) }
        override suspend fun upsertAll(recordings: List<LectureRecordingEntity>) { recordings.forEach { rows[it.id] = it } }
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
    fun savesClampsDurationAndAttachesTranscript() = runBlocking {
        val repo = LectureRecordingRepository(FakeDao()) { 9000L }
        val rec = repo.saveRecording("/files/lec1.m4a", 999_999L, "Physics", "Optics", "Snell's law")
        assertEquals(LectureRecordingRepository.MAX_LECTURE_DURATION_MS, rec.durationMs)
        assertEquals("Snell's law", rec.transcript)
        assertEquals(1, repo.listAll().size)
        repo.delete(rec.id)
        assertEquals(0, repo.listAll().size)
    }
}
