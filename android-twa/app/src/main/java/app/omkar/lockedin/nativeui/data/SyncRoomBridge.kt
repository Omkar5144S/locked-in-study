package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.util.Base64
import app.omkar.lockedin.data.db.AppDatabase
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
            rec(id, fallbackUpdatedAtMs) {
                put("id", id)
                put("subject", e.subject)
                put("freeChapter", e.freeChapter)
                put("canonicalChapterId", e.canonicalChapterId)
            }
        }

        data["syllabus_subjects"] = db.syllabusSubjectDao().getAll().map { e ->
            rec(e.id, fallbackUpdatedAtMs) {
                put("id", e.id)
                put("examId", e.examId)
                put("name", e.name)
                put("order", e.order)
            }
        }

        data["syllabus_chapters"] = db.syllabusChapterDao().getAll().map { e ->
            rec(e.id, fallbackUpdatedAtMs) {
                put("id", e.id)
                put("subjectId", e.subjectId)
                put("name", e.name)
                put("normalizedName", e.normalizedName)
                put("weight", e.weight.toDouble())
                put("order", e.order)
            }
        }

        data["syllabus_topics"] = db.syllabusTopicDao().getAll().map { e ->
            rec(e.id, fallbackUpdatedAtMs) {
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

        data["mock_tests"] = db.mockTestDao().getAll().map { e ->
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
            rec(e.id, fallbackUpdatedAtMs) {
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
     * Applies synced buckets into Room and `filesDir/revision-decks/`.
     * When [replace] is true, each present table is cleared before inserting.
     */
    suspend fun applyAll(
        context: Context,
        payload: SyncPayload,
        replace: Boolean = false,
        db: AppDatabase = (context.applicationContext as Application).container.database,
        filesDir: File = context.filesDir
    ) {
        val buckets = payload.data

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
            if (replace) db.sessionEntityDao().clear()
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
            if (replace) db.mistakeEntityDao().clear()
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
            if (replace) db.pyqAttemptEntityDao().clear()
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
            if (replace) db.chapterStatsDao().clear()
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
            if (replace) db.chapterAliasDao().deleteAll()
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
            if (replace) db.syllabusSubjectDao().deleteAll()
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
                    order = o.optInt("order")
                )
            }}
            if (replace) db.syllabusChapterDao().deleteAll()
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
            if (replace) db.syllabusTopicDao().deleteAll()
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
            if (replace) db.cardEntityDao().clear()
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
            if (replace) db.formulaBankDao().clear()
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
            if (replace) db.mockTestDao().clear()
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
            if (replace) db.mockResultDao().clear()
            if (entities.isNotEmpty()) db.mockResultDao().insertAll(entities)
        }

        buckets["student_context"]?.firstOrNull()?.let { r ->
            parseObj(r)?.let { o ->
                if (replace) db.studentContextDao().clear()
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
            if (replace) db.sessionTemplateDao().clear()
            if (entities.isNotEmpty()) db.sessionTemplateDao().upsertAll(entities)
        }

        buckets["bookmarks"]?.let { list ->
            val entities = list.mapNotNull { r -> parseObj(r)?.let { o ->
                BookmarkEntity(
                    questionId = o.optString("questionId", r.id),
                    createdAtMs = o.optLong("createdAtMs", r.updatedAtMs)
                )
            }}
            if (replace) db.bookmarkDao().clear()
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
            if (replace) db.lectureCheckpointDao().clear()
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
            if (replace) db.doubtThreadDao().clearThreads()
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
            if (replace) db.doubtThreadDao().clearMessages()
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
            if (replace) db.notebookPageDao().clear()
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
            if (replace) db.definitionBankDao().clear()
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
            if (replace) db.lectureRecordingDao().clear()
            if (entities.isNotEmpty()) db.lectureRecordingDao().upsertAll(entities)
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
