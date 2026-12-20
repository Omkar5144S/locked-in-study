package app.omkar.lockedin.data

import android.content.Context
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.BookmarkEntity
import app.omkar.lockedin.data.db.LectureCheckpointEntity
import org.json.JSONArray
import org.json.JSONObject

/**
 * Milestone E15 + F15: idempotent SP -> Room migrator for bookmarks and lecture checkpoints.
 * F15: deletes `lecture_checkpoints_json` from SP once migrated because AccountSyncManager
 * now reads/writes checkpoints via Room (`lecture_checkpoints`).
 *
 * Remaining SP blobs intentionally kept for sync compatibility:
 * - study_sessions_json
 * - stats_json
 * - power_break_sessions_json
 * - custom_pyq_json
 * - imported_pyq_json
 */
object StorageMigratorV3 {
    const val KEY_V3_DONE = "storage_migrator_v3_done"

    data class Report(
        val bookmarksMigrated: Int,
        val checkpointsMigrated: Int,
        val skippedAlreadyDone: Boolean
    )

    suspend fun migrate(context: Context, db: AppDatabase): Report {
        val mainSp = context.getSharedPreferences(StorageMigrator.PREFS_MAIN, Context.MODE_PRIVATE)
        if (mainSp.getBoolean(KEY_V3_DONE, false)) {
            return Report(0, 0, skippedAlreadyDone = true)
        }
        val pyqSp = context.getSharedPreferences(StorageMigrator.PREFS_PYQ, Context.MODE_PRIVATE)
        val bookmarks = parseBookmarks(pyqSp.getString(StorageMigrator.BLOB_BOOKMARKS, null))
        if (bookmarks.isNotEmpty()) {
            db.bookmarkDao().upsertAll(bookmarks)
        }
        val checkpoints = parseCheckpoints(mainSp.getString(StorageMigrator.BLOB_LECTURE_CHECKPOINTS, null))
        if (checkpoints.isNotEmpty()) {
            db.lectureCheckpointDao().upsertAll(checkpoints)
        }
        mainSp.edit()
            .remove(StorageMigrator.BLOB_LECTURE_CHECKPOINTS)
            .putBoolean(KEY_V3_DONE, true)
            .commit()
        return Report(bookmarks.size, checkpoints.size, skippedAlreadyDone = false)
    }

    internal fun parseBookmarks(raw: String?): List<BookmarkEntity> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val qId = arr.optString(i).trim()
                    if (qId.isNotEmpty()) add(BookmarkEntity(questionId = qId, createdAtMs = 0L))
                }
            }
        }.getOrDefault(emptyList())
    }

    internal fun parseCheckpoints(raw: String?): List<LectureCheckpointEntity> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val root = JSONObject(raw)
            val result = mutableListOf<LectureCheckpointEntity>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val dateKey = keys.next()
                val arr = root.optJSONArray(dateKey) ?: continue
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val subject = obj.optString("subject", "General")
                    val note = obj.optString("note", "")
                    val ts = obj.optLong("ts", obj.optLong("timestampMs", 0L))
                    val id = "$dateKey:$ts:${note.hashCode()}"
                    result.add(LectureCheckpointEntity(id = id, dateKey = dateKey, subject = subject, note = note, timestampMs = ts))
                }
            }
            result
        }.getOrDefault(emptyList())
    }
}
