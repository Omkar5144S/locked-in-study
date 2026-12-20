package app.omkar.lockedin.reliability

import android.content.Context
import android.content.SharedPreferences
import app.omkar.lockedin.data.StorageMigrator

/**
 * Shared test helper for resetting SharedPreferences migration flags before/after
 * Robolectric migration tests so state cannot leak across test runs.
 */
object MigrationTestHelper {
    fun resetSpFlags(ctx: Context): SharedPreferences {
        val mainSp = ctx.getSharedPreferences(StorageMigrator.PREFS_MAIN, Context.MODE_PRIVATE)
        mainSp.edit().clear().commit()
        ctx.getSharedPreferences(StorageMigrator.PREFS_PYQ, Context.MODE_PRIVATE)
            .edit().clear().commit()
        mainSp.edit()
            .putBoolean(StorageMigrator.KEY_MIGRATION_DONE, false)
            .putBoolean(StorageMigrator.flagKey(StorageMigrator.BLOB_STUDY_SESSIONS), false)
            .commit()
        return mainSp
    }
}
