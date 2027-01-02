package app.omkar.lockedin.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionEntityDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<SessionEntity>)

    @Query("SELECT * FROM sessions WHERE dateKey = :dateKey ORDER BY timestampMs DESC")
    suspend fun getByDateKey(dateKey: String): List<SessionEntity>

    /** Bounded recent query for UI timelines; use [getAll] only for migrations/exports. */
    @Query("SELECT * FROM sessions ORDER BY timestampMs DESC LIMIT :limit")
    suspend fun getRecent(limit: Int = 500): List<SessionEntity>

    @Query("SELECT * FROM sessions ORDER BY timestampMs DESC")
    suspend fun getAll(): List<SessionEntity>

    @Query("SELECT COUNT(*) FROM sessions")
    suspend fun count(): Int

    @Query("UPDATE sessions SET deletedAtHlc = :deletedAtHlc WHERE id = :id")
    suspend fun softDeleteById(id: String, deletedAtHlc: String)

    @Query("DELETE FROM sessions WHERE deletedAtHlc IS NOT NULL AND deletedAtHlc < :cutoffHlc AND deletedAtHlc <= :confirmedSyncHlc")
    suspend fun purgeTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int

    @Query("DELETE FROM sessions")
    suspend fun clear()
}

@Dao
interface MistakeEntityDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: MistakeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<MistakeEntity>)

    @Query("SELECT * FROM mistakes WHERE dateKey = :dateKey ORDER BY timestampMs DESC")
    suspend fun getByDateKey(dateKey: String): List<MistakeEntity>

    /** Bounded recent query for UI lists; use [getAll] only for migrations/exports. */
    @Query("SELECT * FROM mistakes ORDER BY timestampMs DESC LIMIT :limit")
    suspend fun getRecent(limit: Int = 500): List<MistakeEntity>

    @Query("SELECT * FROM mistakes ORDER BY timestampMs DESC")
    suspend fun getAll(): List<MistakeEntity>

    @Query("SELECT COUNT(*) FROM mistakes")
    suspend fun count(): Int

    @Query("UPDATE mistakes SET deletedAtHlc = :deletedAtHlc WHERE id = :id")
    suspend fun softDeleteById(id: String, deletedAtHlc: String)

    @Query("DELETE FROM mistakes WHERE deletedAtHlc IS NOT NULL AND deletedAtHlc < :cutoffHlc AND deletedAtHlc <= :confirmedSyncHlc")
    suspend fun purgeTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int

    @Query("DELETE FROM mistakes")
    suspend fun clear()
}

@Dao
interface PyqAttemptEntityDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PyqAttemptEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<PyqAttemptEntity>)

    @Query("SELECT * FROM pyq_attempts WHERE questionId = :questionId ORDER BY timestampMs DESC")
    suspend fun getByQuestionId(questionId: String): List<PyqAttemptEntity>

    /** Bounded recent query for analytics/UI; use [getAll] only for migrations/exports. */
    @Query("SELECT * FROM pyq_attempts ORDER BY timestampMs DESC LIMIT :limit")
    suspend fun getRecent(limit: Int = 1000): List<PyqAttemptEntity>

    @Query("SELECT * FROM pyq_attempts ORDER BY timestampMs DESC")
    suspend fun getAll(): List<PyqAttemptEntity>

    @Query("SELECT COUNT(*) FROM pyq_attempts")
    suspend fun count(): Int

    @Query("UPDATE pyq_attempts SET deletedAtHlc = :deletedAtHlc WHERE id = :id")
    suspend fun softDeleteById(id: String, deletedAtHlc: String)

    @Query("DELETE FROM pyq_attempts WHERE deletedAtHlc IS NOT NULL AND deletedAtHlc < :cutoffHlc AND deletedAtHlc <= :confirmedSyncHlc")
    suspend fun purgeTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int

    @Query("DELETE FROM pyq_attempts")
    suspend fun clear()
}

@Dao
interface SyllabusSubjectDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<SyllabusSubjectEntity>)

    @Query("SELECT * FROM syllabus_subjects ORDER BY `order` ASC")
    suspend fun getAll(): List<SyllabusSubjectEntity>

    @Query("SELECT * FROM syllabus_subjects WHERE examId = :examId ORDER BY `order` ASC")
    suspend fun getByExamId(examId: String): List<SyllabusSubjectEntity>

    @Query("SELECT COUNT(*) FROM syllabus_subjects")
    suspend fun count(): Int

    @Query("DELETE FROM syllabus_subjects")
    suspend fun deleteAll()
}

@Dao
interface SyllabusChapterDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<SyllabusChapterEntity>)

    @Query("SELECT * FROM syllabus_chapters WHERE subjectId = :subjectId ORDER BY `order` ASC")
    suspend fun getBySubjectId(subjectId: String): List<SyllabusChapterEntity>

    @Query("SELECT * FROM syllabus_chapters ORDER BY `order` ASC")
    suspend fun getAll(): List<SyllabusChapterEntity>

    @Query("SELECT COUNT(*) FROM syllabus_chapters")
    suspend fun count(): Int

    @Query("DELETE FROM syllabus_chapters")
    suspend fun deleteAll()
}

@Dao
interface SyllabusTopicDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<SyllabusTopicEntity>)

    @Query("SELECT * FROM syllabus_topics WHERE chapterId = :chapterId ORDER BY `order` ASC")
    suspend fun getByChapterId(chapterId: String): List<SyllabusTopicEntity>

    @Query("SELECT * FROM syllabus_topics ORDER BY `order` ASC")
    suspend fun getAll(): List<SyllabusTopicEntity>

    @Query("SELECT COUNT(*) FROM syllabus_topics")
    suspend fun count(): Int

    @Query("DELETE FROM syllabus_topics")
    suspend fun deleteAll()
}

@Dao
interface ChapterAliasDao {
    @Query("SELECT * FROM ChapterAliasEntity WHERE subject = :subject AND freeChapter = :freeChapter LIMIT 1")
    suspend fun getByFreeChapter(subject: String, freeChapter: String): ChapterAliasEntity?

