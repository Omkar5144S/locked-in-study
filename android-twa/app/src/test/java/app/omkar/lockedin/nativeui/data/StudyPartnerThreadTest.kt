package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.DoubtMessageEntity
import app.omkar.lockedin.data.db.DoubtThreadDao
import app.omkar.lockedin.data.db.DoubtThreadEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyPartnerThreadTest {
    private class FakeDao : DoubtThreadDao {
        val threads = linkedMapOf<String, DoubtThreadEntity>()
        val msgs = mutableListOf<DoubtMessageEntity>()
        override suspend fun upsertThread(thread: DoubtThreadEntity) { threads[thread.id] = thread }
        override suspend fun listThreads(): List<DoubtThreadEntity> = threads.values.sortedByDescending { it.lastMessageAt }
        override suspend fun getThread(id: String): DoubtThreadEntity? = threads[id]
        override suspend fun insertMessage(message: DoubtMessageEntity) { msgs += message }
        override suspend fun getMessages(threadId: String): List<DoubtMessageEntity> = msgs.filter { it.threadId == threadId }
        override suspend fun upsertThreads(threads: List<DoubtThreadEntity>) { threads.forEach { this.threads[it.id] = it } }
        override suspend fun insertMessages(messages: List<DoubtMessageEntity>) { msgs.addAll(messages) }
        override suspend fun listAllMessages(): List<DoubtMessageEntity> = msgs.sortedBy { it.timestampMs }
        override suspend fun clearThreads() { threads.clear() }
        override suspend fun clearMessages() { msgs.clear() }
    }

    @Test
    fun createsPersistentStudyPartnerAndInjectsContext() = runBlocking {
        val repo = DoubtThreadRepository(FakeDao()) { 5000L }
        val first = repo.ensureStudyPartnerThread()
        val second = repo.ensureStudyPartnerThread()
        assertEquals(DoubtThreadRepository.STUDY_PARTNER_ID, first.id)
        assertEquals(first.id, second.id)
        val prompt = repo.buildStudyPartnerSystemPrompt("""{"streak":7,"weak":"Optics"}""")
        assertTrue(prompt.contains("Optics"))
        assertTrue(prompt.contains("study coach"))
    }
}
