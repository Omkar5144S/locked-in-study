package app.omkar.lockedin.nativeui.ai.local

import android.content.Context
import android.os.Build
import android.os.PerformanceHintManager
import androidx.core.content.edit

/**
 * v3.5.40 G5: Opt-in delivery source for local Sensei weights.
 */
enum class LocalAiDeliverySource {
    DISABLED,
    BYOK_OPT_IN,
    PLAY_ASSET_DELIVERY
}

/**
 * RAM-gated local model specification.
 */
data class LocalModelSpec(
    val id: String,
    val displayName: String,
    val tier: DeviceAiTier,
    val quantization: String,
    val diskSizeBytes: Long,
    val estimatedResidentRamBytes: Long,
    val tierLabel: String = "Small",
    val languages: String = "EN · HI · Multilingual",
    val downloadUrl: String? = null,
    val expectedSha256: String? = null
) {
    val isDownloadable: Boolean
        get() = !downloadUrl.isNullOrBlank() &&
            (downloadUrl.startsWith("https://") || downloadUrl.startsWith("http://"))
}

/**
 * Catalog and RAM/thermal-gated selector for on-device Sensei models (Small / Medium / Large).
 * Only official, non-gated public LiteRT-LM URLs verified HTTP 200/206 with LFS SHA-256 are wired;
 * gated tiers stay null and render "Coming soon" instead of failing with HTTP 401.
 */
object LocalAiModelCatalog {
    // litert-community/Gemma3-1B-IT is gated (HTTP 401 without HF token); marked Coming soon.
    val GEMMA_3_1B = LocalModelSpec(
        id = "gemma-3-1b-w4-afp16",
        displayName = "Gemma 3 1B",
        tier = DeviceAiTier.TIER_1_GEMMA_3_1B,
        quantization = "W4_AFP16",
        diskSizeBytes = 770_000_000L, // ~0.77 GB on disk
        estimatedResidentRamBytes = 1_100_000_000L,
        tierLabel = "Small",
        languages = "EN · HI · Fast",
        downloadUrl = null,
        expectedSha256 = null
    )

    // No official non-gated Gemma 3 2B .litertlm artifact available; marked Coming soon.
    val GEMMA_3_2B_MEDIUM = LocalModelSpec(
        id = "gemma-3-2b-w4-balanced",
        displayName = "Gemma 3 2B Balanced",
        tier = DeviceAiTier.TIER_1_GEMMA_3_1B,
        quantization = "INT4",
        diskSizeBytes = 1_450_000_000L, // ~1.45 GB on disk
        estimatedResidentRamBytes = 1_900_000_000L,
        tierLabel = "Medium",
        languages = "EN · HI · Multilingual",
        downloadUrl = null,
        expectedSha256 = null
    )

    // Verified HTTP 200/206 non-gated official LiteRT-LM artifact (2027-01-02).
    // LFS SHA-256 from https://huggingface.co/api/models/litert-community/gemma-4-E2B-it-litert-lm?blobs=true
    val GEMMA_4_E2B = LocalModelSpec(
        id = "gemma-4-e2b-local",
        displayName = "Gemma 4 E2B",
        tier = DeviceAiTier.TIER_2_GEMMA_4_E2B,
        quantization = "INT4",
        diskSizeBytes = 2_481_831_936L, // exact Content-Length (~2.31 GiB)
        estimatedResidentRamBytes = 2_860_000_000L, // ~2.86 GB resident on Mali GPU
        tierLabel = "Large",
        languages = "EN · HI · Full Multilingual",
        downloadUrl = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm",
        expectedSha256 = "3bbd6af6e175fec302cf1a0ebbbf13a0dd15a446215e20abec980042d9f27415"
    )

    /** Ordered Small -> Medium -> Large tiers for the Sensei model picker UI. */
    val ALL_TIERS: List<LocalModelSpec> = listOf(
        GEMMA_3_1B,
        GEMMA_3_2B_MEDIUM,
        GEMMA_4_E2B
    )

    const val MEDIUM_MIN_RAM_BYTES: Long = 6_000_000_000L
    const val THERMAL_STEP_DOWN_THRESHOLD: Float = 0.85f

