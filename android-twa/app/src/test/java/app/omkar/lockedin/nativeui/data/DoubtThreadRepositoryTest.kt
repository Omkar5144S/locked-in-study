package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.DoubtMessageEntity
import app.omkar.lockedin.data.db.DoubtThreadDao
import app.omkar.lockedin.data.db.DoubtThreadEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DoubtThreadRepositoryTest {

    private class FakeDoubtDao : DoubtThreadDao {
        val threads = linkedMapOf<String, DoubtThreadEntity>()
        val messages = mutableListOf<DoubtMessageEntity>()

        override suspend fun upsertThread(thread: DoubtThreadEntity) {
            threads[thread.id] = thread
        }

        override suspend fun listThreads(): List<DoubtThreadEntity> =
            threads.values.sortedByDescending { it.lastMessageAt }

        override suspend fun getThread(id: String): DoubtThreadEntity? = threads[id]

        override suspend fun insertMessage(message: DoubtMessageEntity) {
            messages.add(message)
        }

        override suspend fun getMessages(threadId: String): List<DoubtMessageEntity> =
            messages.filter { it.threadId == threadId }.sortedBy { it.timestampMs }

        override suspend fun upsertThreads(threads: List<DoubtThreadEntity>) {
            threads.forEach { this.threads[it.id] = it }
        }

        override suspend fun insertMessages(messages: List<DoubtMessageEntity>) {
            this.messages.addAll(messages)
        }

        override suspend fun listAllMessages(): List<DoubtMessageEntity> =
            messages.sortedBy { it.timestampMs }

        override suspend fun clearThreads() {
            threads.clear()
        }

        override suspend fun clearMessages() {
            messages.clear()
        }

        override suspend fun softDeleteThreadById(id: String, deletedAtHlc: String) {
            threads[id]?.let { threads[id] = it.copy(deletedAtHlc = deletedAtHlc) }
        }

        override suspend fun purgeThreadTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int {
            val keys = threads.values.filter { it.deletedAtHlc != null && it.deletedAtHlc!! < cutoffHlc && it.deletedAtHlc!! <= confirmedSyncHlc }.map { it.id }
            keys.forEach { threads.remove(it) }
            return keys.size
        }

        override suspend fun softDeleteMessageById(id: String, deletedAtHlc: String) {
            val idx = messages.indexOfFirst { it.id == id }
            if (idx >= 0) messages[idx] = messages[idx].copy(deletedAtHlc = deletedAtHlc)
        }

        override suspend fun purgeMessageTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int {
            val before = messages.size
            messages.removeAll { it.deletedAtHlc != null && it.deletedAtHlc!! < cutoffHlc && it.deletedAtHlc!! <= confirmedSyncHlc }
            return before - messages.size
        }
    }

    @Test
    fun crudAndFollowUpContextWork() = runBlocking {
        var clock = 1_000_000L
        val repo = DoubtThreadRepository(FakeDoubtDao()) { clock }
        val t = repo.createThread("Physics", "Optics", "Snell's law sign")
        clock += 1000L
        repo.addMessage(t.id, "user", "Why sin i / sin r?")
        clock += 1000L
        repo.addMessage(t.id, "assistant", "Follows Fermat's principle.")

        val loaded = repo.getThread(t.id)!!
        assertEquals(2, loaded.messages.size)
        val prompt = repo.buildFollowUpPrompt(loaded.messages, "What about TIR?")
        assertTrue(prompt.contains("Fermat's principle"))
        assertTrue(prompt.contains("What about TIR?"))
        assertEquals("3 weeks ago you asked about this", repo.formatRevisitCallout(0L, 21L * 24 * 60 * 60 * 1000))
    }
}
