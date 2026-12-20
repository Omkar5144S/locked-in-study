package app.omkar.lockedin.startup

import android.content.Context
import androidx.startup.Initializer
import app.omkar.lockedin.CrashLogger
import app.omkar.lockedin.CrashlyticsReporter
import app.omkar.lockedin.data.StorageMigrator
import app.omkar.lockedin.nativeui.data.ColdStartCache

/**
 * 1. CrashLoggerInitializer — must run first so all subsequent startup failures are logged.
 */
class CrashLoggerInitializer : Initializer<Unit> {
    override fun create(context: Context) {
        CrashLogger.install(context)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = emptyList()
}

/**
 * 2. CrashlyticsInitializer — depends on CrashLoggerInitializer.
 */
class CrashlyticsInitializer : Initializer<Unit> {
    override fun create(context: Context) {
        CrashlyticsReporter.init(context)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> =
        listOf(CrashLoggerInitializer::class.java)
}

/**
 * 3. StorageMigratorInitializer — runs after CrashLoggerInitializer.
 */
class StorageMigratorInitializer : Initializer<Unit> {
    override fun create(context: Context) {
        StorageMigrator.start(context)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> =
        listOf(CrashLoggerInitializer::class.java)
}

/**
 * 4. ColdStartCacheInitializer — warms in-memory snapshot off main thread after migrator starts.
 */
class ColdStartCacheInitializer : Initializer<Unit> {
    override fun create(context: Context) {
        ColdStartCache.prewarmAsync(context)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> =
        listOf(StorageMigratorInitializer::class.java)
}