    @Query("SELECT * FROM ChapterAliasEntity ORDER BY subject, freeChapter")
    suspend fun getAll(): List<ChapterAliasEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ChapterAliasEntity>)

    @Query("DELETE FROM ChapterAliasEntity WHERE subject = :subject")
    suspend fun deleteAllBySubject(subject: String)

    @Query("DELETE FROM ChapterAliasEntity")
    suspend fun deleteAll()
}

@Dao
interface CardEntityDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CardEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<CardEntity>)

    @Query("SELECT * FROM cards WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CardEntity?

    /** Bounded due-card query for review queues; use [getAll] only for migrations/exports. */
    @Query("SELECT * FROM cards ORDER BY dueAt ASC LIMIT :limit")
    suspend fun getDueLimited(limit: Int = 200): List<CardEntity>

    @Query("SELECT * FROM cards ORDER BY dueAt ASC")
    suspend fun getAll(): List<CardEntity>

    @Query("SELECT COUNT(*) FROM cards")
    suspend fun count(): Int

    @Query("UPDATE cards SET deletedAtHlc = :deletedAtHlc WHERE id = :id")
    suspend fun softDeleteById(id: String, deletedAtHlc: String)

    @Query("DELETE FROM cards WHERE deletedAtHlc IS NOT NULL AND deletedAtHlc < :cutoffHlc AND deletedAtHlc <= :confirmedSyncHlc")
    suspend fun purgeTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int

    @Query("DELETE FROM cards")
    suspend fun clear()
}

@Dao
interface MockTestDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: MockTestEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<MockTestEntity>)

    @Query("SELECT * FROM mock_tests WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MockTestEntity?

    /** Bounded recent query for mock history UI; use [getAll] only for migrations/exports. */
    @Query("SELECT * FROM mock_tests ORDER BY startedAt DESC LIMIT :limit")
    suspend fun getRecent(limit: Int = 100): List<MockTestEntity>

    @Query("SELECT * FROM mock_tests ORDER BY startedAt DESC")
    suspend fun getAll(): List<MockTestEntity>

    @Query("SELECT COUNT(*) FROM mock_tests")
    suspend fun count(): Int

    @Query("UPDATE mock_tests SET deletedAtHlc = :deletedAtHlc WHERE id = :id")
    suspend fun softDeleteById(id: String, deletedAtHlc: String)

    @Query("DELETE FROM mock_tests WHERE deletedAtHlc IS NOT NULL AND deletedAtHlc < :cutoffHlc AND deletedAtHlc <= :confirmedSyncHlc")
    suspend fun purgeTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int

    @Query("DELETE FROM mock_tests")
    suspend fun clear()
}

@Dao
interface MockResultDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: MockResultEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<MockResultEntity>)

    @Query("SELECT * FROM mock_results WHERE mockTestId = :mockTestId LIMIT 1")
    suspend fun getByMockTestId(mockTestId: String): MockResultEntity?

    /** Bounded query for recent mock results; use [getAll] only for migrations/exports. */
    @Query("SELECT * FROM mock_results ORDER BY id DESC LIMIT :limit")
    suspend fun getRecent(limit: Int = 100): List<MockResultEntity>

    @Query("SELECT * FROM mock_results ORDER BY id ASC")
    suspend fun getAll(): List<MockResultEntity>

    @Query("SELECT COUNT(*) FROM mock_results")
    suspend fun count(): Int

    @Query("UPDATE mock_results SET deletedAtHlc = :deletedAtHlc WHERE id = :id")
    suspend fun softDeleteById(id: String, deletedAtHlc: String)

    @Query("DELETE FROM mock_results WHERE deletedAtHlc IS NOT NULL AND deletedAtHlc < :cutoffHlc AND deletedAtHlc <= :confirmedSyncHlc")
    suspend fun purgeTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int

    @Query("DELETE FROM mock_results")
    suspend fun clear()
}

@Dao
abstract class ChapterStatsDao {
    @Query("SELECT * FROM chapter_stats WHERE subject = :subject AND chapter = :chapter")
    abstract suspend fun get(subject: String, chapter: String): ChapterStatsEntity?

    @Query("SELECT * FROM chapter_stats ORDER BY subject ASC, chapter ASC")
    abstract suspend fun getAll(): List<ChapterStatsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsert(entity: ChapterStatsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertAll(entities: List<ChapterStatsEntity>)

    @Query("SELECT COUNT(*) FROM chapter_stats")
    abstract suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM chapter_stats WHERE totalCount >= 5 AND (correctCount * 100 / totalCount) >= 80")
    abstract suspend fun countMastered(): Int

    @Query("DELETE FROM chapter_stats")
    abstract suspend fun clear()

    @Transaction
    open suspend fun increment(
        subject: String,
        chapter: String,
        correct: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val existing = get(subject, chapter)
        upsert(
            ChapterStatsEntity(
                subject = subject,
                chapter = chapter,
                correctCount = (existing?.correctCount ?: 0) + if (correct) 1 else 0,
                totalCount = (existing?.totalCount ?: 0) + 1,
                lastUpdatedMs = nowMs
            )
        )
    }
}


/** Milestone C5: student context cache table. */
@Dao
interface StudentContextDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: StudentContextEntity)

    @Query("SELECT * FROM student_context WHERE id = 'singleton' LIMIT 1")
    suspend fun get(): StudentContextEntity?

    @Query("DELETE FROM student_context")
    suspend fun clear()
}

