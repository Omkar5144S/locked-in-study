package app.omkar.lockedin.data.repository

import app.omkar.lockedin.data.db.CardEntity
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.ChapterAliasDao
import app.omkar.lockedin.data.db.ChapterAliasEntity
import app.omkar.lockedin.data.db.CardEntityDao
import app.omkar.lockedin.data.db.ChapterStatsDao
import app.omkar.lockedin.data.db.ChapterStatsEntity
import app.omkar.lockedin.data.db.FormulaBankDao
import app.omkar.lockedin.data.db.FormulaBankEntryEntity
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
import app.omkar.lockedin.nativeui.data.PyqChapterAccuracy
import androidx.room.withTransaction

class SessionRepository(
    private val dao: SessionEntityDao,
    private val onLocalWrite: ((String) -> Unit)? = null
) {
    suspend fun insert(entity: SessionEntity) {
        dao.insert(entity)
        onLocalWrite?.invoke("session")
    }
    suspend fun insertAll(entities: List<SessionEntity>) {
        dao.insertAll(entities)
        onLocalWrite?.invoke("session")
    }
    suspend fun getByDateKey(dateKey: String): List<SessionEntity> = dao.getByDateKey(dateKey)
    suspend fun getAll(): List<SessionEntity> = dao.getAll()
    suspend fun count(): Int = dao.count()
}

class MistakeRepository(
    private val dao: MistakeEntityDao,
    private val onLocalWrite: ((String) -> Unit)? = null
) {
    suspend fun insert(entity: MistakeEntity) {
        dao.insert(entity)
        onLocalWrite?.invoke("mistake")
    }
    suspend fun insertAll(entities: List<MistakeEntity>) {
        dao.insertAll(entities)
        onLocalWrite?.invoke("mistake")
    }
    suspend fun getByDateKey(dateKey: String): List<MistakeEntity> = dao.getByDateKey(dateKey)
    suspend fun getAll(): List<MistakeEntity> = dao.getAll()
    suspend fun count(): Int = dao.count()
}

