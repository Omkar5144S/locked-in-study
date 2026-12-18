package app.omkar.lockedin.data.repository

import app.omkar.lockedin.data.db.CardEntity
import app.omkar.lockedin.data.db.CardEntityDao
import app.omkar.lockedin.data.db.MistakeEntity
import app.omkar.lockedin.data.db.MistakeEntityDao
import app.omkar.lockedin.data.db.MockResultDao
import app.omkar.lockedin.data.db.MockResultEntity
import app.omkar.lockedin.data.db.MockTestDao
import app.omkar.lockedin.data.db.MockTestEntity
import app.omkar.lockedin.data.db.PyqAttemptEntity
import app.omkar.lockedin.data.db.PyqAttemptEntityDao
import app.omkar.lockedin.data.db.SessionEntity
import app.omkar.lockedin.data.db.SessionEntityDao
import app.omkar.lockedin.data.db.SyllabusChapterDao
import app.omkar.lockedin.data.db.SyllabusChapterEntity
import app.omkar.lockedin.data.db.SyllabusSubjectDao
import app.omkar.lockedin.data.db.SyllabusSubjectEntity
import app.omkar.lockedin.data.db.SyllabusTopicDao
import app.omkar.lockedin.data.db.SyllabusTopicEntity

class SessionRepository(private val dao: SessionEntityDao) {
    suspend fun insert(entity: SessionEntity) = dao.insert(entity)
    suspend fun insertAll(entities: List<SessionEntity>) = dao.insertAll(entities)
    suspend fun getByDateKey(dateKey: String): List<SessionEntity> = dao.getByDateKey(dateKey)
    suspend fun getAll(): List<SessionEntity> = dao.getAll()
    suspend fun count(): Int = dao.count()
}

class MistakeRepository(private val dao: MistakeEntityDao) {
    suspend fun insert(entity: MistakeEntity) = dao.insert(entity)
    suspend fun insertAll(entities: List<MistakeEntity>) = dao.insertAll(entities)
    suspend fun getByDateKey(dateKey: String): List<MistakeEntity> = dao.getByDateKey(dateKey)
    suspend fun getAll(): List<MistakeEntity> = dao.getAll()
    suspend fun count(): Int = dao.count()
}

class PyqAttemptRepository(private val dao: PyqAttemptEntityDao) {
    suspend fun insert(entity: PyqAttemptEntity) = dao.insert(entity)
    suspend fun insertAll(entities: List<PyqAttemptEntity>) = dao.insertAll(entities)
    suspend fun getByQuestionId(questionId: String): List<PyqAttemptEntity> = dao.getByQuestionId(questionId)
    suspend fun getAll(): List<PyqAttemptEntity> = dao.getAll()
    suspend fun count(): Int = dao.count()
}

class SyllabusRepository(
    private val subjectDao: SyllabusSubjectDao,
    private val chapterDao: SyllabusChapterDao,
    private val topicDao: SyllabusTopicDao
) {
    suspend fun insertSubjects(entities: List<SyllabusSubjectEntity>) = subjectDao.insertAll(entities)
    suspend fun insertChapters(entities: List<SyllabusChapterEntity>) = chapterDao.insertAll(entities)
    suspend fun insertTopics(entities: List<SyllabusTopicEntity>) = topicDao.insertAll(entities)
    suspend fun getSubjects(): List<SyllabusSubjectEntity> = subjectDao.getAll()
    suspend fun getSubjectsByExam(examId: String): List<SyllabusSubjectEntity> = subjectDao.getByExamId(examId)
    suspend fun getChapters(subjectId: String): List<SyllabusChapterEntity> = chapterDao.getBySubjectId(subjectId)
    suspend fun getTopics(chapterId: String): List<SyllabusTopicEntity> = topicDao.getByChapterId(chapterId)
    suspend fun subjectCount(): Int = subjectDao.count()
    suspend fun chapterCount(): Int = chapterDao.count()
    suspend fun topicCount(): Int = topicDao.count()
}

class CardRepository(private val dao: CardEntityDao) {
    suspend fun insert(entity: CardEntity) = dao.insert(entity)
    suspend fun insertAll(entities: List<CardEntity>) = dao.insertAll(entities)
    suspend fun getById(id: String): CardEntity? = dao.getById(id)
    suspend fun getAll(): List<CardEntity> = dao.getAll()
    suspend fun count(): Int = dao.count()
}

class MockTestRepository(private val dao: MockTestDao) {
    suspend fun insert(entity: MockTestEntity) = dao.insert(entity)
    suspend fun insertAll(entities: List<MockTestEntity>) = dao.insertAll(entities)
    suspend fun getById(id: String): MockTestEntity? = dao.getById(id)
    suspend fun getAll(): List<MockTestEntity> = dao.getAll()
    suspend fun count(): Int = dao.count()
}

class MockResultRepository(private val dao: MockResultDao) {
    suspend fun insert(entity: MockResultEntity) = dao.insert(entity)
    suspend fun insertAll(entities: List<MockResultEntity>) = dao.insertAll(entities)
    suspend fun getByMockTestId(mockTestId: String): MockResultEntity? = dao.getByMockTestId(mockTestId)
    suspend fun getAll(): List<MockResultEntity> = dao.getAll()
    suspend fun count(): Int = dao.count()
}