    /**
     * Recommends the best Sensei tier using BOTH total RAM and API 31+ thermal headroom.
     * Steps down one tier when thermal headroom indicates sustained throttling risk.
     */
    fun recommendSpecForDevice(
        totalRamBytes: Long,
        thermalHeadroom: Float? = null
    ): LocalModelSpec {
        val base = when {
            totalRamBytes >= DeviceAiCapabilityDetector.TIER_2_MIN_RAM_BYTES -> GEMMA_4_E2B
            totalRamBytes >= MEDIUM_MIN_RAM_BYTES -> GEMMA_3_2B_MEDIUM
            else -> GEMMA_3_1B
        }
        val hot = thermalHeadroom != null && !thermalHeadroom.isNaN() && thermalHeadroom >= THERMAL_STEP_DOWN_THRESHOLD
        if (!hot) return base
        return when (base.id) {
            GEMMA_4_E2B.id -> GEMMA_3_2B_MEDIUM
            else -> GEMMA_3_1B
        }
    }

    fun specForTier(tier: DeviceAiTier): LocalModelSpec? = when (tier) {
        DeviceAiTier.DISABLED -> null
        DeviceAiTier.TIER_1_GEMMA_3_1B -> GEMMA_3_1B
        DeviceAiTier.TIER_2_GEMMA_4_E2B -> GEMMA_4_E2B
    }

    /**
     * Resolves which model spec may be loaded given hardware [tier] and explicit user opt-in.
     */
    fun resolveModelToLoad(
        tier: DeviceAiTier,
        optInEnabled: Boolean,
        deliverySource: LocalAiDeliverySource
    ): LocalModelSpec? {
        if (!optInEnabled || deliverySource == LocalAiDeliverySource.DISABLED) return null
        return specForTier(tier)
    }
}

/**
 * Opt-in SharedPreferences gate for local Sensei weights (defaults to disabled).
 */
object LocalAiOptInPreferences {
    private const val PREFS_NAME = "lockedin_local_ai_prefs"
    private const val KEY_OPT_IN_ENABLED = "local_ai_opt_in_enabled"
    private const val KEY_DELIVERY_SOURCE = "local_ai_delivery_source"

    fun isEnabled(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_OPT_IN_ENABLED, false)

    fun getDeliverySource(context: Context): LocalAiDeliverySource {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_DELIVERY_SOURCE, LocalAiDeliverySource.DISABLED.name)
        return LocalAiDeliverySource.entries.firstOrNull { it.name == raw }
            ?: LocalAiDeliverySource.DISABLED
    }

    fun setPreference(
        context: Context,
        enabled: Boolean,
        deliverySource: LocalAiDeliverySource
    ) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                putBoolean(KEY_OPT_IN_ENABLED, enabled)
                putString(KEY_DELIVERY_SOURCE, deliverySource.name)
            }
    }
}

/**
 * AutoCloseable wrapper around `PerformanceHintManager.Session` (API 31+) for sustained
 * mid-range CPU/GPU clocks during Sensei post-commit inference.
 */
class LocalAiHintSessionHandle internal constructor(
    private val closeAction: () -> Unit,
    private val reportAction: (Long) -> Unit
) : AutoCloseable {
    fun reportActualWorkDuration(actualDurationNanos: Long) {
        if (actualDurationNanos > 0L) {
            runCatching { reportAction(actualDurationNanos) }
        }
    }

    override fun close() {
        runCatching { closeAction() }
    }

    companion object {
        val NO_OP = LocalAiHintSessionHandle(closeAction = {}, reportAction = {})
    }
}

object LocalAiPerformanceHintManager {
    const val DEFAULT_TARGET_DURATION_NANOS: Long = 16_666_666L

    fun createHintSession(
        context: Context,
        threadIds: IntArray,
        targetDurationNanos: Long = DEFAULT_TARGET_DURATION_NANOS
    ): LocalAiHintSessionHandle {
        if (threadIds.isEmpty() || targetDurationNanos <= 0L) {
            return LocalAiHintSessionHandle.NO_OP
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return LocalAiHintSessionHandle.NO_OP
        }
        return runCatching {
            val phm = context.applicationContext.getSystemService(PerformanceHintManager::class.java)
                ?: return@runCatching LocalAiHintSessionHandle.NO_OP
            val session = phm.createHintSession(threadIds, targetDurationNanos)
                ?: return@runCatching LocalAiHintSessionHandle.NO_OP
            LocalAiHintSessionHandle(
                closeAction = { session.close() },
                reportAction = { actual -> session.reportActualWorkDuration(actual) }
            )
        }.getOrDefault(LocalAiHintSessionHandle.NO_OP)
    }
}
