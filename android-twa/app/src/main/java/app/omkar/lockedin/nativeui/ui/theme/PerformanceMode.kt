package app.omkar.lockedin.nativeui.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * Low-end device animation & density throttle (Group B2).
 * Never disables features — only scales decorative animations, particles, and stagger.
 */
enum class PerformanceMode(val prefValue: String, val label: String) {
    AUTO("auto", "Auto"),
    FULL("full", "Full"),
    REDUCED("reduced", "Reduced");

    companion object {
        const val PREFS_NAME = "lockedin_native_focus"
        const val KEY_PERFORMANCE_MODE = "performance_mode"
        const val LOW_RAM_THRESHOLD_BYTES = 4L * 1024L * 1024L * 1024L // 4 GB
        const val AUTO_LOW_END_STAGGER_CAP = 4

        fun fromPref(value: String?): PerformanceMode =
            entries.firstOrNull { it.prefValue.equals(value, ignoreCase = true) } ?: AUTO

        fun get(context: Context): PerformanceMode {
            val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return fromPref(prefs.getString(KEY_PERFORMANCE_MODE, AUTO.prefValue))
        }

        fun set(context: Context, mode: PerformanceMode) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit { putString(KEY_PERFORMANCE_MODE, mode.prefValue) }
        }

        fun isLowEndDevice(context: Context): Boolean {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
            if (am.isLowRamDevice) return true
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            return info.totalMem in 1 until LOW_RAM_THRESHOLD_BYTES
        }

        fun shouldReduceEffects(mode: PerformanceMode, isLowRam: Boolean): Boolean = when (mode) {
            FULL -> false
            REDUCED -> true
            AUTO -> isLowRam
        }

        fun shouldReduceEffects(context: Context): Boolean =
            shouldReduceEffects(get(context), isLowEndDevice(context))

        fun effectiveStaggerCap(mode: PerformanceMode, isLowRam: Boolean, defaultCap: Int = LockedInMotion.CARD_STAGGER_MAX_ITEMS): Int =
            if (shouldReduceEffects(mode, isLowRam)) minOf(defaultCap, AUTO_LOW_END_STAGGER_CAP) else defaultCap
    }
}
