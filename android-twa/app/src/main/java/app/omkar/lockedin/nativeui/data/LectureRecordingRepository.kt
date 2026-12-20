package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.LectureRecordingDao
import app.omkar.lockedin.data.db.LectureRecordingEntity
import java.util.UUID

/** Milestone G11: Basic Lecture Recorder repository (up to 5 min m4a recordings). */
class LectureRecordingRepository(
    private val dao: LectureRecordingDao,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
    private val onLocalWrite: ((String) -> Unit)? = null
) {
    suspend fun saveRecording(
        audioPath: String,
        durationMs: Long,
        subject: String? = null,
        chapter: String? = null,
        transcript: String? = null
    ): LectureRecordingEntity {
        val entity = LectureRecordingEntity(
            id = "lec_${UUID.randomUUID().toString().take(8)}",
            subject = subject?.trim()?.takeIf { it.isNotEmpty() },
            chapter = chapter?.trim()?.takeIf { it.isNotEmpty() },
            audioPath = audioPath,
            durationMs = durationMs.coerceIn(0L, MAX_LECTURE_DURATION_MS),
            transcript = transcript?.trim()?.takeIf { it.isNotEmpty() },
            createdAt = nowMs()
        )
        dao.upsert(entity)
        onLocalWrite?.invoke("lecture_recording")
        return entity
    }

    suspend fun listAll(): List<LectureRecordingEntity> = dao.listAll()

    suspend fun delete(id: String) {
        dao.deleteById(id)
        onLocalWrite?.invoke("lecture_recording")
    }

    companion object {
        const val MAX_LECTURE_DURATION_MS = 5 * 60 * 1000L
    }
}
