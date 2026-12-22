package app.omkar.lockedin.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.room.withTransaction
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.ChapterStatsEntity
import app.omkar.lockedin.data.db.MistakeEntity
import app.omkar.lockedin.data.db.SessionEntity
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class MigrationReport(
    val skippedAlreadyDone: Boolean = false,
    val migratedBlobs: List<String> = emptyList(),
    val failedBlobs: List<String> = emptyList(),
    val sessionRows: Int = 0,
    val mistakeRows: Int = 0,
    val parsedEntryCounts: Map<String, Int> = emptyMap(),
    val rowLimitExceeded: List<String> = emptyList(),
    val chapterStatsRows: Int = 0,
    val skippedAlreadyDoneV2: Boolean = false
)

/**
 * One-shot migration of existing SharedPreferences study history into Room.
 *
 * SharedPreferences remains the live write path in Phase 1 (dual-write/legacy
 * compatibility with AccountSyncManager), and no existing SP blob is deleted.
 */
object StorageMigrator {
    const val TAG = "StorageMigrator"
    const val PREFS_MAIN = "lockedin_native_prefs"
    const val PREFS_PYQ = "pyq_bank_prefs"

    const val KEY_MIGRATION_DONE = "migration_v1_done"
    const val PER_BLOB_FLAG_PREFIX = "migration_v1_done_"

    const val KEY_MIGRATION_V2_DONE = "migration_v2_done"
    const val PER_BLOB_V2_FLAG_PREFIX = "migration_v2_done_"
    const val BLOB_V2_STATS = "stats_json"

    const val BLOB_STUDY_SESSIONS = "study_sessions_json"
    const val BLOB_POWER_BREAKS = "power_break_sessions_json"
    const val BLOB_LECTURE_CHECKPOINTS = "lecture_checkpoints_json"
    const val BLOB_STATS = "stats_json"
    const val BLOB_BOOKMARKS = "bookmarks_json"

    const val MAX_ROWS_PER_BLOB = 100

    fun flagKey(blobName: String): String = PER_BLOB_FLAG_PREFIX + blobName

    fun v2FlagKey(blobName: String): String = PER_BLOB_V2_FLAG_PREFIX + blobName

    /**
     * Starts the migration on an application-scoped IO coroutine. Called from
     * Application.onCreate after CrashLogger.install; never blocks onCreate.
     */
    @JvmStatic
    fun start(context: Context) {
        val appContext = context.applicationContext ?: return
        val app = appContext as? app.omkar.lockedin.Application ?: return
        val container = app.getContainer()
        container.applicationScope.launch {
            runCatching { migrate(appContext, container.database) }
                .onFailure { Log.e(TAG, "Storage migration failed", it) }
        }
    }

