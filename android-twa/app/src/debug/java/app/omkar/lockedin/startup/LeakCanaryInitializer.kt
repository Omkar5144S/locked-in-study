package app.omkar.lockedin.startup

import android.content.Context
import androidx.startup.Initializer

/**
 * 5. LeakCanaryInitializer (debug builds only).
 * LeakCanary auto-installs via its content provider in debug APKs; this initializer
 * makes startup ordering explicit after CrashLoggerInitializer without adding release coupling.
 */
class LeakCanaryInitializer : Initializer<Unit> {
    override fun create(context: Context) {
        // Intentional no-op hook: LeakCanary debug artifact auto-configures itself.
    }

    override fun dependencies(): List<Class<out Initializer<*>>> =
        listOf(CrashLoggerInitializer::class.java)
}
