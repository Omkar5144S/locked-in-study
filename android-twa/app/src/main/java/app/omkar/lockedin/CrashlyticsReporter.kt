package app.omkar.lockedin

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.crashlytics.FirebaseCrashlytics

/**
 * Thin, fail-safe wrapper over Firebase Crashlytics.
 *
 * When google-services.json is absent (local/CI builds without secrets),
 * FirebaseApp is not initialized and all calls become safe no-ops while
 * local [CrashLogger] continues recording crashes to disk.
 */
object CrashlyticsReporter {
    @Volatile
    private var enabled: Boolean = false

    @JvmStatic
    fun init(context: Context) {
        try {
            val appCtx = context.applicationContext
            val apps = FirebaseApp.getApps(appCtx)
            if (apps.isEmpty()) {
                enabled = false
                return
            }
            val crashlytics = FirebaseCrashlytics.getInstance()
            crashlytics.isCrashlyticsCollectionEnabled = true
            enabled = true
        } catch (_: Throwable) {
            enabled = false
        }
    }

    @JvmStatic
    fun isEnabled(): Boolean = enabled

    @JvmStatic
    fun setCustomKey(key: String, value: String) {
        if (!enabled) return
        try {
            FirebaseCrashlytics.getInstance().setCustomKey(key, value)
        } catch (_: Throwable) {
            // Intentional: telemetry metadata write must never crash the app.
        }
    }

    @JvmStatic
    fun setCustomKey(key: String, value: Int) {
        if (!enabled) return
        try {
            FirebaseCrashlytics.getInstance().setCustomKey(key, value)
        } catch (_: Throwable) {
            // Intentional: telemetry metadata write must never crash the app.
        }
    }

    @JvmStatic
    fun setCustomKey(key: String, value: Boolean) {
        if (!enabled) return
        try {
            FirebaseCrashlytics.getInstance().setCustomKey(key, value)
        } catch (_: Throwable) {
            // Intentional: telemetry metadata write must never crash the app.
        }
    }

    @JvmStatic
    fun recordException(throwable: Throwable) {
        if (!enabled) return
        try {
            FirebaseCrashlytics.getInstance().recordException(throwable)
        } catch (_: Throwable) {
            // Intentional: telemetry metadata write must never crash the app.
        }
    }

    @JvmStatic
    fun updateStudyContext(
        currentScreen: String,
        sessionSubject: String,
        activeDeck: String,
        streakDays: Int,
        daysToExam: Int?,
        isFocusing: Boolean
    ) {
        if (!enabled) return
        setCustomKey("currentScreen", currentScreen)
        setCustomKey("sessionSubject", sessionSubject)
        setCustomKey("activeDeck", activeDeck)
        setCustomKey("streakDays", streakDays)
        setCustomKey("daysToExam", daysToExam ?: -1)
        setCustomKey("isFocusing", isFocusing)
    }
}
