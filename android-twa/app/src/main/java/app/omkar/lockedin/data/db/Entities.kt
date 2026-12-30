package app.omkar.lockedin.data.db

import androidx.room.ColumnInfo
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
    val mistakeNotes: List<String>,
    val deletedAtHlc: String? = null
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
    val pyqId: String? = null,
    val deletedAtHlc: String? = null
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
    val sourceScreen: String,
    val deletedAtHlc: String? = null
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
    val updatedAt: Long,
    val deletedAtHlc: String? = null
)

@Entity(tableName = "mock_tests")
data class MockTestEntity(
    @PrimaryKey val id: String,
    val name: String,
    val examType: String,
    val durationMin: Int,
    val questionIds: List<String>,
    val startedAt: Long,
    val submittedAt: Long? = null,
    val deletedAtHlc: String? = null
)

@Entity(tableName = "mock_results")
data class MockResultEntity(
    @PrimaryKey val id: String,
    val mockTestId: String,
    val totalScore: Int,
    val maxScore: Int,
    val perChapterJson: String,
    val wrongQuestionIds: List<String>,
    val timePerQuestionJson: String,
    val deletedAtHlc: String? = null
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
    val createdAt: Long,
    val deletedAtHlc: String? = null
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
    val createdAt: Long,
    val deletedAtHlc: String? = null
)

/** Milestone E15: PYQ bookmark IDs migrated from `bookmarks_json`. */
@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val questionId: String,
    val createdAtMs: Long = 0L,
    val deletedAtHlc: String? = null
)

/** Milestone E15: lecture checkpoints migrated from `lecture_checkpoints_json`. */
@Entity(tableName = "lecture_checkpoints")
data class LectureCheckpointEntity(
    @PrimaryKey val id: String,
    val dateKey: String,
    val subject: String,
    val note: String,
    val timestampMs: Long,
    val deletedAtHlc: String? = null
)

/** Milestone F1: Peer Study Pods 2.0 (small async check-in groups of 3-5). */
@Entity(tableName = "peer_pods")
data class PeerPodEntity(
    @PrimaryKey val id: String,
    val name: String,
    val code: String,
    val createdByUserId: String,
    val createdAt: Long,
    val active: Boolean = true,
    val deletedAtHlc: String? = null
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
    val timestampMs: Long,
    val deletedAtHlc: String? = null
)

/** Milestone F9: Persistent AI Doubt Threads with follow-up context. */
@Entity(tableName = "doubt_threads")
data class DoubtThreadEntity(
    @PrimaryKey val id: String,
    val subject: String,
    val chapter: String,
    val title: String,
    val createdAt: Long,
    val lastMessageAt: Long,
    val deletedAtHlc: String? = null
)

@Entity(tableName = "doubt_messages")
data class DoubtMessageEntity(
    @PrimaryKey val id: String,
    val threadId: String,
    val role: String,
    val content: String,
    val timestampMs: Long,
    val deletedAtHlc: String? = null
)

/** Milestone G1: Rough-Work History archived notebook pages. */
@Entity(tableName = "notebook_pages")
data class NotebookPageEntity(
    @PrimaryKey val id: String,
    val subject: String,
    val chapter: String?,
    val pageText: String,
    val savedAtMs: Long,
    val sourceNoteId: String?,
    val deletedAtHlc: String? = null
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
    val createdAt: Long,
    val deletedAtHlc: String? = null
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
    val createdAt: Long,
    val deletedAtHlc: String? = null
)

/** v3.3.0.2 Group 1: Mutual friends cache. */
@Entity(tableName = "friends")
data class FriendEntity(
    @PrimaryKey val friendUid: String,
    val displayName: String,
    val inviteCode: String,
    val streak: Int = 0,
    val xp: Int = 0,
    val focusMinutes: Int = 0,
    val chaptersDone: Int = 0,
    val lastSeenAt: Long = 0L,
    val isMutual: Boolean = false
)

/** v3.3.0.2 Group 1: Incoming/outgoing friend request cache. */
@Entity(tableName = "friend_requests")
data class FriendRequestEntity(
    @PrimaryKey val fromUid: String,
    val displayName: String,
    val inviteCode: String,
    val sentAt: Long = 0L,
    val status: String = "PENDING"
)