    suspend fun migrate(
        context: Context,
        database: AppDatabase,
        questions: List<app.omkar.lockedin.nativeui.data.PyqQuestion>? = null
    ): MigrationReport =
        withContext(Dispatchers.IO) {
            val appContext = context.applicationContext
            val mainPrefs = appContext.getSharedPreferences(PREFS_MAIN, Context.MODE_PRIVATE)
            val pyqPrefs = appContext.getSharedPreferences(PREFS_PYQ, Context.MODE_PRIVATE)

            if (mainPrefs.getBoolean(KEY_MIGRATION_DONE, false)) {
                Log.i(TAG, "already migrated")
                var v2Rows = 0
                var v2Skipped = false
                // Do not swallow fatal Errors (e.g. missing native libs) — only recoverable Exceptions.
                try {
                    val v2 = migrateV2(appContext, database, questions)
                    v2Rows = v2.rows
                    v2Skipped = v2.skippedAlreadyDone
                } catch (e: Exception) {
                    Log.e(TAG, "Migration v2 failed", e)
                }
                return@withContext MigrationReport(
                    skippedAlreadyDone = true,
                    chapterStatsRows = v2Rows,
                    skippedAlreadyDoneV2 = v2Skipped
                )
            }

            val migrated = mutableListOf<String>()
            val failed = mutableListOf<String>()
            val overLimit = mutableListOf<String>()
            val parsedCounts = linkedMapOf<String, Int>()
            var sessionRows = 0
            var mistakeRows = 0

            suspend fun handleBlob(
                blobName: String,
                raw: String?,
                action: suspend () -> BlobResult
            ) {
                val blobFlag = flagKey(blobName)
                if (mainPrefs.getBoolean(blobFlag, false)) {
                    Log.i(TAG, "Blob $blobName already migrated")
                    return
                }
                if (raw.isNullOrBlank()) {
                    mainPrefs.edit().putBoolean(blobFlag, true).commit()
                    migrated.add(blobName)
                    parsedCounts[blobName] = 0
                    return
                }
                try {
                    val result = action()
                    parsedCounts[blobName] = result.entries
                    sessionRows += result.sessions
                    mistakeRows += result.mistakes
                    mainPrefs.edit().putBoolean(blobFlag, true).commit()
                    migrated.add(blobName)
                    Log.i(
                        TAG,
                        "Migrated blob $blobName: entries=${result.entries}, " +
                            "sessions=${result.sessions}, mistakes=${result.mistakes}"
                    )
                } catch (e: RowLimitExceededException) {
                    overLimit.add(blobName)
                    failed.add(blobName)
                    Log.e(
                        TAG,
                        "Blob $blobName exceeds $MAX_ROWS_PER_BLOB rows; not migrating (${e.message})"
                    )
                } catch (e: Exception) {
                    failed.add(blobName)
                    Log.e(TAG, "Skipping corrupt/unparseable blob $blobName; will retry later", e)
                }
            }

            val studyRaw = mainPrefs.getString(BLOB_STUDY_SESSIONS, null)
            handleBlob(BLOB_STUDY_SESSIONS, studyRaw) {
                migrateStudySessions(appContext, database, studyRaw)
            }

            val powerBreaksRaw = mainPrefs.getString(BLOB_POWER_BREAKS, null)
            handleBlob(BLOB_POWER_BREAKS, powerBreaksRaw) {
                migratePowerBreaks(database, powerBreaksRaw)
            }

            val checkpointsRaw = mainPrefs.getString(BLOB_LECTURE_CHECKPOINTS, null)
            handleBlob(BLOB_LECTURE_CHECKPOINTS, checkpointsRaw) {
                validateLectureCheckpoints(checkpointsRaw)
            }

            val statsRaw = readPyqOrMain(prefsFor = pyqPrefs, fallback = mainPrefs, key = BLOB_STATS)
            handleBlob(BLOB_STATS, statsRaw) {
                validateStats(statsRaw)
            }

            val bookmarksRaw = readPyqOrMain(prefsFor = pyqPrefs, fallback = mainPrefs, key = BLOB_BOOKMARKS)
            handleBlob(BLOB_BOOKMARKS, bookmarksRaw) {
                validateBookmarks(bookmarksRaw)
            }

            val complete = failed.isEmpty()
            if (complete) {
                mainPrefs.edit().putBoolean(KEY_MIGRATION_DONE, true).commit()
            }

            var v2Rows = 0
            var v2Skipped = false
            // Do not swallow fatal Errors — only recoverable Exceptions.
            try {
                val v2 = migrateV2(appContext, database, questions)
                v2Rows = v2.rows
                v2Skipped = v2.skippedAlreadyDone
            } catch (e: Exception) {
                Log.e(TAG, "Migration v2 failed", e)
            }

            Log.i(
                TAG,
                "Migration row counts: sessions=$sessionRows, mistakes=$mistakeRows, " +
                    "chapterStats=$v2Rows, pyqAttempts=0, cards=0, syllabusSubjects=0, " +
                    "syllabusChapters=0, syllabusTopics=0, mockTests=0, mockResults=0"
            )
            if (!complete) {
                Log.w(TAG, "Migration incomplete; failed blobs=$failed (will retry on next launch)")
            }

            MigrationReport(
                skippedAlreadyDone = false,
                migratedBlobs = migrated,
                failedBlobs = failed,
                sessionRows = sessionRows,
                mistakeRows = mistakeRows,
                parsedEntryCounts = parsedCounts,
                rowLimitExceeded = overLimit,
                chapterStatsRows = v2Rows,
                skippedAlreadyDoneV2 = v2Skipped
            )
        }