class PyqAttemptRepository(
    private val dao: PyqAttemptEntityDao,
    private val chapterStatsDao: ChapterStatsDao,
    private val database: AppDatabase? = null,
    private val onLocalWrite: ((String) -> Unit)? = null
) {
    private val cacheLock = Any()
    @Volatile
    private var chapterAccuracyCache: HashMap<Pair<String, String>, PyqChapterAccuracy>? = null

    fun invalidateChapterAccuracyCache() {
        synchronized(cacheLock) {
            chapterAccuracyCache = null
        }
    }

    suspend fun insert(entity: PyqAttemptEntity) {
        dao.insert(entity)
        invalidateChapterAccuracyCache()
        app.omkar.lockedin.nativeui.data.ColdStartCache.invalidate()
        onLocalWrite?.invoke("pyq_attempt")
    }

    suspend fun insertAll(entities: List<PyqAttemptEntity>) {
        dao.insertAll(entities)
        invalidateChapterAccuracyCache()
        app.omkar.lockedin.nativeui.data.ColdStartCache.invalidate()
        onLocalWrite?.invoke("pyq_attempt")
    }
    suspend fun getByQuestionId(questionId: String): List<PyqAttemptEntity> = dao.getByQuestionId(questionId)
    suspend fun getAll(): List<PyqAttemptEntity> = dao.getAll()
    suspend fun count(): Int = dao.count()

    /**
     * Records one answered PYQ: appends a per-attempt row and updates the
     * per-chapter aggregate (dual Room write). SP stats_json stays the legacy
     * write path via PyqBankStore.recordAttempt.
     */
    suspend fun recordAttempt(
        questionId: String,
        subject: String,
        chapter: String,
        correct: Boolean,
        timeMs: Long,
        timestampMs: Long = System.currentTimeMillis(),
        errorClass: String? = null,
        sourceScreen: String
    ) {
        val attempt = PyqAttemptEntity(
                id = java.util.UUID.randomUUID().toString(),
                questionId = questionId,
                subject = subject,
                chapter = chapter,
                correct = correct,
                timeMs = timeMs,
                timestampMs = timestampMs,
                errorClass = errorClass,
                sourceScreen = sourceScreen
            )
        val db = database
        if (db != null) {
            db.withTransaction {
                dao.insert(attempt)
                chapterStatsDao.increment(subject, chapter, correct, timestampMs)
            }
        } else {
            // Compatibility for legacy test/helper construction; production DI always supplies DB.
            dao.insert(attempt)
            chapterStatsDao.increment(subject, chapter, correct, timestampMs)
        }
        invalidateChapterAccuracyCache()
        app.omkar.lockedin.nativeui.data.ColdStartCache.invalidate()
        onLocalWrite?.invoke("pyq_attempt")
    }

    suspend fun getChapterStats(): List<ChapterStatsEntity> = chapterStatsDao.getAll()

    /**
     * Milestone C9: 1-tap "Why wrong?" chip updates latest wrong attempt's errorClass.
     * Uses getByQuestionId + REPLACE insert so DAO fakes in existing tests stay compatible.
     */
    suspend fun updateLatestWrongErrorClass(questionId: String, errorClass: String): Int {
        val latestWrong = dao.getByQuestionId(questionId).firstOrNull { !it.correct } ?: return 0
        dao.insert(latestWrong.copy(errorClass = errorClass))
        invalidateChapterAccuracyCache()
        app.omkar.lockedin.nativeui.data.ColdStartCache.invalidate()
        return 1
    }

    /**
     * Thread-safe in-memory cache of per-(subject, chapter) accuracy computed from Room.
     * Avoids re-querying `chapter_stats` on every TodaySnapshot build.
     * Invalidated automatically after [recordAttempt], [insert], or [insertAll].
     */
    suspend fun getCachedChapterAccuracyMap(): Map<Pair<String, String>, PyqChapterAccuracy> {
        synchronized(cacheLock) {
            val cached = chapterAccuracyCache
            if (cached != null) return cached
        }
        val fresh = HashMap<Pair<String, String>, PyqChapterAccuracy>()
        for (row in chapterStatsDao.getAll()) {
            if (row.totalCount <= 0) continue
            val pct = ((row.correctCount * 100.0) / row.totalCount).toInt()
            fresh[row.subject to row.chapter] = PyqChapterAccuracy(
                chapter = row.chapter,
                subject = row.subject,
                attempted = row.totalCount,
                correct = row.correctCount,
                accuracyPercent = pct
            )
        }
        synchronized(cacheLock) {
            chapterAccuracyCache = fresh
            return fresh
        }
    }

    suspend fun getChapterAccuracy(): List<PyqChapterAccuracy> =
        getCachedChapterAccuracyMap().values
            .sortedWith(
                compareBy<PyqChapterAccuracy> { it.accuracyPercent }
                    .thenByDescending { it.attempted }
            )

    suspend fun getWeakestChapters(limit: Int = 5): List<PyqChapterAccuracy> =
        getChapterAccuracy().filter { it.attempted > 0 }.take(limit)
}

