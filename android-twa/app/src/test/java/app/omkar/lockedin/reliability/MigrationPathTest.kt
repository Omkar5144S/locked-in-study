package app.omkar.lockedin.reliability

import android.content.Context
import app.omkar.lockedin.data.StorageMigrator
import app.omkar.lockedin.data.db.AppDatabase
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Verifies migration path from v3.0.0 SP-only state into Room and documents
 * Phase 1's >100-row per-blob skip behavior (deferred to Sprint 3).
 */
@RunWith(RobolectricTestRunner::class)
class MigrationPathTest {

    @Test
    fun freshV300SpStateMigratesIntoRoom() = runBlocking {
        val ctx: Context = RuntimeEnvironment.getApplication()
        val sp = ctx.getSharedPreferences(StorageMigrator.PREFS_MAIN, Context.MODE_PRIVATE)
        sp.edit().clear().commit()
        ctx.getSharedPreferences(StorageMigrator.PREFS_PYQ, Context.MODE_PRIVATE).edit().clear().commit()
        // H3: force a clean migration state even if another test shared this prefs file.
        sp.edit()
            .putBoolean(StorageMigrator.KEY_MIGRATION_DONE, false)
            .putBoolean(StorageMigrator.flagKey(StorageMigrator.BLOB_STUDY_SESSIONS), false)
            .commit()

        val sessions = JSONArray().put(
            JSONObject().apply {
                put("id", "m1")
                put("dateKey", "2026-12-19")
                put("minutes", 25)
                put("subject", "Physics")
                put("mode", "Pomodoro")
                put("timestampMs", 1_700_000_000_000L)
            }
        )
        val legacyBlob = JSONObject().put("2026-12-19", sessions)
        sp.edit().putString(StorageMigrator.BLOB_STUDY_SESSIONS, legacyBlob.toString()).commit()

        val db = AppDatabase.build(ctx, "migration_path_small.db")
        try {
            val report = StorageMigrator.migrate(ctx, db, emptyList())
            assertTrue(
                "migration skipped or blob not migrated: skipped=${report.skippedAlreadyDone} " +
                    "migrated=${report.migratedBlobs} failed=${report.failedBlobs}",
                report.migratedBlobs.contains(StorageMigrator.BLOB_STUDY_SESSIONS)
            )
            assertEquals(1, db.sessionEntityDao().count())
        } finally {
            db.close()
            ctx.deleteDatabase("migration_path_small.db")
            sp.edit().clear().commit()
            ctx.getSharedPreferences(StorageMigrator.PREFS_PYQ, Context.MODE_PRIVATE)
                .edit().clear().commit()
        }
    }

    @Test
    fun over100SessionBlobIsSkippedAndReportedWithoutDeletingSp() = runBlocking {
        val ctx: Context = RuntimeEnvironment.getApplication()
        val sp = ctx.getSharedPreferences(StorageMigrator.PREFS_MAIN, Context.MODE_PRIVATE)
        sp.edit().clear().commit()
        ctx.getSharedPreferences(StorageMigrator.PREFS_PYQ, Context.MODE_PRIVATE).edit().clear().commit()
        // H3: force a clean migration state even if another test shared this prefs file.
        sp.edit()
            .putBoolean(StorageMigrator.KEY_MIGRATION_DONE, false)
            .putBoolean(StorageMigrator.flagKey(StorageMigrator.BLOB_STUDY_SESSIONS), false)
            .commit()

        val big = JSONArray()
        repeat(StorageMigrator.MAX_ROWS_PER_BLOB + 5) { idx ->
            big.put(
                JSONObject().apply {
                    put("id", "s-$idx")
                    put("dateKey", "2026-12-19")
                    put("minutes", 10)
                    put("subject", "Maths")
                    put("mode", "Pomodoro")
                    put("timestampMs", 1_700_000_000_000L + idx)
                }
            )
        }
        val legacyBlob = JSONObject().put("2026-12-19", big)
        sp.edit().putString(StorageMigrator.BLOB_STUDY_SESSIONS, legacyBlob.toString()).commit()
        assertEquals(legacyBlob.toString(), sp.getString(StorageMigrator.BLOB_STUDY_SESSIONS, null))

        val db = AppDatabase.build(ctx, "migration_path_large.db")
        try {
            val preDone = sp.getBoolean(StorageMigrator.KEY_MIGRATION_DONE, false)
            val preBlobFlag =
                sp.getBoolean(StorageMigrator.flagKey(StorageMigrator.BLOB_STUDY_SESSIONS), false)
            val report = StorageMigrator.migrate(ctx, db, emptyList())
            assertTrue(
                "expected row-limit skip; done=$preDone blobFlag=$preBlobFlag " +
                    "skipped=${report.skippedAlreadyDone} migrated=${report.migratedBlobs} " +
                    "failed=${report.failedBlobs} overLimit=${report.rowLimitExceeded}",
                report.rowLimitExceeded.contains(StorageMigrator.BLOB_STUDY_SESSIONS)
            )
            // SP data remains intact.
            assertTrue(sp.getString(StorageMigrator.BLOB_STUDY_SESSIONS, null) != null)
        } finally {
            db.close()
            ctx.deleteDatabase("migration_path_large.db")
            sp.edit().clear().commit()
            ctx.getSharedPreferences(StorageMigrator.PREFS_PYQ, Context.MODE_PRIVATE)
                .edit().clear().commit()
        }
    }
}