/** Milestone D3: formula bank. Primary key is derived from sourceId, so IGNORE dedups. */
@Dao
interface FormulaBankDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: FormulaBankEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<FormulaBankEntryEntity>)

    /** Bounded query for formula bank UI; use [getAll] only for migrations/exports. */
    @Query("SELECT * FROM formula_bank ORDER BY subject ASC, createdAt DESC LIMIT :limit")
    suspend fun getRecent(limit: Int = 500): List<FormulaBankEntryEntity>

    @Query("SELECT * FROM formula_bank ORDER BY subject ASC, createdAt DESC")
    suspend fun getAll(): List<FormulaBankEntryEntity>

    @Query("SELECT * FROM formula_bank WHERE subject = :subject ORDER BY createdAt DESC")
    suspend fun getBySubject(subject: String): List<FormulaBankEntryEntity>

    @Query("SELECT COUNT(*) FROM formula_bank")
    suspend fun count(): Int

    @Query("UPDATE formula_bank SET deletedAtHlc = :deletedAtHlc WHERE id = :id")
    suspend fun softDeleteById(id: String, deletedAtHlc: String)

    @Query("DELETE FROM formula_bank WHERE deletedAtHlc IS NOT NULL AND deletedAtHlc < :cutoffHlc AND deletedAtHlc <= :confirmedSyncHlc")
    suspend fun purgeTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int

    @Query("DELETE FROM formula_bank")
    suspend fun clear()
}

/** Milestone E1: reusable focus session templates CRUD. */
@Dao
interface SessionTemplateDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SessionTemplateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<SessionTemplateEntity>)

    /** Bounded query for template picker UI; use [getAll] only for migrations/exports. */
    @Query("SELECT * FROM session_templates ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getRecent(limit: Int = 100): List<SessionTemplateEntity>

    @Query("SELECT * FROM session_templates ORDER BY createdAt DESC")
    suspend fun getAll(): List<SessionTemplateEntity>

    @Query("SELECT * FROM session_templates WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SessionTemplateEntity?

    @Query("DELETE FROM session_templates WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM session_templates")
    suspend fun count(): Int

    @Query("UPDATE session_templates SET deletedAtHlc = :deletedAtHlc WHERE id = :id")
    suspend fun softDeleteById(id: String, deletedAtHlc: String)

    @Query("DELETE FROM session_templates WHERE deletedAtHlc IS NOT NULL AND deletedAtHlc < :cutoffHlc AND deletedAtHlc <= :confirmedSyncHlc")
    suspend fun purgeTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int

    @Query("DELETE FROM session_templates")
    suspend fun clear()
}

/** Milestone E15: PYQ bookmarks table. */
@Dao
interface BookmarkDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<BookmarkEntity>)

    /** Bounded query for bookmarks UI; use [getAll] only for migrations/exports. */
    @Query("SELECT * FROM bookmarks ORDER BY createdAtMs DESC, questionId ASC LIMIT :limit")
    suspend fun getRecent(limit: Int = 500): List<BookmarkEntity>

    @Query("SELECT * FROM bookmarks ORDER BY createdAtMs DESC, questionId ASC")
    suspend fun getAll(): List<BookmarkEntity>

    @Query("SELECT COUNT(*) FROM bookmarks")
    suspend fun count(): Int

    @Query("UPDATE bookmarks SET deletedAtHlc = :deletedAtHlc WHERE questionId = :questionId")
    suspend fun softDeleteById(questionId: String, deletedAtHlc: String)

    @Query("DELETE FROM bookmarks WHERE deletedAtHlc IS NOT NULL AND deletedAtHlc < :cutoffHlc AND deletedAtHlc <= :confirmedSyncHlc")
    suspend fun purgeTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int

    @Query("DELETE FROM bookmarks")
    suspend fun clear()
}

/** Milestone E15: lecture checkpoints table. */
@Dao
interface LectureCheckpointDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<LectureCheckpointEntity>)

    /** Bounded query for lecture checkpoints UI; use [getAll] only for migrations/exports. */
    @Query("SELECT * FROM lecture_checkpoints ORDER BY timestampMs DESC LIMIT :limit")
    suspend fun getRecent(limit: Int = 500): List<LectureCheckpointEntity>

    @Query("SELECT * FROM lecture_checkpoints ORDER BY timestampMs DESC")
    suspend fun getAll(): List<LectureCheckpointEntity>

    @Query("SELECT COUNT(*) FROM lecture_checkpoints")
    suspend fun count(): Int

    @Query("UPDATE lecture_checkpoints SET deletedAtHlc = :deletedAtHlc WHERE id = :id")
    suspend fun softDeleteById(id: String, deletedAtHlc: String)

    @Query("DELETE FROM lecture_checkpoints WHERE deletedAtHlc IS NOT NULL AND deletedAtHlc < :cutoffHlc AND deletedAtHlc <= :confirmedSyncHlc")
    suspend fun purgeTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int

    @Query("DELETE FROM lecture_checkpoints")
    suspend fun clear()
}