/** v3.3.0.2 Group 1: Public profile snapshot cache (mirrors public_profiles/{uid}). */
@Entity(tableName = "public_profiles")
data class PublicProfileEntity(
    @PrimaryKey val uid: String,
    val displayName: String,
    val inviteCode: String,
    val streak: Int = 0,
    val xp: Int = 0,
    val focusMinutes: Int = 0,
    val chaptersDone: Int = 0,
    val examTarget: String = "",
    val classLevel: String = "11",
    val lastSyncedAt: Long = 0L
)

/** v3.3.0.3 Group 2: Guilds model (mirrors guilds/{guildId}). */
@Entity(tableName = "guilds")
data class GuildEntity(
    @PrimaryKey val guildId: String,
    val name: String,
    val ownerUid: String,
    val examTarget: String,
    val classLevel: String,
    val weeklyGoalMinutes: Int = 0,
    val createdAt: Long = 0L,
    val inviteCode: String = "",
    val lastSyncedAt: Long = 0L
)

/** v3.3.0.3 Group 2: Guild members cache (mirrors guilds/{guildId}/members/{uid}). */
@Entity(tableName = "guild_members", primaryKeys = ["guildId", "uid"])
data class GuildMemberEntity(
    val guildId: String,
    val uid: String,
    val displayName: String,
    val joinedAt: Long = 0L
)

/** v3.3.0.3 Group 2: Guild invite code lookup cache (mirrors guild_invites/{code}). */
@Entity(tableName = "guild_invites")
data class GuildInviteEntity(
    @PrimaryKey val code: String,
    val guildId: String,
    val ownerUid: String,
    val createdAt: Long = 0L
)

/** v3.3.0.4 Group 1: Daily body check-in row (date = "YYYY-MM-DD" PK). */
@Entity(tableName = "body_checkins")
data class BodyCheckInEntity(
    @PrimaryKey val date: String,
    val sleepHrs: Float,
    val waterGlasses: Int,
    val exerciseMin: Int,
    val xpAwarded: Int,
    val checkedInAt: Long,
    val deletedAtHlc: String? = null
)

/** v3.5.43 G2: Canonical Living Syllabus node types stored in `syllabus_nodes.node_type`. */
object SyllabusNodeType {
    const val EXAM = "EXAM"
    const val SUBJECT = "SUBJECT"
    const val UNIT = "UNIT"
    const val CHAPTER = "CHAPTER"
    const val SUBTOPIC = "SUBTOPIC"
}

/** v3.5.43 G2: Signal attribution values stored in `stroke_group_syllabus_xref.signal_source`. */
object XrefSignalSource {
    const val AHO_EXACT = "AHO_EXACT"
    const val QDOLLAR_SHAPE = "QDOLLAR_SHAPE"
    const val MLKIT_SHAPE = "MLKIT_SHAPE"
    const val USER_PIN = "USER_PIN"
}

/** v3.5.43 G2: Living Syllabus Adjacency List row for NTA JEE Main & NMC NEET UG trees. */
@Entity(
    tableName = "syllabus_nodes",
    indices = [
        Index(value = ["parent_id"]),
        Index(value = ["exam_code", "syllabus_version", "node_type"])
    ]
)
data class SyllabusNodeEntity(
    @PrimaryKey @ColumnInfo(name = "node_id") val nodeId: String,
    @ColumnInfo(name = "parent_id") val parentId: String? = null,
    @ColumnInfo(name = "exam_code") val examCode: String,
    @ColumnInfo(name = "syllabus_version") val syllabusVersion: String,
    @ColumnInfo(name = "node_type") val nodeType: String,
    val title: String,
    @ColumnInfo(name = "exam_weightage_pct") val examWeightagePct: Float = 0f,
    @ColumnInfo(name = "is_active_in_exam") val isActiveInExam: Boolean = true
)

/** v3.5.43 G2: Living Syllabus Closure Table row enabling single-join ancestor/descendant roll-ups. */
@Entity(
    tableName = "syllabus_closure",
    primaryKeys = ["ancestor_id", "descendant_id"],
    indices = [
        Index(value = ["descendant_id"]),
        Index(value = ["ancestor_id", "depth"])
    ]
)
data class SyllabusClosureEntity(
    @ColumnInfo(name = "ancestor_id") val ancestorId: String,
    @ColumnInfo(name = "descendant_id") val descendantId: String,
    val depth: Int
)

