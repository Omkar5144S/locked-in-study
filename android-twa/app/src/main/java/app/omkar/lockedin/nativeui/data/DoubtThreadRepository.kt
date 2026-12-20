package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.DoubtMessageEntity
import app.omkar.lockedin.data.db.DoubtThreadDao
import app.omkar.lockedin.data.db.DoubtThreadEntity
import java.util.UUID

/**
 * Milestone F9: Persistent AI Doubt Threads repository with follow-up prompt context.
 */
class DoubtThreadRepository(
    private val dao: DoubtThreadDao,
    private val nowMs: () -> Long = { System.currentTimeMillis() }
) {
    data class ThreadWithMessages(
        val thread: DoubtThreadEntity,
        val messages: List<DoubtMessageEntity>
    )

    suspend fun createThread(subject: String, chapter: String, title: String): DoubtThreadEntity {
        val ts = nowMs()
        val entity = DoubtThreadEntity(
            id = "dt_${UUID.randomUUID().toString().take(8)}",
            subject = subject.trim().ifBlank { "General" },
            chapter = chapter.trim().ifBlank { "General" },
            title = title.trim().ifBlank { "Untitled doubt" }.take(80),
            createdAt = ts,
            lastMessageAt = ts
        )
        dao.upsertThread(entity)
        return entity
    }

    suspend fun addMessage(threadId: String, role: String, content: String): DoubtMessageEntity {
        val ts = nowMs()
        val msg = DoubtMessageEntity(
            id = "dm_${UUID.randomUUID().toString().take(8)}",
            threadId = threadId,
            role = if (role == "assistant") "assistant" else "user",
            content = content.trim(),
            timestampMs = ts
        )
        dao.insertMessage(msg)
        dao.getThread(threadId)?.let { thread ->
            dao.upsertThread(thread.copy(lastMessageAt = ts))
        }
        return msg
    }

    suspend fun listThreads(): List<DoubtThreadEntity> = dao.listThreads()

    suspend fun getThread(threadId: String): ThreadWithMessages? {
        val thread = dao.getThread(threadId) ?: return null
        return ThreadWithMessages(thread, dao.getMessages(threadId))
    }

    fun buildFollowUpPrompt(history: List<DoubtMessageEntity>, nextQuestion: String): String {
        val context = history.takeLast(6).joinToString("\n") { "${it.role}: ${it.content}" }
        return if (context.isBlank()) nextQuestion else "$context\nuser: $nextQuestion"
    }

    fun formatRevisitCallout(lastMessageAtMs: Long, now: Long = nowMs()): String? {
        val days = ((now - lastMessageAtMs).coerceAtLeast(0L) / (24L * 60L * 60L * 1000L)).toInt()
        return when {
            days >= 14 -> "${days / 7} weeks ago you asked about this"
            days >= 7 -> "1 week ago you asked about this"
            else -> null
        }
    }
}
