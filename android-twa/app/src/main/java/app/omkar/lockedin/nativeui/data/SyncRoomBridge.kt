package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.util.Base64
import androidx.core.content.edit
import androidx.room.withTransaction
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.BodyCheckInEntity
import app.omkar.lockedin.data.db.BookmarkEntity
import app.omkar.lockedin.data.db.CardEntity
import app.omkar.lockedin.data.db.ChapterAliasEntity
import app.omkar.lockedin.data.db.ChapterStatsEntity
import app.omkar.lockedin.data.db.DefinitionEntity
import app.omkar.lockedin.data.db.DoubtMessageEntity
import app.omkar.lockedin.data.db.DoubtThreadEntity
import app.omkar.lockedin.data.db.FormulaBankEntryEntity
import app.omkar.lockedin.data.db.LectureCheckpointEntity
import app.omkar.lockedin.data.db.LectureRecordingEntity
import app.omkar.lockedin.data.db.MistakeEntity
import app.omkar.lockedin.data.db.MockResultEntity
import app.omkar.lockedin.data.db.MockTestEntity
import app.omkar.lockedin.data.db.NotebookPageEntity
import app.omkar.lockedin.data.db.PeerPodEntity
import app.omkar.lockedin.data.db.PodCheckInEntity
import app.omkar.lockedin.data.db.PodMembershipEntity
import app.omkar.lockedin.data.db.PyqAttemptEntity
import app.omkar.lockedin.data.db.SessionEntity
import app.omkar.lockedin.data.db.SessionTemplateEntity
import app.omkar.lockedin.data.db.StudentContextEntity
import app.omkar.lockedin.data.db.SyllabusChapterEntity
import app.omkar.lockedin.data.db.SyllabusSubjectEntity
import app.omkar.lockedin.data.db.SyllabusTopicEntity
import app.omkar.lockedin.Application
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * Exports and imports all Room database entities plus GZIP revision deck files
 * for Google Drive appDataFolder sync (`lockedin_sync.json`).
 */
object SyncRoomBridge {

    private const val DECKS_DIR_NAME = "revision-decks"
    const val BUCKET_REVISION_DECKS = "revision_decks"