/** Milestone F1: Peer Study Pods 2.0 DAOs. */
@Dao
interface PeerPodDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPod(pod: PeerPodEntity)

    @Query("SELECT * FROM peer_pods WHERE active = 1 ORDER BY createdAt DESC")
    suspend fun listActivePods(): List<PeerPodEntity>

    @Query("SELECT * FROM peer_pods WHERE code = :code AND active = 1 LIMIT 1")
    suspend fun findByCode(code: String): PeerPodEntity?

    @Query("SELECT * FROM peer_pods WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): PeerPodEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMembership(membership: PodMembershipEntity)

    @Query("SELECT * FROM pod_memberships WHERE podId = :podId ORDER BY streakDays DESC, displayName ASC")
    suspend fun listMembers(podId: String): List<PodMembershipEntity>

    @Query("SELECT * FROM pod_memberships WHERE userId = :userId")
    suspend fun listMembershipsForUser(userId: String): List<PodMembershipEntity>

    @Query("DELETE FROM pod_memberships WHERE podId = :podId AND userId = :userId")
    suspend fun removeMembership(podId: String, userId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckIn(checkIn: PodCheckInEntity)

    @Query("SELECT * FROM pod_checkins WHERE podId = :podId AND timestampMs >= :sinceMs ORDER BY timestampMs DESC")
    suspend fun getRecentCheckIns(podId: String, sinceMs: Long): List<PodCheckInEntity>

    @Query("SELECT * FROM pod_checkins WHERE podId = :podId AND userId = :userId AND dateKey = :dateKey LIMIT 1")
    suspend fun findCheckIn(podId: String, userId: String, dateKey: String): PodCheckInEntity?

    @Query("SELECT * FROM peer_pods")
    suspend fun listAllPods(): List<PeerPodEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPods(pods: List<PeerPodEntity>)

    @Query("DELETE FROM peer_pods")
    suspend fun clearPods()

    @Query("SELECT * FROM pod_memberships")
    suspend fun listAllMemberships(): List<PodMembershipEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemberships(memberships: List<PodMembershipEntity>)

    @Query("DELETE FROM pod_memberships")
    suspend fun clearMemberships()

    @Query("SELECT * FROM pod_checkins")
    suspend fun listAllCheckIns(): List<PodCheckInEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckIns(checkIns: List<PodCheckInEntity>)

    @Query("DELETE FROM pod_checkins")
    suspend fun clearCheckIns()

    @Query("UPDATE peer_pods SET deletedAtHlc = :deletedAtHlc WHERE id = :id")
    suspend fun softDeletePodById(id: String, deletedAtHlc: String)

    @Query("DELETE FROM peer_pods WHERE deletedAtHlc IS NOT NULL AND deletedAtHlc < :cutoffHlc AND deletedAtHlc <= :confirmedSyncHlc")
    suspend fun purgePodTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int

    @Query("UPDATE pod_checkins SET deletedAtHlc = :deletedAtHlc WHERE id = :id")
    suspend fun softDeleteCheckInById(id: String, deletedAtHlc: String)

    @Query("DELETE FROM pod_checkins WHERE deletedAtHlc IS NOT NULL AND deletedAtHlc < :cutoffHlc AND deletedAtHlc <= :confirmedSyncHlc")
    suspend fun purgeCheckInTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int
}

/** Milestone F9: Doubt Threads DAOs. */
@Dao
interface DoubtThreadDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThread(thread: DoubtThreadEntity)

    @Query("SELECT * FROM doubt_threads ORDER BY lastMessageAt DESC")
    suspend fun listThreads(): List<DoubtThreadEntity>

    @Query("SELECT * FROM doubt_threads WHERE id = :id LIMIT 1")
    suspend fun getThread(id: String): DoubtThreadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: DoubtMessageEntity)

    @Query("SELECT * FROM doubt_messages WHERE threadId = :threadId ORDER BY timestampMs ASC")
    suspend fun getMessages(threadId: String): List<DoubtMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThreads(threads: List<DoubtThreadEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<DoubtMessageEntity>)

    @Query("SELECT * FROM doubt_messages ORDER BY timestampMs ASC")
    suspend fun listAllMessages(): List<DoubtMessageEntity>

    @Query("DELETE FROM doubt_threads")
    suspend fun clearThreads()

    @Query("DELETE FROM doubt_messages")
    suspend fun clearMessages()

    @Query("UPDATE doubt_threads SET deletedAtHlc = :deletedAtHlc WHERE id = :id")
    suspend fun softDeleteThreadById(id: String, deletedAtHlc: String)

    @Query("DELETE FROM doubt_threads WHERE deletedAtHlc IS NOT NULL AND deletedAtHlc < :cutoffHlc AND deletedAtHlc <= :confirmedSyncHlc")
    suspend fun purgeThreadTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int

    @Query("UPDATE doubt_messages SET deletedAtHlc = :deletedAtHlc WHERE id = :id")
    suspend fun softDeleteMessageById(id: String, deletedAtHlc: String)

    @Query("DELETE FROM doubt_messages WHERE deletedAtHlc IS NOT NULL AND deletedAtHlc < :cutoffHlc AND deletedAtHlc <= :confirmedSyncHlc")
    suspend fun purgeMessageTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int
}

/** Milestone G1: Rough-Work History DAO. */
@Dao
interface NotebookPageDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(page: NotebookPageEntity)

    @Query("SELECT * FROM notebook_pages ORDER BY savedAtMs DESC")
    suspend fun listAll(): List<NotebookPageEntity>

    @Query("SELECT * FROM notebook_pages WHERE pageText LIKE '%' || :query || '%' OR subject LIKE '%' || :query || '%' ORDER BY savedAtMs DESC")
    suspend fun search(query: String): List<NotebookPageEntity>

    @Query("DELETE FROM notebook_pages WHERE id = :id")
    suspend fun deleteById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(pages: List<NotebookPageEntity>)

    @Query("DELETE FROM notebook_pages")
    suspend fun clear()

    @Query("UPDATE notebook_pages SET deletedAtHlc = :deletedAtHlc WHERE id = :id")
    suspend fun softDeleteById(id: String, deletedAtHlc: String)

    @Query("DELETE FROM notebook_pages WHERE deletedAtHlc IS NOT NULL AND deletedAtHlc < :cutoffHlc AND deletedAtHlc <= :confirmedSyncHlc")
    suspend fun purgeTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int
}

/** Milestone G3: Definition Bank DAO. */
@Dao
interface DefinitionBankDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: DefinitionEntity)

    @Query("SELECT * FROM definition_bank ORDER BY createdAt DESC")
    suspend fun listAll(): List<DefinitionEntity>

    @Query("SELECT * FROM definition_bank WHERE subject = :subject ORDER BY term ASC")
    suspend fun getBySubject(subject: String): List<DefinitionEntity>

    @Query("SELECT * FROM definition_bank WHERE term LIKE '%' || :query || '%' OR definition LIKE '%' || :query || '%' ORDER BY term ASC")
    suspend fun search(query: String): List<DefinitionEntity>

    @Query("SELECT * FROM definition_bank WHERE LOWER(term) = LOWER(:term) AND LOWER(subject) = LOWER(:subject) LIMIT 1")
    suspend fun findByTermAndSubject(term: String, subject: String): DefinitionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<DefinitionEntity>)

    @Query("DELETE FROM definition_bank")
    suspend fun clear()

    @Query("UPDATE definition_bank SET deletedAtHlc = :deletedAtHlc WHERE id = :id")
    suspend fun softDeleteById(id: String, deletedAtHlc: String)

    @Query("DELETE FROM definition_bank WHERE deletedAtHlc IS NOT NULL AND deletedAtHlc < :cutoffHlc AND deletedAtHlc <= :confirmedSyncHlc")
    suspend fun purgeTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int
}

