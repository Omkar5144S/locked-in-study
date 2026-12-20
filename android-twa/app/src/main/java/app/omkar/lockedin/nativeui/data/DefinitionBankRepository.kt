package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.DefinitionBankDao
import app.omkar.lockedin.data.db.DefinitionEntity
import java.util.UUID

/** Milestone G3: Definition Bank repository + extraction rules. */
class DefinitionBankRepository(
    private val dao: DefinitionBankDao,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
    private val onLocalWrite: ((String) -> Unit)? = null
) {
    suspend fun addIfMissing(
        term: String,
        definition: String,
        subject: String,
        chapter: String? = null,
        sourceType: String = "note",
        sourceId: String? = null
    ): Boolean {
        val cleanTerm = term.trim()
        val cleanDef = definition.trim()
        val cleanSubj = subject.trim().ifBlank { "General" }
        if (cleanTerm.isEmpty() || cleanDef.isEmpty()) return false
        if (dao.findByTermAndSubject(cleanTerm, cleanSubj) != null) return false
        dao.upsert(
            DefinitionEntity(
                id = "def_${UUID.randomUUID().toString().take(8)}",
                term = cleanTerm,
                definition = cleanDef,
                subject = cleanSubj,
                chapter = chapter?.trim()?.takeIf { it.isNotEmpty() },
                sourceType = sourceType,
                sourceId = sourceId,
                createdAt = nowMs()
            )
        )
        onLocalWrite?.invoke("definition_bank")
        return true
    }

    suspend fun search(query: String): List<DefinitionEntity> {
        val q = query.trim()
        return if (q.isEmpty()) dao.listAll() else dao.search(q)
    }

    suspend fun getBySubject(subject: String): List<DefinitionEntity> = dao.getBySubject(subject)

    suspend fun listAll(): List<DefinitionEntity> = dao.listAll()

    companion object {
        private val NOTE_DEF_REGEX = Regex("""^([A-Za-z][A-Za-z0-9\s\-/()]{1,40})\s*[:=]\s*(.{4,200})$""")

        /** Extracts "Term = definition" or "Term: definition" pairs from note text. */
        fun extractFromNote(noteText: String): List<Pair<String, String>> =
            noteText.lines().mapNotNull { line ->
                val match = NOTE_DEF_REGEX.matchEntire(line.trim()) ?: return@mapNotNull null
                val term = match.groupValues[1].trim()
                val def = match.groupValues[2].trim()
                if (term.isNotEmpty() && def.isNotEmpty()) term to def else null
            }

        /** Extracts short flashcard definitions where back is <= 20 words. */
        fun extractFromCard(front: String, back: String): Pair<String, String>? {
            val f = front.trim()
            val b = back.trim()
            if (f.isEmpty() || b.isEmpty()) return null
            return if (b.split(Regex("""\s+""")).size <= 20) f to b else null
        }
    }
}
