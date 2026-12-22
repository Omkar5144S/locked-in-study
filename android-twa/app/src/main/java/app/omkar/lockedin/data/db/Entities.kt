package app.omkar.lockedin.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "sessions",
    indices = [
        Index(value = ["dateKey"]),
        Index(value = ["timestampMs"])
    ]
)
data class SessionEntity(
    @PrimaryKey val id: String,
    val dateKey: String,
    val minutes: Int,
    val subject: String,
    val mode: String,
    val timestampMs: Long,
    val questionsSolved: Int,
    val mistakeNotes: List<String>
)

@Entity(tableName = "mistakes")
data class MistakeEntity(
    @PrimaryKey val id: String,
    val dateKey: String,
    val subject: String,
    val note: String,
    val timestampMs: Long,
    val isResolved: Boolean,
    val errorClass: String,
    val photoPath: String?,
    val audioPath: String?,
    val pyqId: String? = null
)

@Entity(
    tableName = "pyq_attempts",
    indices = [
        Index(value = ["questionId"]),
        Index(value = ["subject", "chapter"]),
        Index(value = ["timestampMs"])
    ]
)
data class PyqAttemptEntity(
    @PrimaryKey val id: String,
    val questionId: String,
    val subject: String,
    val chapter: String,
    val correct: Boolean,
    val timeMs: Long,
    val timestampMs: Long,
    val errorClass: String?,
    val sourceScreen: String
)

@Entity(tableName = "chapter_stats", primaryKeys = ["subject", "chapter"])
data class ChapterStatsEntity(
    val subject: String,
    val chapter: String,
    val correctCount: Int,
    val totalCount: Int,
    val lastUpdatedMs: Long
)

@Entity(tableName = "syllabus_subjects")
data class SyllabusSubjectEntity(
    @PrimaryKey val id: String,
    val examId: String,
    val name: String,
    val order: Int
)

@Entity(tableName = "syllabus_chapters")
data class SyllabusChapterEntity(
    @PrimaryKey val id: String,
    val subjectId: String,
    val name: String,
    val normalizedName: String,
    val weight: Float,
    val order: Int,
    @androidx.room.ColumnInfo(defaultValue = "both")
    val classLevel: String = "both"
)

@Entity(tableName = "syllabus_topics")
data class SyllabusTopicEntity(
    @PrimaryKey val id: String,
    val chapterId: String,
    val name: String,
    val order: Int
)

@Entity(primaryKeys = ["subject", "freeChapter"])
data class ChapterAliasEntity(
    val subject: String,
    val freeChapter: String,
    val canonicalChapterId: String
)

@Entity(tableName = "cards")
data class CardEntity(
    @PrimaryKey val id: String,
    val sourceType: String,
    val sourceId: String,
    val front: String,
    val back: String,
    // Existing SM-2 runtime fields, preserved for compatibility.
    val ease: Float,
    val reps: Int,
    val interval: Int,
    val dueAt: Long,
    val lapses: Int,
    // Reserved for FSRS migration; unused in Sprint 1.
    val stability: Float = 0f,
    val difficulty: Float = 0f,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "mock_tests")
data class MockTestEntity(
    @PrimaryKey val id: String,
    val name: String,
    val examType: String,
    val durationMin: Int,
    val questionIds: List<String>,
    val startedAt: Long,
    val submittedAt: Long? = null
)

@Entity(tableName = "mock_results")
data class MockResultEntity(
    @PrimaryKey val id: String,
    val mockTestId: String,
    val totalScore: Int,
    val maxScore: Int,
    val perChapterJson: String,
    val wrongQuestionIds: List<String>,
    val timePerQuestionJson: String
)


/** Milestone C5: cached student context aggregate (single row id = "singleton"). */
@Entity(tableName = "student_context")
data class StudentContextEntity(
    @PrimaryKey val id: String = "singleton",
    val json: String,
    val refreshedAtMs: Long
)

/** Milestone D3: auto-banked formula cards from "Forgot Formula" PYQ tags. */
@Entity(tableName = "formula_bank")
data class FormulaBankEntryEntity(
    @PrimaryKey val id: String,
    val subject: String,
    val chapter: String,
    val formulaText: String,
    val sourceId: String,
    val createdAt: Long
)

/** Milestone E1: reusable focus session templates. */
@Entity(tableName = "session_templates")
data class SessionTemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val subject: String,
    val workMin: Int,
    val breakMin: Int,
    val cycles: Int,
    val createdAt: Long
)

/** Milestone E15: PYQ bookmark IDs migrated from `bookmarks_json`. */
@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val questionId: String,
    val createdAtMs: Long = 0L
)

/** Milestone E15: lecture checkpoints migrated from `lecture_checkpoints_json`. */
@Entity(tableName = "lecture_checkpoints")
data class LectureCheckpointEntity(
    @PrimaryKey val id: String,
    val dateKey: String,
    val subject: String,
    val note: String,
    val timestampMs: Long
)

/** Milestone F1: Peer Study Pods 2.0 (small async check-in groups of 3-5). */
@Entity(tableName = "peer_pods")
data class PeerPodEntity(
    @PrimaryKey val id: String,
    val name: String,
    val code: String,
    val createdByUserId: String,
    val createdAt: Long,
    val active: Boolean = true
)

@Entity(tableName = "pod_memberships", primaryKeys = ["podId", "userId"])
data class PodMembershipEntity(
    val podId: String,
    val userId: String,
    val displayName: String,
    val joinedAt: Long,
    val streakDays: Int = 0,
    val minutesThisWeek: Int = 0
)

@Entity(tableName = "pod_checkins")
data class PodCheckInEntity(
    @PrimaryKey val id: String,
    val podId: String,
    val userId: String,
    val dateKey: String,
    val minutes: Int,
    val questionsCount: Int,
    val timestampMs: Long
)

/** Milestone F9: Persistent AI Doubt Threads with follow-up context. */
@Entity(tableName = "doubt_threads")
data class DoubtThreadEntity(
    @PrimaryKey val id: String,
    val subject: String,
    val chapter: String,
    val title: String,
    val createdAt: Long,
    val lastMessageAt: Long
)

@Entity(tableName = "doubt_messages")
data class DoubtMessageEntity(
    @PrimaryKey val id: String,
    val threadId: String,
    val role: String,
    val content: String,
    val timestampMs: Long
)

/** Milestone G1: Rough-Work History archived notebook pages. */
@Entity(tableName = "notebook_pages")
data class NotebookPageEntity(
    @PrimaryKey val id: String,
    val subject: String,
    val chapter: String?,
    val pageText: String,
    val savedAtMs: Long,
    val sourceNoteId: String?
)

/** Milestone G3: Definition Bank glossary entries. */
@Entity(tableName = "definition_bank")
data class DefinitionEntity(
    @PrimaryKey val id: String,
    val term: String,
    val definition: String,
    val subject: String,
    val chapter: String?,
    val sourceType: String,
    val sourceId: String?,
    val createdAt: Long
)

/** Milestone G11: Basic Lecture Recorder metadata + optional transcript. */
@Entity(tableName = "lecture_recordings")
data class LectureRecordingEntity(
    @PrimaryKey val id: String,
    val subject: String?,
    val chapter: String?,
    val audioPath: String,
    val durationMs: Long,
    val transcript: String?,
    val createdAt: Long
)