/** Milestone G11: Basic Lecture Recorder DAO. */
@Dao
interface LectureRecordingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(recording: LectureRecordingEntity)

    @Query("SELECT * FROM lecture_recordings ORDER BY createdAt DESC")
    suspend fun listAll(): List<LectureRecordingEntity>

    @Query("DELETE FROM lecture_recordings WHERE id = :id")
    suspend fun deleteById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(recordings: List<LectureRecordingEntity>)

    @Query("DELETE FROM lecture_recordings")
    suspend fun clear()

    @Query("UPDATE lecture_recordings SET deletedAtHlc = :deletedAtHlc WHERE id = :id")
    suspend fun softDeleteById(id: String, deletedAtHlc: String)

    @Query("DELETE FROM lecture_recordings WHERE deletedAtHlc IS NOT NULL AND deletedAtHlc < :cutoffHlc AND deletedAtHlc <= :confirmedSyncHlc")
    suspend fun purgeTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int
}

/** v3.3.0.2 Group 1: Friends DAO. */
@Dao
interface FriendDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(friend: FriendEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(friends: List<FriendEntity>)

    @Query("SELECT * FROM friends ORDER BY isMutual DESC, displayName ASC")
    suspend fun listAll(): List<FriendEntity>

    @Query("SELECT * FROM friends WHERE friendUid = :uid LIMIT 1")
    suspend fun getByUid(uid: String): FriendEntity?

    @Query("DELETE FROM friends WHERE friendUid = :uid")
    suspend fun deleteByUid(uid: String)

    @Query("DELETE FROM friends")
    suspend fun clear()
}

/** v3.3.0.2 Group 1: Friend Requests DAO. */
@Dao
interface FriendRequestDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(request: FriendRequestEntity)

    @Query("SELECT * FROM friend_requests WHERE status = 'PENDING' ORDER BY sentAt DESC")
    suspend fun listPending(): List<FriendRequestEntity>

    @Query("SELECT * FROM friend_requests ORDER BY sentAt DESC")
    suspend fun listAll(): List<FriendRequestEntity>

    @Query("SELECT * FROM friend_requests WHERE fromUid = :fromUid LIMIT 1")
    suspend fun getByFromUid(fromUid: String): FriendRequestEntity?

    @Query("DELETE FROM friend_requests WHERE fromUid = :fromUid")
    suspend fun deleteByFromUid(fromUid: String)

    @Query("DELETE FROM friend_requests")
    suspend fun clear()
}

/** v3.3.0.2 Group 1: Public Profiles DAO. */
@Dao
interface PublicProfileDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: PublicProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(profiles: List<PublicProfileEntity>)

    @Query("SELECT * FROM public_profiles WHERE uid = :uid LIMIT 1")
    suspend fun getByUid(uid: String): PublicProfileEntity?

    @Query("SELECT * FROM public_profiles WHERE uid IN (:uids)")
    suspend fun getByUids(uids: List<String>): List<PublicProfileEntity>

    @Query("SELECT * FROM public_profiles ORDER BY lastSyncedAt DESC")
    suspend fun listAll(): List<PublicProfileEntity>

    @Query("DELETE FROM public_profiles")
    suspend fun clear()
}