/** v3.5.38 G3 + v3.5.43 G3: Living Syllabus Tier 0/1/2 spatial stroke cluster row. */
@Entity(
    tableName = "stroke_groups",
    indices = [Index(value = ["page_id", "index_state"])]
)
data class StrokeGroupEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "page_id") val pageId: String,
    @ColumnInfo(name = "notebook_id") val notebookId: String,
    val kind: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    @ColumnInfo(name = "stroke_ids_csv") val strokeIdsCsv: String,
    @ColumnInfo(name = "index_state") val indexState: Int = 0,
    @ColumnInfo(name = "detected_shape_tag") val detectedShapeTag: String? = null,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long = 0L,
    @ColumnInfo(name = "recognized_text") val recognizedText: String? = null
)

/** v3.5.38 G3 + v3.5.43 G2: Many-to-many junction between `stroke_groups` and syllabus tree nodes. */
@Entity(
    tableName = "stroke_group_syllabus_xref",
    primaryKeys = ["stroke_group_id", "node_id"],
    indices = [
        Index(value = ["node_id"]),
        Index(value = ["node_id", "confidence"])
    ]
)
data class StrokeGroupSyllabusXrefEntity(
    @ColumnInfo(name = "stroke_group_id") val strokeGroupId: String,
    @ColumnInfo(name = "node_id") val nodeId: String,
    val confidence: Float,
    @ColumnInfo(name = "source_tier") val sourceTier: Int = 0,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long = 0L,
    @ColumnInfo(name = "signal_source", defaultValue = "'QDOLLAR_SHAPE'") val signalSource: String = XrefSignalSource.QDOLLAR_SHAPE,
    @ColumnInfo(name = "is_user_confirmed", defaultValue = "0") val isUserConfirmed: Boolean = false
) {
    val groupId: String get() = strokeGroupId
}

/** v3.5.39 G3: Mistake DNA immutable cognitive failure event row with UUIDv7 key. */
@Entity(
    tableName = "mistake_events",
    indices = [
        Index(value = ["failureMode", "timestampMs"]),
        Index(value = ["syncState"]),
        Index(value = ["conceptId", "timestampMs"])
    ]
)
data class MistakeEventEntity(
    @PrimaryKey val id: String,
    val questionId: String,
    val conceptId: String,
    val failureMode: Int,
    val failureMask: Int,
    val weight: Float,
    val sourceType: String,
    val timestampMs: Long,
    val syncState: Int = 0
)

/** v3.5.39 G3: Local decayed EWMA cognitive failure profile per failureMode bit. */
@Entity(tableName = "dna_profile_local")
data class DnaProfileLocalEntity(
    @PrimaryKey val failureMode: Int,
    val ewmaScore: Float,
    val cleanSolveStreak: Int = 0,
    val lastTriggeredMs: Long = 0L,
    val lastUpdatedMs: Long = 0L
)

/**
 * v3.5.44 G1/G2/G3: Immutable append-only economy ledger entry.
 * Balances are derived strictly by summing entries (`SUM(deltaCoins)` etc.), never mutating rows.
 */
@Entity(
    tableName = "economy_ledger",
    indices = [
        Index(value = ["hlc"]),
        Index(value = ["syncedAtHlc"]),
        Index(value = ["deletedAtHlc"])
    ]
)
data class EconomyLedgerEntryEntity(
    @PrimaryKey val id: String,
    val deltaCoins: Int,
    val deltaTotalXp: Int,
    val deltaPetXp: Int,
    val deltaStreakFreezes: Int = 0,
    val reason: String,
    val hlc: String,
    val nodeId: String,
    val createdAtMs: Long,
    val syncedAtHlc: String? = null,
    val deletedAtHlc: String? = null
)

/**
 * v3.6.6 G2: Room-persisted distracting thoughts captured during an active Focus/Pomodoro session.
 * Intentionally local-only (not synced to Firestore until explicitly reviewed/moved to a note).
 */
@Entity(
    tableName = "focus_parked_thoughts",
    indices = [
        Index(value = ["sessionId"]),
        Index(value = ["status"]),
        Index(value = ["createdAt"])
    ]
)
data class FocusParkedThoughtEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val noteId: String? = null,
    val text: String,
    val createdAt: Long,
    val status: String = STATUS_UNREVIEWED
) {
    companion object {
        const val STATUS_UNREVIEWED = "UNREVIEWED"
        const val STATUS_INBOX = "INBOX"
        const val STATUS_MOVED_TO_NOTE = "MOVED_TO_NOTE"
        const val STATUS_DISCARDED = "DISCARDED"
    }
}
