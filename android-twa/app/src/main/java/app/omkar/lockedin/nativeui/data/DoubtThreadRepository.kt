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
    private val nowMs: () -> Long = { System.currentTimeMillis() },
    private val onLocalWrite: ((String) -> Unit)? = null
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
        onLocalWrite?.invoke("doubt_thread")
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
        onLocalWrite?.invoke("doubt_message")
        return msg
    }

    suspend fun listThreads(): List<DoubtThreadEntity> = dao.listThreads()

    suspend fun getThread(threadId: String): ThreadWithMessages? {
        val thread = dao.getThread(threadId) ?: return null
        return ThreadWithMessages(thread, dao.getMessages(threadId))
    }

    /** Milestone G8: Persistent AI Study Partner thread that is never deleted. */
    suspend fun ensureStudyPartnerThread(): DoubtThreadEntity {
        dao.getThread(STUDY_PARTNER_ID)?.let { return it }
        val ts = nowMs()
        val partner = DoubtThreadEntity(
            id = STUDY_PARTNER_ID,
            subject = "Coach",
            chapter = "All",
            title = "Study Partner",
            createdAt = ts,
            lastMessageAt = ts
        )
        dao.upsertThread(partner)
        onLocalWrite?.invoke("doubt_thread")
        return partner
    }

    fun buildStudyPartnerSystemPrompt(studentContextJson: String): String =
        "You are a study coach. Context: ${studentContextJson.take(2500)}. " +
            "Answer the user's question using only this context. " +
            "If asking 'what to study', suggest based on weak chapters + streak + daysToExam."

    companion object {
        const val STUDY_PARTNER_ID = "study_partner"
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