    data class V2Report(
        val skippedAlreadyDone: Boolean = false,
        val rows: Int = 0,
        val skippedQuestionIds: Int = 0,
        val bankUnavailable: Boolean = false
    )

    /**
     * v2: migrates legacy stats_json (per-question aggregate `{id: {a, c}}`)
     * into ChapterStatsEntity by joining question ids against the bundled PYQ
     * bank. Gated on `migration_v2_done` + per-blob
     * `migration_v2_done_stats_json`; idempotent (absolute upsert); preserves
     * stats_json. [questions] is injectable for tests; null loads bundled bank.
     */
    suspend fun migrateV2(
        context: Context,
        database: AppDatabase,
        questions: List<app.omkar.lockedin.nativeui.data.PyqQuestion>? = null
    ): V2Report = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val mainPrefs = appContext.getSharedPreferences(PREFS_MAIN, Context.MODE_PRIVATE)
        val pyqPrefs = appContext.getSharedPreferences(PREFS_PYQ, Context.MODE_PRIVATE)

        if (mainPrefs.getBoolean(KEY_MIGRATION_V2_DONE, false)) {
            Log.i(TAG, "v2 already migrated")
            return@withContext V2Report(skippedAlreadyDone = true)
        }
        val blobFlag = v2FlagKey(BLOB_V2_STATS)
        if (mainPrefs.getBoolean(blobFlag, false)) {
            markV2Done(mainPrefs, blobFlag)
            return@withContext V2Report(skippedAlreadyDone = true)
        }

        val statsRaw = readPyqOrMain(pyqPrefs, mainPrefs, BLOB_V2_STATS)
        if (statsRaw.isNullOrBlank()) {
            markV2Done(mainPrefs, blobFlag)
            Log.i(TAG, "Migrated blob $BLOB_V2_STATS (v2): entries=0, chapterRows=0")
            return@withContext V2Report()
        }

        val root = try {
            JSONObject(statsRaw)
        } catch (e: Exception) {
            Log.e(TAG, "Skipping corrupt stats_json for v2; will retry later", e)
            return@withContext V2Report()
        }

        val parsed = parseAttemptStats(root) ?: return@withContext V2Report()
        if (parsed.isEmpty()) {
            markV2Done(mainPrefs, blobFlag)
            return@withContext V2Report()
        }

        val bank = questions ?: runCatching {
            app.omkar.lockedin.nativeui.data.PyqBankStore.loadBundled(appContext)
        }.getOrDefault(emptyList())
        if (bank.isEmpty()) {
            Log.w(TAG, "Bundled PYQ bank unavailable; v2 chapter stats migration deferred")
            return@withContext V2Report(bankUnavailable = true)
        }

