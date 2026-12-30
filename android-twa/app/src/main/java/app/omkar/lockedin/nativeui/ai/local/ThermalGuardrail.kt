package app.omkar.lockedin.nativeui.ai.local

import android.content.Context
import android.os.Build
import android.os.PowerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * v3.5.40 G3: Thermal guardrail actions governing Sensei local inference throughput.
 */
enum class SenseiAction {
    ALLOW,
    THROTTLE,
    PAUSE
}

data class ThermalBudget(
    val action: SenseiAction,
    val threads: Int,
    val batchSize: Int,
    val deferToWorkManager: Boolean,
    val headroom: Float?
)

/**
 * Wraps `PowerManager.OnThermalStatusChangedListener` and `getThermalHeadroom(forecastSeconds)`
 * (API 31+) with a 2-second polling loop while Sensei inference is active.
 */
class ThermalGuardrail(
    private val context: Context? = null,
    private val forecastSeconds: Int = DEFAULT_FORECAST_SECONDS,
    private val pollIntervalMs: Long = POLL_INTERVAL_MS
) {
    private val _budget = MutableStateFlow(
        ThermalBudget(
            action = SenseiAction.THROTTLE,
            threads = 2,
            batchSize = 128,
            deferToWorkManager = false,
            headroom = null
        )
    )
    val budget: StateFlow<ThermalBudget> = _budget.asStateFlow()

    private val monitorLock = Any()

    @Volatile
    private var latestThermalStatus: Int = PowerManager.THERMAL_STATUS_NONE
    private var pollJob: Job? = null
    private var registeredListener: PowerManager.OnThermalStatusChangedListener? = null
    private var thermalExecutor: ExecutorService? = null

    fun startMonitoring(scope: CoroutineScope) {
        synchronized(monitorLock) {
            stopMonitoringLocked()
            val pm = context?.applicationContext?.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (pm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val listener = PowerManager.OnThermalStatusChangedListener { status ->
                    latestThermalStatus = status
                    updateBudget(readHeadroom(pm), status)
                }
                registeredListener = listener
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val exec = Executors.newSingleThreadExecutor { runnable ->
                        Thread(runnable, "lockedin-thermal-listener").apply { isDaemon = true }
                    }
                    thermalExecutor = exec
                    runCatching { pm.addThermalStatusListener(exec, listener) }
                } else {
                    runCatching { pm.addThermalStatusListener(listener) }
                }
            }
            pollJob = scope.launch(Dispatchers.Default) {
                while (isActive) {
                    val headroom = readHeadroom(pm)
                    updateBudget(headroom, latestThermalStatus)
                    delay(pollIntervalMs)
                }
            }
        }
    }

    fun stopMonitoring() {
        synchronized(monitorLock) {
            stopMonitoringLocked()
        }
    }

    private fun stopMonitoringLocked() {
        pollJob?.cancel()
        pollJob = null
        val listener = registeredListener
        registeredListener = null
        if (listener != null && context != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pm = context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            runCatching { pm?.removeThermalStatusListener(listener) }
        }
        thermalExecutor?.shutdownNow()
        thermalExecutor = null
    }

    fun sampleCurrent(): ThermalBudget {
        val pm = context?.applicationContext?.getSystemService(Context.POWER_SERVICE) as? PowerManager
        return updateBudget(readHeadroom(pm), latestThermalStatus)
    }

    fun sampleNow(headroom: Float?, thermalStatus: Int = latestThermalStatus): ThermalBudget {
        latestThermalStatus = thermalStatus
        return updateBudget(headroom, thermalStatus)
    }

    private fun readHeadroom(pm: PowerManager?): Float? {
        if (pm == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        return runCatching {
            val value = pm.getThermalHeadroom(forecastSeconds.coerceAtLeast(0))
            if (value.isNaN()) null else value
        }.getOrNull()
    }

    private fun updateBudget(headroom: Float?, thermalStatus: Int): ThermalBudget {
        val computed = mapToBudget(headroom = headroom, thermalStatus = thermalStatus)
        _budget.value = computed
        return computed
    }

    companion object {
        const val POLL_INTERVAL_MS: Long = 2_000L
        const val DEFAULT_FORECAST_SECONDS: Int = 10

        /**
         * Maps normalized thermal headroom (`0..1+`) and platform thermal status to a
         * deterministic [ThermalBudget].
         *
         * - Headroom `> 0.80` (and `<= 1.0`): `ALLOW` (threads=4, batchSize=512)
         * - Headroom `0.60..0.80`: `THROTTLE` (threads=3, batchSize=256)
         * - Headroom `0.40..0.60`: `THROTTLE` (threads=2, batchSize=128)
         * - Headroom `< 0.40` or `> 1.0`: `PAUSE` (defer to WorkManager charging+idle)
         */
        fun mapHeadroomToBudget(headroom: Float?): ThermalBudget = when {
            headroom == null -> ThermalBudget(
                action = SenseiAction.THROTTLE,
                threads = 2,
                batchSize = 128,
                deferToWorkManager = false,
                headroom = null
            )
            headroom.isNaN() || headroom < 0.40f || headroom > 1.0f -> ThermalBudget(
                action = SenseiAction.PAUSE,
                threads = 0,
                batchSize = 0,
                deferToWorkManager = true,
                headroom = headroom
            )
            headroom > 0.80f -> ThermalBudget(
                action = SenseiAction.ALLOW,
                threads = 4,
                batchSize = 512,
                deferToWorkManager = false,
                headroom = headroom
            )
            headroom >= 0.60f -> ThermalBudget(
                action = SenseiAction.THROTTLE,
                threads = 3,
                batchSize = 256,
                deferToWorkManager = false,
                headroom = headroom
            )
            else -> ThermalBudget(
                action = SenseiAction.THROTTLE,
                threads = 2,
                batchSize = 128,
                deferToWorkManager = false,
                headroom = headroom
            )
        }

        fun mapToBudget(
            headroom: Float?,
            thermalStatus: Int
        ): ThermalBudget {
            if (thermalStatus >= PowerManager.THERMAL_STATUS_CRITICAL) {
                return ThermalBudget(
                    action = SenseiAction.PAUSE,
                    threads = 0,
                    batchSize = 0,
                    deferToWorkManager = true,
                    headroom = headroom
                )
            }
            val base = mapHeadroomToBudget(headroom)
            return when {
                thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE && base.threads > 2 ->
                    base.copy(action = SenseiAction.THROTTLE, threads = 2, batchSize = 128)
                thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE && base.threads > 3 ->
                    base.copy(action = SenseiAction.THROTTLE, threads = 3, batchSize = 256)
                else -> base
            }
        }
    }
}