/** v3.3.0.3 Group 2: Guilds DAO. */
@Dao
interface GuildDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGuild(guild: GuildEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGuilds(guilds: List<GuildEntity>)

    @Query("SELECT * FROM guilds WHERE guildId = :guildId LIMIT 1")
    suspend fun getGuild(guildId: String): GuildEntity?

    @Query("SELECT * FROM guilds ORDER BY createdAt DESC")
    suspend fun listGuilds(): List<GuildEntity>

    @Query("SELECT * FROM guilds ORDER BY createdAt DESC")
    fun observeGuilds(): Flow<List<GuildEntity>>

    @Query("DELETE FROM guilds WHERE guildId = :guildId")
    suspend fun deleteGuild(guildId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMember(member: GuildMemberEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMembers(members: List<GuildMemberEntity>)

    @Query("SELECT * FROM guild_members WHERE guildId = :guildId ORDER BY joinedAt ASC")
    suspend fun listMembers(guildId: String): List<GuildMemberEntity>

    @Query("SELECT * FROM guild_members WHERE guildId = :guildId ORDER BY joinedAt ASC")
    fun observeMembers(guildId: String): Flow<List<GuildMemberEntity>>

    @Query("DELETE FROM guild_members WHERE guildId = :guildId AND uid = :uid")
    suspend fun deleteMember(guildId: String, uid: String)

    @Query("DELETE FROM guild_members WHERE guildId = :guildId")
    suspend fun deleteMembersForGuild(guildId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInvite(invite: GuildInviteEntity)

    @Query("SELECT * FROM guild_invites WHERE code = :code LIMIT 1")
    suspend fun getInvite(code: String): GuildInviteEntity?

    @Query("DELETE FROM guild_invites WHERE code = :code")
    suspend fun deleteInvite(code: String)

    @Query("DELETE FROM guild_invites WHERE guildId = :guildId")
    suspend fun deleteInvitesForGuild(guildId: String)
}

/** v3.3.0.4 Group 1: Daily body check-in DAO. */
@Dao
interface BodyCheckInDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: BodyCheckInEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<BodyCheckInEntity>)

    @Query("SELECT * FROM body_checkins WHERE date = :date LIMIT 1")
    suspend fun getByDate(date: String): BodyCheckInEntity?

    @Query("SELECT * FROM body_checkins WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC")
    suspend fun getRange(startDate: String, endDate: String): List<BodyCheckInEntity>

    @Query("SELECT * FROM body_checkins ORDER BY date DESC LIMIT :limit")
    suspend fun getRecent(limit: Int): List<BodyCheckInEntity>

    @Query("SELECT * FROM body_checkins ORDER BY date DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<BodyCheckInEntity>>

    @Query("SELECT * FROM body_checkins ORDER BY date DESC")
    suspend fun listAll(): List<BodyCheckInEntity>

    @Query("DELETE FROM body_checkins WHERE date = :date")
    suspend fun deleteByDate(date: String)

    @Query("UPDATE body_checkins SET deletedAtHlc = :deletedAtHlc WHERE date = :date")
    suspend fun softDeleteByDate(date: String, deletedAtHlc: String)

    @Query("DELETE FROM body_checkins WHERE deletedAtHlc IS NOT NULL AND deletedAtHlc < :cutoffHlc AND deletedAtHlc <= :confirmedSyncHlc")
    suspend fun purgeTombstonesBefore(cutoffHlc: String, confirmedSyncHlc: String): Int
}

/**
 * v3.5.44 G1/G3: Strictly append-only immutable economy ledger DAO.
 * Intentionally exposes NO `@Update`, NO mutable balance columns, and NO hard-delete mutation API.
 */
@Dao
interface EconomyLedgerDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun append(entry: EconomyLedgerEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun appendAll(entries: List<EconomyLedgerEntryEntity>): List<Long>

    @Query("SELECT * FROM economy_ledger WHERE deletedAtHlc IS NULL ORDER BY hlc ASC, id ASC")
    suspend fun getAllActive(): List<EconomyLedgerEntryEntity>

    @Query("SELECT * FROM economy_ledger ORDER BY hlc ASC, id ASC")
    suspend fun getAll(): List<EconomyLedgerEntryEntity>

    @Query("SELECT * FROM economy_ledger WHERE syncedAtHlc IS NULL ORDER BY hlc ASC, id ASC")
    suspend fun getPendingSync(): List<EconomyLedgerEntryEntity>

    @Query("SELECT COALESCE(SUM(deltaCoins), 0) FROM economy_ledger WHERE deletedAtHlc IS NULL")
    suspend fun sumCoins(): Int

    @Query("SELECT COALESCE(SUM(deltaTotalXp), 0) FROM economy_ledger WHERE deletedAtHlc IS NULL")
    suspend fun sumTotalXp(): Int

    @Query("SELECT COALESCE(SUM(deltaPetXp), 0) FROM economy_ledger WHERE deletedAtHlc IS NULL")
    suspend fun sumPetXp(): Int

    @Query("SELECT COALESCE(SUM(deltaStreakFreezes), 0) FROM economy_ledger WHERE deletedAtHlc IS NULL")
    suspend fun sumStreakFreezes(): Int

    @Query("SELECT COUNT(*) FROM economy_ledger WHERE deletedAtHlc IS NULL")
    suspend fun countActive(): Int
}

/** v3.5.38 G3: Living Syllabus Tier 0/1 StrokeGroup + Syllabus XRef DAO. */
@Dao
interface StrokeGroupDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroup(group: StrokeGroupEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroups(groups: List<StrokeGroupEntity>)

    @Query("SELECT * FROM stroke_groups WHERE page_id = :pageId ORDER BY top ASC, left ASC")
    suspend fun getGroupsForPage(pageId: String): List<StrokeGroupEntity>

    @Query("SELECT * FROM stroke_groups WHERE page_id = :pageId AND index_state = :indexState")
    suspend fun getGroupsForPageByState(pageId: String, indexState: Int): List<StrokeGroupEntity>

    @Query("SELECT * FROM stroke_groups WHERE index_state = 0 ORDER BY updated_at_ms ASC LIMIT :limit")
    suspend fun getDirtyGroups(limit: Int = 64): List<StrokeGroupEntity>

    @Query("UPDATE stroke_groups SET detected_shape_tag = :shapeTag, index_state = :indexState, updated_at_ms = :updatedAtMs WHERE id = :groupId")
    suspend fun updateShapeTag(groupId: String, shapeTag: String?, indexState: Int, updatedAtMs: Long)

    @Query("UPDATE stroke_groups SET recognized_text = :recognizedText, index_state = :indexState, updated_at_ms = :updatedAtMs WHERE id = :groupId")
    suspend fun updateRecognizedTextAndState(groupId: String, recognizedText: String?, indexState: Int, updatedAtMs: Long)

    @Query("UPDATE stroke_groups SET index_state = :indexState, updated_at_ms = :updatedAtMs WHERE id = :groupId")
    suspend fun updateIndexState(groupId: String, indexState: Int, updatedAtMs: Long)

    @Query("DELETE FROM stroke_groups WHERE page_id = :pageId")
    suspend fun deleteGroupsForPage(pageId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertXref(xref: StrokeGroupSyllabusXrefEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertXrefs(xrefs: List<StrokeGroupSyllabusXrefEntity>)

    @Query("SELECT * FROM stroke_group_syllabus_xref WHERE node_id = :nodeId ORDER BY confidence DESC")
    suspend fun getXrefsForNode(nodeId: String): List<StrokeGroupSyllabusXrefEntity>

    @Query("SELECT * FROM stroke_group_syllabus_xref WHERE stroke_group_id = :groupId ORDER BY confidence DESC")
    suspend fun getXrefsForGroup(groupId: String): List<StrokeGroupSyllabusXrefEntity>

    @Query("DELETE FROM stroke_group_syllabus_xref WHERE stroke_group_id = :groupId")
    suspend fun deleteXrefsForGroup(groupId: String)

    @Query("SELECT * FROM stroke_group_syllabus_xref WHERE stroke_group_id IN (:groupIds)")
    suspend fun getXrefsForGroups(groupIds: List<String>): List<StrokeGroupSyllabusXrefEntity>

    @Query("DELETE FROM stroke_group_syllabus_xref WHERE stroke_group_id IN (:groupIds)")
    suspend fun deleteXrefsForGroups(groupIds: List<String>)

    /**
     * v3.5.39 G1: Atomically replaces all stroke groups for [pageId] so concurrent readers
     * never observe an empty page snapshot between delete and upsert, and cascade-deletes
     * orphaned `stroke_group_syllabus_xref` rows whose deterministic group IDs disappeared.
     */
    @Transaction
    suspend fun replaceGroupsForPage(pageId: String, groups: List<StrokeGroupEntity>) {
        replaceGroupsForPageWithXrefs(pageId = pageId, groups = groups, preservedXrefs = emptyList())
    }

    /**
     * v3.5.39 G1: Atomically replaces all stroke groups for [pageId], preserves any
     * [preservedXrefs] mapped onto the surviving/new group IDs, and cascade-deletes
     * orphaned `stroke_group_syllabus_xref` rows for removed group IDs.
     */
    @Transaction
    suspend fun replaceGroupsForPageWithXrefs(
        pageId: String,
        groups: List<StrokeGroupEntity>,
        preservedXrefs: List<StrokeGroupSyllabusXrefEntity>
    ) {
        val oldIds = getGroupsForPage(pageId).map { it.id }.toSet()
        val newIds = groups.map { it.id }.toSet()
        val orphanedIds = (oldIds - newIds).toList()

        deleteGroupsForPage(pageId)
        if (groups.isNotEmpty()) {
            upsertGroups(groups)
        }
        if (orphanedIds.isNotEmpty()) {
            for (chunk in orphanedIds.chunked(900)) {
                deleteXrefsForGroups(chunk)
            }
        }
        val validPreserved = preservedXrefs.filter { it.strokeGroupId in newIds }
        if (validPreserved.isNotEmpty()) {
            upsertXrefs(validPreserved)
        }
    }
}

/** v3.5.43 G2: Single-join subtree roll-up projection for a syllabus node. */
data class SyllabusNodeRollup(
    @androidx.room.ColumnInfo(name = "node_id") val nodeId: String,
    @androidx.room.ColumnInfo(name = "mapped_group_count") val mappedGroupCount: Int,
    @androidx.room.ColumnInfo(name = "max_confidence") val maxConfidence: Float,
    @androidx.room.ColumnInfo(name = "avg_confidence") val avgConfidence: Float
)

/**
 * v3.6.13 G2: Single-join closure-table hierarchy row streamed via Room [Flow].
 * Deliberately omits `@Immutable`/`@Stable` so Compose Strong Skipping Mode uses instance equality.
 */
data class NodeWithDepthRow(
    @androidx.room.ColumnInfo(name = "node_id") val nodeId: String,
    @androidx.room.ColumnInfo(name = "parent_id") val parentId: String? = null,
    @androidx.room.ColumnInfo(name = "node_type") val nodeType: String,
    @androidx.room.ColumnInfo(name = "title") val title: String,
    @androidx.room.ColumnInfo(name = "depth") val depth: Int,
    @androidx.room.ColumnInfo(name = "row_type") val rowType: String
)

/** v3.5.43 G2: Living Syllabus Adjacency List + Closure Table DAO. */
@Dao
interface SyllabusNodeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNodes(nodes: List<SyllabusNodeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertClosures(closures: List<SyllabusClosureEntity>)

    @Transaction
    suspend fun upsertTree(nodes: List<SyllabusNodeEntity>, closures: List<SyllabusClosureEntity>) {
        if (nodes.isNotEmpty()) upsertNodes(nodes)
        if (closures.isNotEmpty()) upsertClosures(closures)
    }

    @Query("SELECT * FROM syllabus_nodes WHERE node_id = :nodeId LIMIT 1")
    suspend fun getNodeById(nodeId: String): SyllabusNodeEntity?

    @Query("SELECT * FROM syllabus_nodes WHERE exam_code = :examCode AND syllabus_version = :syllabusVersion")
    suspend fun getNodesForExam(examCode: String, syllabusVersion: String): List<SyllabusNodeEntity>

    @Query("SELECT * FROM syllabus_nodes ORDER BY node_type ASC, title ASC")
    suspend fun getAllNodes(): List<SyllabusNodeEntity>

    @Query("SELECT * FROM syllabus_closure WHERE depth > 0 ORDER BY depth ASC, ancestor_id ASC, descendant_id ASC")
    suspend fun getAllClosures(): List<SyllabusClosureEntity>

    @Query("SELECT * FROM syllabus_nodes WHERE parent_id = :parentId")
    suspend fun getChildren(parentId: String): List<SyllabusNodeEntity>

    @Query(
        "SELECT n.* FROM syllabus_nodes n " +
            "INNER JOIN syllabus_closure c ON c.descendant_id = n.node_id " +
            "WHERE c.ancestor_id = :ancestorId " +
            "ORDER BY c.depth ASC, n.node_id ASC"
    )
    suspend fun getDescendants(ancestorId: String): List<SyllabusNodeEntity>

    @Query(
        "SELECT n.* FROM syllabus_nodes n " +
            "INNER JOIN syllabus_closure c ON c.ancestor_id = n.node_id " +
            "WHERE c.descendant_id = :descendantId " +
            "ORDER BY c.depth DESC"
    )
    suspend fun getAncestors(descendantId: String): List<SyllabusNodeEntity>

    @Query("SELECT COUNT(*) FROM syllabus_nodes")
    suspend fun countNodes(): Int

    @Query("SELECT COUNT(*) FROM syllabus_closure")
    suspend fun countClosures(): Int

    @Query(
        "SELECT :ancestorId AS node_id, " +
            "COUNT(DISTINCT x.stroke_group_id) AS mapped_group_count, " +
            "COALESCE(MAX(x.confidence), 0.0) AS max_confidence, " +
            "COALESCE(AVG(x.confidence), 0.0) AS avg_confidence " +
            "FROM syllabus_closure c " +
            "INNER JOIN stroke_group_syllabus_xref x ON x.node_id = c.descendant_id " +
            "WHERE c.ancestor_id = :ancestorId"
    )
    suspend fun getNodeRollup(ancestorId: String): SyllabusNodeRollup

    @Query(
        "SELECT c.ancestor_id AS node_id, " +
            "COUNT(DISTINCT x.stroke_group_id) AS mapped_group_count, " +
            "COALESCE(MAX(x.confidence), 0.0) AS max_confidence, " +
            "COALESCE(AVG(x.confidence), 0.0) AS avg_confidence " +
            "FROM syllabus_closure c " +
            "INNER JOIN stroke_group_syllabus_xref x ON x.node_id = c.descendant_id " +
            "WHERE c.ancestor_id IN (:ancestorIds) " +
            "GROUP BY c.ancestor_id"
    )
    suspend fun getRollupsForAncestors(ancestorIds: List<String>): List<SyllabusNodeRollup>

    /** v3.6.13 G2: Single indexed closure-table join streaming hierarchy rows with depth. */
    @Query(
        "SELECT n.node_id AS node_id, " +
            "n.parent_id AS parent_id, " +
            "n.node_type AS node_type, " +
            "n.title AS title, " +
            "c.depth AS depth, " +
            "CASE WHEN n.node_type IN ('EXAM', 'SUBJECT', 'CHAPTER', 'FOLDER') THEN 'FOLDER' " +
            "WHEN n.node_type = 'TAG_HEADER' THEN 'TAG_HEADER' " +
            "ELSE 'NOTE' END AS row_type " +
            "FROM syllabus_nodes n " +
            "INNER JOIN syllabus_closure c ON c.descendant_id = n.node_id " +
            "WHERE c.ancestor_id = :ancestorId " +
            "ORDER BY c.depth ASC, n.title ASC, n.node_id ASC"
    )
    fun observeSubtreeWithDepth(ancestorId: String): Flow<List<NodeWithDepthRow>>
}

/** v3.5.39 G3: Mistake DNA cognitive failure events and local EWMA profile DAO. */
@Dao
interface MistakeDnaDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: MistakeEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<MistakeEventEntity>)

    @Query("SELECT * FROM mistake_events WHERE id = :id LIMIT 1")
    suspend fun getEventById(id: String): MistakeEventEntity?

    @Query(
        "SELECT * FROM mistake_events WHERE failureMode = :failureMode AND timestampMs >= :sinceMs " +
            "ORDER BY timestampMs DESC, id DESC"
    )
    suspend fun getEventsByModeSince(failureMode: Int, sinceMs: Long): List<MistakeEventEntity>

    @Query(
        "SELECT * FROM mistake_events WHERE conceptId = :conceptId AND timestampMs >= :sinceMs " +
            "ORDER BY timestampMs DESC, id DESC"
    )
    suspend fun getEventsByConceptSince(conceptId: String, sinceMs: Long): List<MistakeEventEntity>

    @Query("SELECT * FROM mistake_events WHERE syncState = :syncState ORDER BY id ASC LIMIT :limit")
    suspend fun getEventsBySyncState(syncState: Int = 0, limit: Int = 200): List<MistakeEventEntity>

    @Query("UPDATE mistake_events SET syncState = :newSyncState WHERE id IN (:ids)")
    suspend fun updateSyncState(ids: List<String>, newSyncState: Int)

    @Query("SELECT COUNT(*) FROM mistake_events")
    suspend fun countEvents(): Int

    @Query("DELETE FROM mistake_events")
    suspend fun clearEvents()

    @Query("SELECT * FROM dna_profile_local WHERE failureMode = :failureMode LIMIT 1")
    suspend fun getProfile(failureMode: Int): DnaProfileLocalEntity?

    @Query("SELECT * FROM dna_profile_local ORDER BY failureMode ASC")
    suspend fun getAllProfiles(): List<DnaProfileLocalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: DnaProfileLocalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfiles(profiles: List<DnaProfileLocalEntity>)

    @Query("DELETE FROM dna_profile_local")
    suspend fun clearProfiles()

    @Transaction
    suspend fun recordFailureEventsAndProfiles(
        events: List<MistakeEventEntity>,
        updatedProfiles: List<DnaProfileLocalEntity>
    ) {
        if (events.isNotEmpty()) insertEvents(events)
        if (updatedProfiles.isNotEmpty()) upsertProfiles(updatedProfiles)
    }

    @Query("SELECT * FROM mistake_events ORDER BY timestampMs ASC, id ASC")
    suspend fun getAllEventsChronological(): List<MistakeEventEntity>

    @Transaction
    suspend fun computeDecayedScoreFromLog(
        failureMode: Int,
        nowMs: Long,
        sinceMs: Long = 0L
    ): Float {
        val events = getEventsByModeSince(failureMode = failureMode, sinceMs = sinceMs)
        return app.omkar.lockedin.nativeui.mistake.MistakeDnaEwma
            .deriveProfileFromEventLog(events = events, failureModeBit = failureMode, nowMs = nowMs)
            .ewmaScore
    }

    @Transaction
    suspend fun markTripwireTriggered(failureMode: Int, nowMs: Long) {
        val existing = getProfile(failureMode) ?: return
        upsertProfile(existing.copy(lastTriggeredMs = nowMs))
    }
}

/** v3.6.6 G2: DAO for Focus Timer Thought Parking Lot (strictly local until reviewed). */
@Dao
interface FocusParkedThoughtDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(thought: FocusParkedThoughtEntity)

    @Query("SELECT * FROM focus_parked_thoughts WHERE sessionId = :sessionId AND status = 'UNREVIEWED' ORDER BY createdAt ASC")
    suspend fun getUnreviewedForSession(sessionId: String): List<FocusParkedThoughtEntity>

    @Query("SELECT * FROM focus_parked_thoughts WHERE sessionId = :sessionId ORDER BY createdAt ASC")
    suspend fun getAllForSession(sessionId: String): List<FocusParkedThoughtEntity>

    @Query("SELECT * FROM focus_parked_thoughts WHERE status = 'UNREVIEWED' ORDER BY createdAt ASC")
    suspend fun getAllUnreviewed(): List<FocusParkedThoughtEntity>

    @Query("SELECT COUNT(*) FROM focus_parked_thoughts WHERE status = 'UNREVIEWED'")
    suspend fun countUnreviewed(): Int

    @Query("SELECT * FROM focus_parked_thoughts WHERE status = 'INBOX' ORDER BY createdAt DESC")
    suspend fun getInbox(): List<FocusParkedThoughtEntity>

    @Query("UPDATE focus_parked_thoughts SET status = :status, noteId = COALESCE(:noteId, noteId) WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, noteId: String? = null)

    @Query("DELETE FROM focus_parked_thoughts WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM focus_parked_thoughts WHERE status = 'DISCARDED'")
    suspend fun purgeDiscarded(): Int
}