    suspend fun exportAll(
        context: Context,
        db: AppDatabase = (context.applicationContext as Application).container.database,
        filesDir: File = context.filesDir,
        fallbackUpdatedAtMs: Long = System.currentTimeMillis()
    ): Map<String, List<SyncEntityRecord>> {
        val data = linkedMapOf<String, List<SyncEntityRecord>>()

        data["sessions"] = db.sessionEntityDao().getAll().map { e ->
            rec(e.id, e.timestampMs) {
                put("id", e.id)
                put("dateKey", e.dateKey)
                put("minutes", e.minutes)
                put("subject", e.subject)
                put("mode", e.mode)
                put("timestampMs", e.timestampMs)
                put("questionsSolved", e.questionsSolved)
                put("mistakeNotes", stringListToJson(e.mistakeNotes))
            }
        }

        data["mistakes"] = db.mistakeEntityDao().getAll().map { e ->
            rec(e.id, e.timestampMs) {
                put("id", e.id)
                put("dateKey", e.dateKey)
                put("subject", e.subject)
                put("note", e.note)
                put("timestampMs", e.timestampMs)
                put("isResolved", e.isResolved)
                put("errorClass", e.errorClass)
                putNullable("photoPath", e.photoPath)
                putNullable("audioPath", e.audioPath)
                putNullable("pyqId", e.pyqId)
            }
        }

        data["pyq_attempts"] = db.pyqAttemptEntityDao().getAll().map { e ->
            rec(e.id, e.timestampMs) {
                put("id", e.id)
                put("questionId", e.questionId)
                put("subject", e.subject)
                put("chapter", e.chapter)
                put("correct", e.correct)
                put("timeMs", e.timeMs)
                put("timestampMs", e.timestampMs)
                putNullable("errorClass", e.errorClass)
                put("sourceScreen", e.sourceScreen)
            }
        }

        data["chapter_stats"] = db.chapterStatsDao().getAll().map { e ->
            val id = "${e.subject}::${e.chapter}"
            rec(id, e.lastUpdatedMs) {
                put("id", id)
                put("subject", e.subject)
                put("chapter", e.chapter)
                put("correctCount", e.correctCount)
                put("totalCount", e.totalCount)
                put("lastUpdatedMs", e.lastUpdatedMs)
            }
        }

        data["chapter_aliases"] = db.chapterAliasDao().getAll().map { e ->
            val id = "${e.subject}::${e.freeChapter}"
            rec(id, 0L) {
                put("id", id)
                put("subject", e.subject)
                put("freeChapter", e.freeChapter)
                put("canonicalChapterId", e.canonicalChapterId)
            }
        }

        data["syllabus_subjects"] = db.syllabusSubjectDao().getAll().map { e ->
            rec(e.id, 0L) {
                put("id", e.id)
                put("examId", e.examId)
                put("name", e.name)
                put("order", e.order)
            }
        }

        data["syllabus_chapters"] = db.syllabusChapterDao().getAll().map { e ->
            rec(e.id, 0L) {
                put("id", e.id)
                put("subjectId", e.subjectId)
                put("name", e.name)
                put("normalizedName", e.normalizedName)
                put("weight", e.weight.toDouble())
                put("order", e.order)
                put("classLevel", e.classLevel)
            }
        }

        data["syllabus_topics"] = db.syllabusTopicDao().getAll().map { e ->
            rec(e.id, 0L) {
                put("id", e.id)
                put("chapterId", e.chapterId)
                put("name", e.name)
                put("order", e.order)
            }
        }

        data["cards"] = db.cardEntityDao().getAll().map { e ->
            rec(e.id, e.updatedAt) {
                put("id", e.id)
                put("sourceType", e.sourceType)
                put("sourceId", e.sourceId)
                put("front", e.front)
                put("back", e.back)
                put("ease", e.ease.toDouble())
                put("reps", e.reps)
                put("interval", e.interval)
                put("dueAt", e.dueAt)
                put("lapses", e.lapses)
                put("stability", e.stability.toDouble())
                put("difficulty", e.difficulty.toDouble())
                put("createdAt", e.createdAt)
                put("updatedAt", e.updatedAt)
            }
        }

        data["formula_bank"] = db.formulaBankDao().getAll().map { e ->
            rec(e.id, e.createdAt) {
                put("id", e.id)
                put("subject", e.subject)
                put("chapter", e.chapter)
                put("formulaText", e.formulaText)
                put("sourceId", e.sourceId)
                put("createdAt", e.createdAt)
            }
        }

        val mockTests = db.mockTestDao().getAll()
        val mockTimestampById = mockTests.associate { it.id to (it.submittedAt ?: it.startedAt) }
        data["mock_tests"] = mockTests.map { e ->
            rec(e.id, e.submittedAt ?: e.startedAt) {
                put("id", e.id)
                put("name", e.name)
                put("examType", e.examType)
                put("durationMin", e.durationMin)
                put("questionIds", stringListToJson(e.questionIds))
                put("startedAt", e.startedAt)
                putNullable("submittedAt", e.submittedAt)
            }
        }

        data["mock_results"] = db.mockResultDao().getAll().map { e ->
            rec(e.id, mockTimestampById[e.mockTestId] ?: 0L) {
                put("id", e.id)
                put("mockTestId", e.mockTestId)
                put("totalScore", e.totalScore)
                put("maxScore", e.maxScore)
                put("perChapterJson", e.perChapterJson)
                put("wrongQuestionIds", stringListToJson(e.wrongQuestionIds))
                put("timePerQuestionJson", e.timePerQuestionJson)
            }
        }

        db.studentContextDao().get()?.let { e ->
            data["student_context"] = listOf(
                rec(e.id, e.refreshedAtMs) {
                    put("id", e.id)
                    put("json", e.json)
                    put("refreshedAtMs", e.refreshedAtMs)
                }
            )
        }

        data["session_templates"] = db.sessionTemplateDao().getAll().map { e ->
            rec(e.id, e.createdAt) {
                put("id", e.id)
                put("name", e.name)
                put("subject", e.subject)
                put("workMin", e.workMin)
                put("breakMin", e.breakMin)
                put("cycles", e.cycles)
                put("createdAt", e.createdAt)
            }
        }

        data["bookmarks"] = db.bookmarkDao().getAll().map { e ->
            rec(e.questionId, e.createdAtMs) {
                put("id", e.questionId)
                put("questionId", e.questionId)
                put("createdAtMs", e.createdAtMs)
            }
        }

        data["lecture_checkpoints"] = db.lectureCheckpointDao().getAll().map { e ->
            rec(e.id, e.timestampMs) {
                put("id", e.id)
                put("dateKey", e.dateKey)
                put("subject", e.subject)
                put("note", e.note)
                put("timestampMs", e.timestampMs)
            }
        }

        data["doubt_threads"] = db.doubtThreadDao().listThreads().map { e ->
            rec(e.id, e.lastMessageAt) {
                put("id", e.id)
                put("subject", e.subject)
                put("chapter", e.chapter)
                put("title", e.title)
                put("createdAt", e.createdAt)
                put("lastMessageAt", e.lastMessageAt)
            }
        }

        data["doubt_messages"] = db.doubtThreadDao().listAllMessages().map { e ->
            rec(e.id, e.timestampMs) {
                put("id", e.id)
                put("threadId", e.threadId)
                put("role", e.role)
                put("content", e.content)
                put("timestampMs", e.timestampMs)
            }
        }

        data["notebook_pages"] = db.notebookPageDao().listAll().map { e ->
            rec(e.id, e.savedAtMs) {
                put("id", e.id)
                put("subject", e.subject)
                putNullable("chapter", e.chapter)
                put("pageText", e.pageText)
                put("savedAtMs", e.savedAtMs)
                putNullable("sourceNoteId", e.sourceNoteId)
            }
        }

        data["definition_bank"] = db.definitionBankDao().listAll().map { e ->
            rec(e.id, e.createdAt) {
                put("id", e.id)
                put("term", e.term)
                put("definition", e.definition)
                put("subject", e.subject)
                putNullable("chapter", e.chapter)
                put("sourceType", e.sourceType)
                putNullable("sourceId", e.sourceId)
                put("createdAt", e.createdAt)
            }
        }

        data["lecture_recordings"] = db.lectureRecordingDao().listAll().map { e ->
            rec(e.id, e.createdAt) {
                put("id", e.id)
                putNullable("subject", e.subject)
                putNullable("chapter", e.chapter)
                put("audioPath", e.audioPath)
                put("durationMs", e.durationMs)
                putNullable("transcript", e.transcript)
                put("createdAt", e.createdAt)
            }
        }

        // N11: focus_goals (SharedPreferences-backed singleton matching SYNCED_DATA_KEYS)
        val focusPrefs = context.getSharedPreferences(SyncRepository.PREFS_FOCUS, Context.MODE_PRIVATE)
        val goalMinutes = focusPrefs.getInt(FocusGoalLogic.PREFS_KEY_MINUTES, FocusGoalLogic.DEFAULT_MINUTES)
        val goalMode = focusPrefs.getString(FocusGoalLogic.PREFS_KEY_MODE, FocusGoalLogic.MODE_ADAPTIVE)
            ?: FocusGoalLogic.MODE_ADAPTIVE
        data["focus_goals"] = listOf(
            rec("focus_goal_singleton", fallbackUpdatedAtMs) {
                put("id", "focus_goal_singleton")
                put("minutes", goalMinutes)
                put("mode", goalMode)
                put("updatedAtMs", fallbackUpdatedAtMs)
            }
        )

        // N12: Peer Study Pods tables
        data["peer_pods"] = db.peerPodDao().listAllPods().map { e ->
            rec(e.id, e.createdAt) {
                put("id", e.id)
                put("name", e.name)
                put("code", e.code)
                put("createdByUserId", e.createdByUserId)
                put("createdAt", e.createdAt)
                put("active", e.active)
            }
        }

        data["pod_memberships"] = db.peerPodDao().listAllMemberships().map { e ->
            val id = "${e.podId}::${e.userId}"
            rec(id, e.joinedAt) {
                put("id", id)
                put("podId", e.podId)
                put("userId", e.userId)
                put("displayName", e.displayName)
                put("joinedAt", e.joinedAt)
                put("streakDays", e.streakDays)
                put("minutesThisWeek", e.minutesThisWeek)
            }
        }

        data["pod_checkins"] = db.peerPodDao().listAllCheckIns().map { e ->
            rec(e.id, e.timestampMs) {
                put("id", e.id)
                put("podId", e.podId)
                put("userId", e.userId)
                put("dateKey", e.dateKey)
                put("minutes", e.minutes)
                put("questionsCount", e.questionsCount)
                put("timestampMs", e.timestampMs)
            }
        }

        data["body_checkins"] = db.bodyCheckInDao().listAll().map { e ->
            rec(e.date, e.checkedInAt) {
                put("date", e.date)
                put("sleepHrs", e.sleepHrs.toDouble())
                put("waterGlasses", e.waterGlasses)
                put("exerciseMin", e.exerciseMin)
                put("xpAwarded", e.xpAwarded)
                put("checkedInAt", e.checkedInAt)
            }
        }

        val deckDir = File(filesDir, DECKS_DIR_NAME)
        val deckRecords = deckDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".json.gz") }
            ?.sortedBy { it.name }
            ?.mapNotNull { file ->
                runCatching {
                    val b64 = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
                    rec(file.name, file.lastModified()) {
                        put("id", file.name)
                        put("fileName", file.name)
                        put("base64Gzip", b64)
                    }
                }.getOrNull()
            }
            .orEmpty()
        if (deckRecords.isNotEmpty()) {
            data[BUCKET_REVISION_DECKS] = deckRecords
        }

        return data
    }

    /**
     * Applies synced buckets into Room inside a single transaction (N3) and `filesDir/revision-decks/`.
     * When [replace] is true, ALL syncable tables are cleared before inserting (N13).
     * Optional [afterClearHook] is used by rollback tests to inject a mid-transaction failure.
     */
    suspend fun applyAll(
        context: Context,
        payload: SyncPayload,
        replace: Boolean = false,
        db: AppDatabase = (context.applicationContext as Application).container.database,
        filesDir: File = context.filesDir,
        afterClearHook: (() -> Unit)? = null
    ) {
        val buckets = payload.data

        db.withTransaction {
            if (replace) {
                clearAllSyncableTables(db)
                afterClearHook?.invoke()
            }

            buckets["sessions"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    SessionEntity(
                        id = o.optString("id", r.id),
                        dateKey = o.optString("dateKey"),
                        minutes = o.optInt("minutes"),
                        subject = o.optString("subject"),
                        mode = o.optString("mode"),
                        timestampMs = o.optLong("timestampMs", r.updatedAtMs),
                        questionsSolved = o.optInt("questionsSolved"),
                        mistakeNotes = jsonToStringList(o.optJSONArray("mistakeNotes"))
                    )
                }}
                if (entities.isNotEmpty()) db.sessionEntityDao().insertAll(entities)
            }

            buckets["mistakes"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    MistakeEntity(
                        id = o.optString("id", r.id),
                        dateKey = o.optString("dateKey"),
                        subject = o.optString("subject"),
                        note = o.optString("note"),
                        timestampMs = o.optLong("timestampMs", r.updatedAtMs),
                        isResolved = o.optBoolean("isResolved"),
                        errorClass = o.optString("errorClass"),
                        photoPath = o.optNullableString("photoPath"),
                        audioPath = o.optNullableString("audioPath"),
                        pyqId = o.optNullableString("pyqId")
                    )
                }}
                if (entities.isNotEmpty()) db.mistakeEntityDao().insertAll(entities)
            }

            buckets["pyq_attempts"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    PyqAttemptEntity(
                        id = o.optString("id", r.id),
                        questionId = o.optString("questionId"),
                        subject = o.optString("subject"),
                        chapter = o.optString("chapter"),
                        correct = o.optBoolean("correct"),
                        timeMs = o.optLong("timeMs"),
                        timestampMs = o.optLong("timestampMs", r.updatedAtMs),
                        errorClass = o.optNullableString("errorClass"),
                        sourceScreen = o.optString("sourceScreen")
                    )
                }}
                if (entities.isNotEmpty()) db.pyqAttemptEntityDao().insertAll(entities)
            }

            buckets["chapter_stats"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    ChapterStatsEntity(
                        subject = o.optString("subject"),
                        chapter = o.optString("chapter"),
                        correctCount = o.optInt("correctCount"),
                        totalCount = o.optInt("totalCount"),
                        lastUpdatedMs = o.optLong("lastUpdatedMs", r.updatedAtMs)
                    )
                }}
                if (entities.isNotEmpty()) db.chapterStatsDao().upsertAll(entities)
            }

            buckets["chapter_aliases"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    ChapterAliasEntity(
                        subject = o.optString("subject"),
                        freeChapter = o.optString("freeChapter"),
                        canonicalChapterId = o.optString("canonicalChapterId")
                    )
                }}
                if (entities.isNotEmpty()) db.chapterAliasDao().upsertAll(entities)
            }

            buckets["syllabus_subjects"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    SyllabusSubjectEntity(
                        id = o.optString("id", r.id),
                        examId = o.optString("examId"),
                        name = o.optString("name"),
                        order = o.optInt("order")
                    )
                }}
                if (entities.isNotEmpty()) db.syllabusSubjectDao().insertAll(entities)
            }

            buckets["syllabus_chapters"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    SyllabusChapterEntity(
                        id = o.optString("id", r.id),
                        subjectId = o.optString("subjectId"),
                        name = o.optString("name"),
                        normalizedName = o.optString("normalizedName"),
                        weight = o.optDouble("weight", 1.0).toFloat(),
                        order = o.optInt("order"),
                        classLevel = o.optString("classLevel", "").ifBlank {
                            app.omkar.lockedin.data.ChapterClassCatalog.classLevelForId(o.optString("id", r.id))
                        }
                    )
                }}
                if (entities.isNotEmpty()) db.syllabusChapterDao().insertAll(entities)
            }

            buckets["syllabus_topics"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    SyllabusTopicEntity(
                        id = o.optString("id", r.id),
                        chapterId = o.optString("chapterId"),
                        name = o.optString("name"),
                        order = o.optInt("order")
                    )
                }}
                if (entities.isNotEmpty()) db.syllabusTopicDao().insertAll(entities)
            }

            buckets["cards"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    CardEntity(
                        id = o.optString("id", r.id),
                        sourceType = o.optString("sourceType"),
                        sourceId = o.optString("sourceId"),
                        front = o.optString("front"),
                        back = o.optString("back"),
                        ease = o.optDouble("ease", 2.5).toFloat(),
                        reps = o.optInt("reps"),
                        interval = o.optInt("interval"),
                        dueAt = o.optLong("dueAt"),
                        lapses = o.optInt("lapses"),
                        stability = o.optDouble("stability", 0.0).toFloat(),
                        difficulty = o.optDouble("difficulty", 0.0).toFloat(),
                        createdAt = o.optLong("createdAt"),
                        updatedAt = o.optLong("updatedAt", r.updatedAtMs)
                    )
                }}
                if (entities.isNotEmpty()) db.cardEntityDao().insertAll(entities)
            }

            buckets["formula_bank"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    FormulaBankEntryEntity(
                        id = o.optString("id", r.id),
                        subject = o.optString("subject"),
                        chapter = o.optString("chapter"),
                        formulaText = o.optString("formulaText"),
                        sourceId = o.optString("sourceId"),
                        createdAt = o.optLong("createdAt", r.updatedAtMs)
                    )
                }}
                if (entities.isNotEmpty()) db.formulaBankDao().upsertAll(entities)
            }

            buckets["mock_tests"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    MockTestEntity(
                        id = o.optString("id", r.id),
                        name = o.optString("name"),
                        examType = o.optString("examType"),
                        durationMin = o.optInt("durationMin"),
                        questionIds = jsonToStringList(o.optJSONArray("questionIds")),
                        startedAt = o.optLong("startedAt"),
                        submittedAt = if (o.isNull("submittedAt") || !o.has("submittedAt")) null else o.optLong("submittedAt")
                    )
                }}
                if (entities.isNotEmpty()) db.mockTestDao().insertAll(entities)
            }

            buckets["mock_results"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    MockResultEntity(
                        id = o.optString("id", r.id),
                        mockTestId = o.optString("mockTestId"),
                        totalScore = o.optInt("totalScore"),
                        maxScore = o.optInt("maxScore"),
                        perChapterJson = o.optString("perChapterJson"),
                        wrongQuestionIds = jsonToStringList(o.optJSONArray("wrongQuestionIds")),
                        timePerQuestionJson = o.optString("timePerQuestionJson")
                    )
                }}
                if (entities.isNotEmpty()) db.mockResultDao().insertAll(entities)
            }

            buckets["student_context"]?.firstOrNull()?.let { r ->
                parseObj(r)?.let { o ->
                    db.studentContextDao().upsert(
                        StudentContextEntity(
                            id = o.optString("id", "singleton"),
                            json = o.optString("json"),
                            refreshedAtMs = o.optLong("refreshedAtMs", r.updatedAtMs)
                        )
                    )
                }
            }

            buckets["session_templates"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    SessionTemplateEntity(
                        id = o.optString("id", r.id),
                        name = o.optString("name"),
                        subject = o.optString("subject"),
                        workMin = o.optInt("workMin"),
                        breakMin = o.optInt("breakMin"),
                        cycles = o.optInt("cycles"),
                        createdAt = o.optLong("createdAt", r.updatedAtMs)
                    )
                }}
                if (entities.isNotEmpty()) db.sessionTemplateDao().upsertAll(entities)
            }

            buckets["bookmarks"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    BookmarkEntity(
                        questionId = o.optString("questionId", r.id),
                        createdAtMs = o.optLong("createdAtMs", r.updatedAtMs)
                    )
                }}
                if (entities.isNotEmpty()) db.bookmarkDao().upsertAll(entities)
            }

            buckets["lecture_checkpoints"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    LectureCheckpointEntity(
                        id = o.optString("id", r.id),
                        dateKey = o.optString("dateKey"),
                        subject = o.optString("subject"),
                        note = o.optString("note"),
                        timestampMs = o.optLong("timestampMs", r.updatedAtMs)
                    )
                }}
                if (entities.isNotEmpty()) db.lectureCheckpointDao().upsertAll(entities)
            }

            buckets["doubt_threads"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    DoubtThreadEntity(
                        id = o.optString("id", r.id),
                        subject = o.optString("subject"),
                        chapter = o.optString("chapter"),
                        title = o.optString("title"),
                        createdAt = o.optLong("createdAt"),
                        lastMessageAt = o.optLong("lastMessageAt", r.updatedAtMs)
                    )
                }}
                if (entities.isNotEmpty()) db.doubtThreadDao().upsertThreads(entities)
            }

            buckets["doubt_messages"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    DoubtMessageEntity(
                        id = o.optString("id", r.id),
                        threadId = o.optString("threadId"),
                        role = o.optString("role"),
                        content = o.optString("content"),
                        timestampMs = o.optLong("timestampMs", r.updatedAtMs)
                    )
                }}
                if (entities.isNotEmpty()) db.doubtThreadDao().insertMessages(entities)
            }

            buckets["notebook_pages"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    NotebookPageEntity(
                        id = o.optString("id", r.id),
                        subject = o.optString("subject"),
                        chapter = o.optNullableString("chapter"),
                        pageText = o.optString("pageText"),
                        savedAtMs = o.optLong("savedAtMs", r.updatedAtMs),
                        sourceNoteId = o.optNullableString("sourceNoteId")
                    )
                }}
                if (entities.isNotEmpty()) db.notebookPageDao().upsertAll(entities)
            }

            buckets["definition_bank"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    DefinitionEntity(
                        id = o.optString("id", r.id),
                        term = o.optString("term"),
                        definition = o.optString("definition"),
                        subject = o.optString("subject"),
                        chapter = o.optNullableString("chapter"),
                        sourceType = o.optString("sourceType"),
                        sourceId = o.optNullableString("sourceId"),
                        createdAt = o.optLong("createdAt", r.updatedAtMs)
                    )
                }}
                if (entities.isNotEmpty()) db.definitionBankDao().upsertAll(entities)
            }

            buckets["lecture_recordings"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    LectureRecordingEntity(
                        id = o.optString("id", r.id),
                        subject = o.optNullableString("subject"),
                        chapter = o.optNullableString("chapter"),
                        audioPath = o.optString("audioPath"),
                        durationMs = o.optLong("durationMs"),
                        transcript = o.optNullableString("transcript"),
                        createdAt = o.optLong("createdAt", r.updatedAtMs)
                    )
                }}
                if (entities.isNotEmpty()) db.lectureRecordingDao().upsertAll(entities)
            }

            // N12: Peer Study Pods tables
            buckets["peer_pods"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    PeerPodEntity(
                        id = o.optString("id", r.id),
                        name = o.optString("name"),
                        code = o.optString("code"),
                        createdByUserId = o.optString("createdByUserId"),
                        createdAt = o.optLong("createdAt", r.updatedAtMs),
                        active = o.optBoolean("active", true)
                    )
                }}
                if (entities.isNotEmpty()) db.peerPodDao().upsertPods(entities)
            }

            buckets["pod_memberships"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    PodMembershipEntity(
                        podId = o.optString("podId"),
                        userId = o.optString("userId"),
                        displayName = o.optString("displayName"),
                        joinedAt = o.optLong("joinedAt", r.updatedAtMs),
                        streakDays = o.optInt("streakDays", 0),
                        minutesThisWeek = o.optInt("minutesThisWeek", 0)
                    )
                }}
                if (entities.isNotEmpty()) db.peerPodDao().upsertMemberships(entities)
            }

            buckets["pod_checkins"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    PodCheckInEntity(
                        id = o.optString("id", r.id),
                        podId = o.optString("podId"),
                        userId = o.optString("userId"),
                        dateKey = o.optString("dateKey"),
                        minutes = o.optInt("minutes", 0),
                        questionsCount = o.optInt("questionsCount", 0),
                        timestampMs = o.optLong("timestampMs", r.updatedAtMs)
                    )
                }}
                if (entities.isNotEmpty()) db.peerPodDao().upsertCheckIns(entities)
            }

            buckets["body_checkins"]?.let { list ->
                val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                    val date = o.optString("date", r.id)
                    if (date.isBlank()) null else BodyCheckInEntity(
                        date = date,
                        sleepHrs = o.optDouble("sleepHrs", 0.0).toFloat(),
                        waterGlasses = o.optInt("waterGlasses", 0),
                        exerciseMin = o.optInt("exerciseMin", 0),
                        xpAwarded = o.optInt("xpAwarded", 0),
                        checkedInAt = o.optLong("checkedInAt", r.updatedAtMs)
                    )
                }}
                if (entities.isNotEmpty()) db.bodyCheckInDao().upsertAll(entities)
            }
        }

        // N11: apply focus_goals singleton to SharedPreferences after DB tx succeeds.
        buckets["focus_goals"]?.firstOrNull()?.let { r ->
            parseObj(r)?.let { o ->
                val minutes = FocusGoalLogic.sanitizeTarget(o.optInt("minutes", FocusGoalLogic.DEFAULT_MINUTES))
                val mode = o.optString("mode", FocusGoalLogic.MODE_ADAPTIVE)
                context.getSharedPreferences(SyncRepository.PREFS_FOCUS, Context.MODE_PRIVATE).edit {
                    putInt(FocusGoalLogic.PREFS_KEY_MINUTES, minutes)
                    putString(FocusGoalLogic.PREFS_KEY_MODE, mode)
                }
            }
        }

        val deckList = buckets[BUCKET_REVISION_DECKS]
        if (deckList != null) {
            val deckDir = File(filesDir, DECKS_DIR_NAME).apply { mkdirs() }
            if (replace) {
                deckDir.listFiles()?.filter { it.name.endsWith(".json.gz") }?.forEach { it.delete() }
            }
            for (r in deckList) {
                val o = parseObj(r) ?: continue
                val fileName = o.optString("fileName", r.id)
                if (!fileName.endsWith(".json.gz") || fileName.contains('/') || fileName.contains("..")) continue
                val b64 = o.optString("base64Gzip")
                if (b64.isBlank()) continue
                val bytes = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull() ?: continue
                val target = File(deckDir, fileName)
                val tmp = File(deckDir, "$fileName.tmp")
                val bak = File(deckDir, "$fileName.bak")
                runCatching {
                    FileOutputStream(tmp).use { fos ->
                        fos.write(bytes)
                        fos.fd.sync()
                    }
                    if (target.exists()) target.copyTo(bak, overwrite = true)
                    if (!tmp.renameTo(target)) {
                        tmp.copyTo(target, overwrite = true)
                        tmp.delete()
                    }
                }
            }
        }
    }

    private suspend fun clearAllSyncableTables(db: AppDatabase) {
        db.sessionEntityDao().clear()
        db.mistakeEntityDao().clear()
        db.pyqAttemptEntityDao().clear()
        db.chapterStatsDao().clear()
        db.chapterAliasDao().deleteAll()
        db.syllabusTopicDao().deleteAll()
        db.syllabusChapterDao().deleteAll()
        db.syllabusSubjectDao().deleteAll()
        db.cardEntityDao().clear()
        db.formulaBankDao().clear()
        db.mockResultDao().clear()
        db.mockTestDao().clear()
        db.studentContextDao().clear()
        db.sessionTemplateDao().clear()
        db.bookmarkDao().clear()
        db.lectureCheckpointDao().clear()
        db.doubtThreadDao().clearMessages()
        db.doubtThreadDao().clearThreads()
        db.notebookPageDao().clear()
        db.definitionBankDao().clear()
        db.lectureRecordingDao().clear()
        db.peerPodDao().clearCheckIns()
        db.peerPodDao().clearMemberships()
        db.peerPodDao().clearPods()
    }

    private fun rec(id: String, updatedAtMs: Long, block: JSONObject.() -> Unit): SyncEntityRecord =
        SyncEntityRecord(
            id = id,
            updatedAtMs = updatedAtMs,
            payloadJson = JSONObject().apply(block).toString()
        )

    private fun parseObj(r: SyncEntityRecord): JSONObject? =
        runCatching { JSONObject(r.payloadJson) }.getOrNull()

    private fun JSONObject.putNullable(key: String, value: Any?) {
        if (value == null) put(key, JSONObject.NULL) else put(key, value)
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }

    private fun stringListToJson(list: List<String>): JSONArray = JSONArray().apply {
        list.forEach { put(it) }
    }

    private fun jsonToStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i -> arr.optString(i) }
    }
}
