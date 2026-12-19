package app.omkar.lockedin.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteException
import java.io.File

/**
 * Milestone D10: graceful recovery from a corrupted SQLite file (power loss,
 * storage full). The corrupt file is moved aside when possible, the DB is
 * recreated empty and a SharedPreferences flag records the recovery so the
 * Activity can show a one-time notice. Existing SP blobs stay readable.
 */
object DbCorruptionRecovery {
    const val PREFS_NAME = "db_recovery"
    const val FLAG_PREFIX = "db_corruption_recovered_"
    const val NOTICE_KEY = "pending_notice"

    /** SQLite reports corruption through several messages, not one type. */
    fun isCorruption(t: Throwable): Boolean {
        if (t is SQLiteDatabaseCorruptException) return true
        if (t !is SQLiteException) return false
        val message = t.message.orEmpty().lowercase()
        return message.contains("corrupt") ||
            message.contains("malformed") ||
            message.contains("not a database") ||
            message.contains("file is encrypted")
    }

    private val SQLITE_HEADER = "SQLite format 3\u0000"

    /**
     * Room's default corruption handler deletes a corrupt file before the
     * exception reaches us, so check the header first. An empty/absent file is
     * a valid fresh DB.
     */
    fun isCorruptFile(file: File): Boolean {
        if (!file.exists() || file.length() == 0L) return false
        return runCatching {
            file.inputStream().use { input ->
                val header = ByteArray(16)
                val read = input.read(header)
                read < 16 || String(header, 0, 16, Charsets.US_ASCII) != SQLITE_HEADER
            }
        }.getOrDefault(false)
    }

    /**
     * Renames the corrupt DB (best effort) and deletes the DB plus its WAL/SHM
     * sidecars so Room can recreate it. Returns the backup path when moved.
     */
    fun backupAndDelete(
        context: Context,
        name: String,
        nowMs: Long = System.currentTimeMillis()
    ): String? {
        val dbFile = context.getDatabasePath(name)
        val backup = File(dbFile.parentFile, "${name}.corrupt-$nowMs")
        val moved = runCatching {
            if (dbFile.exists()) dbFile.renameTo(backup) else false
        }.getOrDefault(false)
        listOf("-wal", "-shm").forEach { suffix ->
            runCatching { File(dbFile.path + suffix).takeIf { it.exists() }?.delete() }
        }
        runCatching { context.deleteDatabase(name) }
        return if (moved) backup.absolutePath else null
    }

    fun markRecovered(context: Context, nowMs: Long = System.currentTimeMillis()) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(FLAG_PREFIX + nowMs, nowMs)
            .putBoolean(NOTICE_KEY, true)
            .apply()
    }

    fun recoveredFlags(context: Context): List<Long> =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .all
            .filterKeys { it.startsWith(FLAG_PREFIX) }
            .values
            .mapNotNull { (it as? Long) }

    /** One-shot notice for the Activity; clears itself after reading. */
    fun consumeNotice(context: Context): Boolean {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!sp.getBoolean(NOTICE_KEY, false)) return false
        sp.edit().putBoolean(NOTICE_KEY, false).apply()
        return true
    }
}