class SyllabusRepository(
    private val subjectDao: SyllabusSubjectDao,
    private val chapterDao: SyllabusChapterDao,
    private val topicDao: SyllabusTopicDao,
    private val aliasDao: ChapterAliasDao,
    private val chapterStatsDao: ChapterStatsDao,
    private val onLocalWrite: ((String) -> Unit)? = null
) {
    data class CompletionSummary(
        val totalChapters: Int,
        val coveredChapters: Int,
        val masteryPercent: Float,
        val uncoveredChapterIds: List<String>
    )
    suspend fun insertSubjects(entities: List<SyllabusSubjectEntity>) {
        subjectDao.insertAll(entities)
        onLocalWrite?.invoke("syllabus_subjects")
    }
    suspend fun insertChapters(entities: List<SyllabusChapterEntity>) {
        chapterDao.insertAll(entities)
        onLocalWrite?.invoke("syllabus_chapters")
    }
    suspend fun insertTopics(entities: List<SyllabusTopicEntity>) {
        topicDao.insertAll(entities)
        onLocalWrite?.invoke("syllabus_topics")
    }
    suspend fun getSubjects(): List<SyllabusSubjectEntity> = subjectDao.getAll()
    suspend fun getSubjectsByExam(examId: String): List<SyllabusSubjectEntity> = subjectDao.getByExamId(examId)
    suspend fun getChapters(subjectId: String): List<SyllabusChapterEntity> = chapterDao.getBySubjectId(subjectId)
    suspend fun getTopics(chapterId: String): List<SyllabusTopicEntity> = topicDao.getByChapterId(chapterId)
    suspend fun subjectCount(): Int = subjectDao.count()
    suspend fun chapterCount(): Int = chapterDao.count()
    suspend fun topicCount(): Int = topicDao.count()

    suspend fun getAliases(): List<ChapterAliasEntity> = aliasDao.getAll().also {
        app.omkar.lockedin.nativeui.data.ChapterNormalizer.replaceAliases(it)
    }

    suspend fun getCompletion(
        subjectId: String? = null,
        chapterFilter: ((SyllabusChapterEntity) -> Boolean)? = null
    ): CompletionSummary {
        val chapters = chapterDao.getAll()
            .filter { subjectId == null || it.subjectId == subjectId }
            .filter { chapterFilter?.invoke(it) ?: true }
        val aliases = aliasDao.getAll()
        val stats = chapterStatsDao.getAll().filter { it.totalCount > 0 }
        val coveredIds = aliases.filter { alias ->
            stats.any { it.subject.equals(alias.subject, true) && it.chapter.equals(alias.freeChapter, true) }
        }.map { it.canonicalChapterId }.toSet()
        val covered = chapters.count { it.id in coveredIds }
        return CompletionSummary(
            totalChapters = chapters.size,
            coveredChapters = covered,
            masteryPercent = if (chapters.isEmpty()) 0f else covered * 100f / chapters.size,
            uncoveredChapterIds = chapters.filterNot { it.id in coveredIds }.map { it.id }
        )
    }
}

class CardRepository(
    private val dao: CardEntityDao,
    private val onLocalWrite: ((String) -> Unit)? = null
) {
    suspend fun insert(entity: CardEntity) {
        dao.insert(entity)
        onLocalWrite?.invoke("card")
    }
    suspend fun insertAll(entities: List<CardEntity>) {
        dao.insertAll(entities)
        onLocalWrite?.invoke("card")
    }
    suspend fun getById(id: String): CardEntity? = dao.getById(id)
    suspend fun getAll(): List<CardEntity> = dao.getAll()
    suspend fun count(): Int = dao.count()
}

class MockTestRepository(
    private val dao: MockTestDao,
    private val onLocalWrite: ((String) -> Unit)? = null
) {
    suspend fun insert(entity: MockTestEntity) {
        dao.insert(entity)
        onLocalWrite?.invoke("mock_test")
    }
    suspend fun insertAll(entities: List<MockTestEntity>) {
        dao.insertAll(entities)
        onLocalWrite?.invoke("mock_test")
    }
    suspend fun getById(id: String): MockTestEntity? = dao.getById(id)
    suspend fun getAll(): List<MockTestEntity> = dao.getAll()
    suspend fun count(): Int = dao.count()
}

class MockResultRepository(
    private val dao: MockResultDao,
    private val onLocalWrite: ((String) -> Unit)? = null
) {
    suspend fun insert(entity: MockResultEntity) {
        dao.insert(entity)
        onLocalWrite?.invoke("mock_result")
    }
    suspend fun insertAll(entities: List<MockResultEntity>) {
        dao.insertAll(entities)
        onLocalWrite?.invoke("mock_result")
    }
    suspend fun getByMockTestId(mockTestId: String): MockResultEntity? = dao.getByMockTestId(mockTestId)
    suspend fun getAll(): List<MockResultEntity> = dao.getAll()
    suspend fun count(): Int = dao.count()
}

/** Milestone D3: per-subject formula bank. `id` derives from sourceId, insert IGNORE dedups. */
class FormulaBankRepository(
    private val dao: FormulaBankDao,
    private val onLocalWrite: ((String) -> Unit)? = null
) {
    suspend fun addIfMissing(entity: FormulaBankEntryEntity) {
        dao.insertIgnore(entity)
        onLocalWrite?.invoke("formula_bank")
    }
    suspend fun getBySubject(subject: String): List<FormulaBankEntryEntity> = dao.getBySubject(subject)
    suspend fun getAll(): List<FormulaBankEntryEntity> = dao.getAll()
    suspend fun count(): Int = dao.count()
}
