package app.omkar.lockedin.nativeui.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.core.content.edit
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Device tier entry for the official Android performance & verification matrix.
 */
data class DeviceMatrixEntry(
    val name: String,
    val chipsetClass: String,
    val ramFloorGb: Int,
    val targetInkFrameTimeMs: Long,
    val notes: String
)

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
        const val LOW_RAM_DPR_CAP_BYTES = 6L * 1024L * 1024L * 1024L // 6 GB (Realme 15X class)
        const val MAX_LOW_RAM_CANVAS_DPR = 2.0f
        const val SPATIAL_QUERY_MAX_HZ_LOW_RAM = 10
        const val MIN_SPATIAL_QUERY_INTERVAL_MS_LOW_RAM = 1_000L / SPATIAL_QUERY_MAX_HZ_LOW_RAM
        const val COLD_START_IDLE_GATE_MS = 250L
        const val AUTO_LOW_END_STAGGER_CAP = 4

        /** Official device verification matrix (v3.6.6+): flagship + mid-range Dimensity/MTK floor. */
        val DEVICE_TEST_MATRIX: List<DeviceMatrixEntry> = listOf(
            DeviceMatrixEntry(
                name = "iQOO 15",
                chipsetClass = "Flagship 120Hz",
                ramFloorGb = 12,
                targetInkFrameTimeMs = 8L,
                notes = "Primary 120Hz reference device + AudioRecord PCM + R8 toolbar smoke test."
            ),
            DeviceMatrixEntry(
                name = "Vivo Y33s",
                chipsetClass = "MediaTek Helio G80",
                ramFloorGb = 8,
                targetInkFrameTimeMs = 16L,
                notes = "Mid-range Funtouch OS baseline + landscape toggle + AudioRecord PCM + R8 smoke test."
            ),
            DeviceMatrixEntry(
                name = "Realme 15X",
                chipsetClass = "MediaTek Dimensity (mid-range)",
                ramFloorGb = 6,
                targetInkFrameTimeMs = 20L,
                notes = "Perf floor expansion: DPR capped to 2.0 (<6 GB RAM), R*-Tree throttled <=10 Hz, 250 ms cold-start idle gate, 300+ strokes + ghost overlays <20 ms."
            )
        )

        fun isMidRangeDimensity(hardware: String?, model: String?): Boolean {
            val combined = "${hardware.orEmpty()} ${model.orEmpty()}".lowercase(Locale.ROOT)
            return combined.contains("dimensity") ||
                combined.contains("mt68") ||
                combined.contains("mt69") ||
                combined.contains("mt67") ||
                combined.contains("mediatek") ||
                combined.contains("realme 15x")
        }

        fun getTotalRamBytes(context: Context): Long = runCatching {
            val am = context.applicationContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: return@runCatching 0L
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            info.totalMem.coerceAtLeast(0L)
        }.getOrDefault(0L)

        fun isLowRamForCanvasCap(totalRamBytes: Long, isLowRamDevice: Boolean = false): Boolean =
            isLowRamDevice || (totalRamBytes in 1L until LOW_RAM_DPR_CAP_BYTES)

        fun effectiveCanvasDpr(
            rawDensity: Float,
            totalRamBytes: Long,
            isLowRamDevice: Boolean = false
        ): Float {
            val safe = rawDensity.coerceAtLeast(0.5f)
            return if (isLowRamForCanvasCap(totalRamBytes, isLowRamDevice)) {
                minOf(safe, MAX_LOW_RAM_CANVAS_DPR)
            } else {
                safe
            }
        }

        fun effectiveCanvasDpr(context: Context, rawDensity: Float): Float {
            val am = runCatching {
                context.applicationContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            }.getOrNull()
            val lowRam = am?.isLowRamDevice == true
            val totalRam = getTotalRamBytes(context)
            return effectiveCanvasDpr(rawDensity, totalRam, lowRam)
        }

        fun scaledBackingDimension(
            logicalPx: Int,
            rawDensity: Float,
            effectiveDpr: Float
        ): Int {
            if (logicalPx <= 0) return 1
            val scale = (effectiveDpr / rawDensity.coerceAtLeast(0.5f)).coerceIn(0.25f, 1.0f)
            return (logicalPx * scale).roundToInt().coerceAtLeast(1)
        }

        fun effectiveSpatialThrottleMs(
            totalRamBytes: Long,
            isLowRamDevice: Boolean = false,
            defaultDebounceMs: Long = 100L
        ): Long = if (isLowRamForCanvasCap(totalRamBytes, isLowRamDevice)) {
            maxOf(defaultDebounceMs, MIN_SPATIAL_QUERY_INTERVAL_MS_LOW_RAM)
        } else {
            defaultDebounceMs.coerceAtLeast(0L)
        }

        fun effectiveSpatialThrottleMs(context: Context, defaultDebounceMs: Long = 100L): Long {
            val am = runCatching {
                context.applicationContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            }.getOrNull()
            val isLowRam = am?.isLowRamDevice == true
            val totalRam = getTotalRamBytes(context)
            val isDimensity = isMidRangeDimensity(Build.HARDWARE, Build.MODEL)
            return if (isDimensity) {
                maxOf(defaultDebounceMs, MIN_SPATIAL_QUERY_INTERVAL_MS_LOW_RAM)
            } else {
                effectiveSpatialThrottleMs(totalRam, isLowRam, defaultDebounceMs)
            }
        }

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
