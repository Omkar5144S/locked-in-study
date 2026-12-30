package app.omkar.lockedin.nativeui.ai.local

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import java.util.Locale

/**
 * v3.5.40 G2: RAM-gated on-device Sensei model tiers.
 */
enum class DeviceAiTier {
    DISABLED,
    TIER_1_GEMMA_3_1B,
    TIER_2_GEMMA_4_E2B
}

/**
 * GPU vendor classification used to gate experimental GPU delegates (e.g. Mali-G715 issue #2202).
 */
enum class GpuVendor {
    MALI,
    ADRENO,
    UNKNOWN
}

data class DeviceAiCapabilities(
    val totalRamBytes: Long,
    val thermalHeadroom: Float?,
    val gpuVendor: GpuVendor,
    val tier: DeviceAiTier
)

/**
 * Detects device RAM, API 31+ thermal headroom, and GPU vendor to select a safe Sensei tier.
 */
object DeviceAiCapabilityDetector {
    const val TIER_1_MIN_RAM_BYTES: Long = 4_000_000_000L
    const val TIER_2_MIN_RAM_BYTES: Long = 8_000_000_000L
    const val DEFAULT_FORECAST_SECONDS: Int = 10

    fun classifyTier(totalRamBytes: Long): DeviceAiTier = when {
        totalRamBytes < TIER_1_MIN_RAM_BYTES -> DeviceAiTier.DISABLED
        totalRamBytes < TIER_2_MIN_RAM_BYTES -> DeviceAiTier.TIER_1_GEMMA_3_1B
        else -> DeviceAiTier.TIER_2_GEMMA_4_E2B
    }

    fun detectGpuVendor(hardware: String?): GpuVendor {
        val norm = hardware.orEmpty().lowercase(Locale.ROOT)
        return when {
            norm.contains("mali") -> GpuVendor.MALI
            norm.contains("adreno") -> GpuVendor.ADRENO
            else -> GpuVendor.UNKNOWN
        }
    }

    fun detectFromValues(
        totalRamBytes: Long,
        thermalHeadroom: Float?,
        hardware: String?
    ): DeviceAiCapabilities {
        val safeRam = totalRamBytes.coerceAtLeast(0L)
        return DeviceAiCapabilities(
            totalRamBytes = safeRam,
            thermalHeadroom = thermalHeadroom?.takeIf { !it.isNaN() },
            gpuVendor = detectGpuVendor(hardware),
            tier = classifyTier(safeRam)
        )
    }

    fun detect(
        context: Context,
        forecastSeconds: Int = DEFAULT_FORECAST_SECONDS
    ): DeviceAiCapabilities {
        val appContext = context.applicationContext
        val totalRam = runCatching {
            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(memInfo)
            memInfo.totalMem
        }.getOrDefault(0L)

        val headroom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
                val value = pm?.getThermalHeadroom(forecastSeconds.coerceAtLeast(0))
                if (value != null && !value.isNaN()) value else null
            }.getOrNull()
        } else {
            null
        }

        val hardware = Build.HARDWARE.orEmpty().ifBlank {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL.orEmpty() else Build.BOARD.orEmpty()
        }

        return detectFromValues(
            totalRamBytes = totalRam,
            thermalHeadroom = headroom,
            hardware = hardware
        )
    }
}