        val (rows, skippedQuestionIds) =
            chapterStatsFromStatsJson(parsed, bank, System.currentTimeMillis())
        if (rows.isNotEmpty()) {
            database.chapterStatsDao().upsertAll(rows)
        }
        markV2Done(mainPrefs, blobFlag)
        Log.i(
            TAG,
            "Migrated blob $BLOB_V2_STATS (v2): entries=${parsed.size}, chapterRows=${rows.size}, " +
                "skippedQuestionIds=$skippedQuestionIds"
        )
        V2Report(rows = rows.size, skippedQuestionIds = skippedQuestionIds)
    }

    /** Persists the v2 completion flags synchronously (commit, like v1). */
    private fun markV2Done(mainPrefs: SharedPreferences, blobFlag: String) {
        mainPrefs.edit()
            .putBoolean(blobFlag, true)
            .putBoolean(KEY_MIGRATION_V2_DONE, true)
            .commit()
    }

    /** Parses stats_json into questionId -> (attempted, correct); null if corrupt. */
    internal fun parseAttemptStats(root: JSONObject): Map<String, Pair<Int, Int>>? {
        return try {
            val parsed = linkedMapOf<String, Pair<Int, Int>>()
            val ids = root.keys()
            while (ids.hasNext()) {
                val id = ids.next()
                val item = root.optJSONObject(id) ?: continue
                val attempted = item.optInt("a", 0).coerceAtLeast(0)
                val correct = item.optInt("c", 0).coerceAtLeast(0)
                if (attempted <= 0) continue
                parsed[id] = attempted to correct
            }
            parsed
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Joins per-question stats against the bundled bank and sums per
     * (subject, chapter). Returns (rows, skippedUnknownQuestionIds).
     */
    internal fun chapterStatsFromStatsJson(
        parsed: Map<String, Pair<Int, Int>>,
        bank: List<app.omkar.lockedin.nativeui.data.PyqQuestion>,
        nowMs: Long
    ): Pair<List<ChapterStatsEntity>, Int> {
        val byId = bank.associateBy { it.id }
        val grouped = linkedMapOf<Pair<String, String>, IntArray>()
        var skippedQuestionIds = 0
        for ((id, counts) in parsed) {
            val q = byId[id]
            if (q == null) {
                skippedQuestionIds++
                continue
            }
            val key = q.subject to q.chapter
            val acc = grouped.getOrPut(key) { intArrayOf(0, 0) }
            acc[0] += counts.second // correct
            acc[1] += counts.first // attempted
        }
        val rows = grouped.map { (key, acc) ->
            ChapterStatsEntity(
                subject = key.first,
                chapter = key.second,
                correctCount = acc[0],
                totalCount = acc[1],
                lastUpdatedMs = nowMs
            )
        }
        return rows to skippedQuestionIds
    }

    private fun readPyqOrMain(
        prefsFor: SharedPreferences,
        fallback: SharedPreferences,
        key: String
    ): String? = prefsFor.getString(key, null) ?: fallback.getString(key, null)

    private data class BlobResult(
        val entries: Int,
        val sessions: Int = 0,
        val mistakes: Int = 0
    )

    private class RowLimitExceededException(message: String) : Exception(message)

    private suspend fun migrateStudySessions(
        context: Context,
        database: AppDatabase,
        raw: String?
    ): BlobResult {
        if (raw.isNullOrBlank()) return BlobResult(entries = 0)
        val root = JSONObject(raw)
        val sessions = mutableListOf<SessionEntity>()
        val mistakes = mutableListOf<MistakeEntity>()
        val resolvedKeys = StudyHistoryStore.getResolvedMistakeKeys(context)
        val mediaMap = StudyHistoryStore.getMistakeMediaMap(context)

        val dates = root.keys()
        while (dates.hasNext()) {
            val dateKey = dates.next()
            val arr = root.optJSONArray(dateKey)
                ?: throw JSONException("Expected session array for dateKey=$dateKey")
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i)
                    ?: throw JSONException("Expected session object at $dateKey[$i]")
                val timestampMs = item.optLong("timestampMs", 0L)
                val subject = item.optString("subject", "").trim().ifBlank { "General" }
                val notes = readNoteList(item)
                val sessionId = item.optString("id", "").trim().ifBlank { "$dateKey-$i" }

                sessions.add(
                    SessionEntity(
                        id = sessionId,
                        dateKey = dateKey,
                        minutes = item.optInt("minutes", 0).coerceAtLeast(0),
                        subject = subject,
                        mode = item.optString("mode", "Focus").ifBlank { "Focus" },
                        timestampMs = timestampMs,
                        questionsSolved = item.optInt("questionsSolved", 0).coerceAtLeast(0),
                        mistakeNotes = notes
                    )
                )

                for (note in notes) {
                    val key = StudyHistoryStore.mistakeEntryKey(dateKey, timestampMs, note)
                    val (errorClass, _) = StudyHistoryStore.parseMistakeErrorClass(note)
                    val media = mediaMap[key]
                    mistakes.add(
                        MistakeEntity(
                            id = key,
                            dateKey = dateKey,
                            subject = subject,
                            note = note,
                            timestampMs = timestampMs,
                            isResolved = key in resolvedKeys,
                            errorClass = errorClass.name,
                            photoPath = media?.photoPath,
                            audioPath = media?.audioPath,
                            pyqId = null
                        )
                    )
                }
            }
        }

        val totalRows = sessions.size + mistakes.size
        if (totalRows > MAX_ROWS_PER_BLOB) {
            throw RowLimitExceededException("sessions=${sessions.size}, mistakes=${mistakes.size}")
        }

        if (sessions.isNotEmpty() || mistakes.isNotEmpty()) {
            database.withTransaction {
                if (sessions.isNotEmpty()) database.sessionEntityDao().insertAll(sessions)
                if (mistakes.isNotEmpty()) database.mistakeEntityDao().insertAll(mistakes)
            }
        }
        return BlobResult(
            entries = sessions.size,
            sessions = sessions.size,
            mistakes = mistakes.size
        )
    }

    private suspend fun migratePowerBreaks(
        database: AppDatabase,
        raw: String?
    ): BlobResult {
        if (raw.isNullOrBlank()) return BlobResult(entries = 0)
        val root = JSONObject(raw)
        val sessions = mutableListOf<SessionEntity>()

        val dates = root.keys()
        while (dates.hasNext()) {
            val dateKey = dates.next()
            val arr = root.optJSONArray(dateKey)
                ?: throw JSONException("Expected power-break array for dateKey=$dateKey")
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i)
                    ?: throw JSONException("Expected power-break object at $dateKey[$i]")
                val sessionId = item.optString("id", "").trim().ifBlank { "brk_$dateKey-$i" }
                sessions.add(
                    SessionEntity(
                        id = sessionId,
                        dateKey = dateKey,
                        minutes = item.optInt("minutes", 0).coerceAtLeast(0),
                        subject = item.optString("subject", "").trim().ifBlank { "Power Break" },
                        mode = item.optString("mode", "Power Break").ifBlank { "Power Break" },
                        timestampMs = item.optLong("timestampMs", 0L),
                        questionsSolved = 0,
                        mistakeNotes = emptyList()
                    )
                )
            }
        }

        if (sessions.size > MAX_ROWS_PER_BLOB) {
            throw RowLimitExceededException("powerBreaks=${sessions.size}")
        }
        if (sessions.isNotEmpty()) {
            database.withTransaction {
                database.sessionEntityDao().insertAll(sessions)
            }
        }
        return BlobResult(entries = sessions.size, sessions = sessions.size)
    }

    /**
     * Validates lecture checkpoints so corrupt blobs are detected and retried.
     * Phase 1 has no LectureCheckpoint entity; the SP blob stays intact for a
     * later schema phase. No rows are written yet.
     */
    private fun validateLectureCheckpoints(raw: String?): BlobResult {
        if (raw.isNullOrBlank()) return BlobResult(entries = 0)
        val root = JSONObject(raw)
        var count = 0
        val dates = root.keys()
        while (dates.hasNext()) {
            val dateKey = dates.next()
            val arr = root.optJSONArray(dateKey)
                ?: throw JSONException("Expected checkpoint array for dateKey=$dateKey")
            for (i in 0 until arr.length()) {
                arr.getJSONObject(i)
                count++
            }
        }
        return BlobResult(entries = count)
    }

    /**
     * Validates stats_json (per-question aggregate attempted/correct counts).
     * PyqAttemptEntity intentionally starts empty in Phase 1 because the blob
     * has no per-attempt timestamp/chapter/source; SP stays intact.
     */
    private fun validateStats(raw: String?): BlobResult {
        if (raw.isNullOrBlank()) return BlobResult(entries = 0)
        val root = JSONObject(raw)
        var count = 0
        val ids = root.keys()
        while (ids.hasNext()) {
            val id = ids.next()
            root.getJSONObject(id)
            count++
        }
        return BlobResult(entries = count)
    }

    /**
     * Validates bookmarks_json. Phase 1 has no bookmark entity and CardEntity
     * must start empty; SP stays intact.
     */
    private fun validateBookmarks(raw: String?): BlobResult {
        if (raw.isNullOrBlank()) return BlobResult(entries = 0)
        val arr = JSONArray(raw)
        var count = 0
        for (i in 0 until arr.length()) {
            arr.getString(i)
            count++
        }
        return BlobResult(entries = count)
    }

    private fun readNoteList(item: JSONObject): List<String> {
        val arr = item.optJSONArray("mistakeNotes") ?: return emptyList()
        val notes = mutableListOf<String>()
        for (j in 0 until arr.length()) {
            val note = arr.optString(j, "").trim()
            if (note.isNotEmpty()) notes.add(note)
        }
        return notes
    }
}
