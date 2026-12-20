package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.SessionTemplateDao
import app.omkar.lockedin.data.db.SessionTemplateEntity
import java.util.UUID

/**
 * Milestone E1: reusable focus session templates stored in Room (`session_templates`).
 */
class SessionTemplateRepository(private val dao: SessionTemplateDao) {

    data class LaunchConfig(
        val subject: String,
        val workMin: Int,
        val breakMin: Int,
        val cycles: Int
    )

    suspend fun save(
        subject: String,
        workMin: Int,
        breakMin: Int = 5,
        cycles: Int = 1,
        name: String? = null,
        id: String = UUID.randomUUID().toString(),
        nowMs: Long = System.currentTimeMillis()
    ): SessionTemplateEntity {
        val cleanSubject = subject.trim().ifBlank { "Physics" }
        val safeWork = workMin.coerceIn(5, 240)
        val safeBreak = breakMin.coerceIn(1, 60)
        val safeCycles = cycles.coerceIn(1, 12)
        val cleanName = name?.trim()?.takeIf { it.isNotEmpty() }
            ?: defaultName(cleanSubject, safeWork)
        val entity = SessionTemplateEntity(
            id = id,
            name = cleanName,
            subject = cleanSubject,
            workMin = safeWork,
            breakMin = safeBreak,
            cycles = safeCycles,
            createdAt = nowMs
        )
        dao.upsert(entity)
        return entity
    }

    suspend fun getAll(): List<SessionTemplateEntity> = dao.getAll()

    suspend fun delete(id: String) = dao.deleteById(id)

    fun launch(template: SessionTemplateEntity): LaunchConfig = LaunchConfig(
        subject = template.subject,
        workMin = template.workMin,
        breakMin = template.breakMin,
        cycles = template.cycles
    )

    companion object {
        fun defaultName(subject: String, workMin: Int): String =
            "${subject.trim().ifBlank { "Physics" }} ${workMin.coerceIn(5, 240)}m"
    }
}
