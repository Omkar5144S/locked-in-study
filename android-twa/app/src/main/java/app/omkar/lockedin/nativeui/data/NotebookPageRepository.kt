package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.NotebookPageDao
import app.omkar.lockedin.data.db.NotebookPageEntity
import java.util.UUID

/** Milestone G1: Rough-Work History repository. */
class NotebookPageRepository(
    private val dao: NotebookPageDao,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
    private val onLocalWrite: ((String) -> Unit)? = null
) {
    suspend fun savePage(
        subject: String,
        chapter: String?,
        pageText: String,
        sourceNoteId: String? = null,
        id: String = "nbp_${UUID.randomUUID().toString().take(8)}"
    ): NotebookPageEntity {
        val entity = NotebookPageEntity(
            id = id,
            subject = subject.trim().ifBlank { "General" },
            chapter = chapter?.trim()?.takeIf { it.isNotEmpty() },
            pageText = pageText.trim(),
            savedAtMs = nowMs(),
            sourceNoteId = sourceNoteId
        )
        dao.upsert(entity)
        onLocalWrite?.invoke("notebook_page")
        return entity
    }

    suspend fun listAll(): List<NotebookPageEntity> = dao.listAll()

    suspend fun search(query: String): List<NotebookPageEntity> {
        val q = query.trim()
        return if (q.isEmpty()) dao.listAll() else dao.search(q)
    }

    suspend fun delete(id: String) {
        dao.deleteById(id)
        onLocalWrite?.invoke("notebook_page")
    }
}
