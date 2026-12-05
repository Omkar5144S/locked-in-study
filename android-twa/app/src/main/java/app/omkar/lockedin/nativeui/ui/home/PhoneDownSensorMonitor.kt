package app.omkar.lockedin.nativeui.ui.home

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pure, unit-testable Phone-Down stillness & 1.5x focus multiplier logic.
 */
object PhoneDownDetectorLogic {
    const val BASE_POINTS_PER_MINUTE = 2
    const val PHONE_DOWN_POINTS_PER_MINUTE = 3 // 2 * 1.5x
    const val MIN_FLAT_Z_RATIO = 0.82f
    const val EXIT_FLAT_Z_RATIO = 0.70f
    const val MAX_STILL_DELTA = 0.55f
    const val PICKUP_DELTA = 1.40f
    const val EMA_ALPHA = 0.35f
    const val HOLD_CONFIRM_MS = 10_000L

    data class AccelSample(val x: Float, val y: Float, val z: Float)

    fun isFlatAndStill(
        sample: AccelSample,
        prev: AccelSample? = null,
        minZRatio: Float = MIN_FLAT_Z_RATIO,
        maxDelta: Float = MAX_STILL_DELTA
    ): Boolean {
        if (!sample.x.isFinite() || !sample.y.isFinite() || !sample.z.isFinite()) return false
        val mag = sqrt(sample.x * sample.x + sample.y * sample.y + sample.z * sample.z)
        if (mag < 5.0f || mag > 20.0f) return false
        val zRatio = abs(sample.z) / mag
        if (zRatio < minZRatio) return false
        if (prev != null) {
            val delta = abs(sample.x - prev.x) + abs(sample.y - prev.y) + abs(sample.z - prev.z)
            if (delta > maxDelta) return false
        }
        return true
    }

    fun calculatePoints(normalMinutes: Int, phoneDownMinutes: Int): Int {
        val safeNormal = normalMinutes.coerceAtLeast(0)
        val safePhoneDown = phoneDownMinutes.coerceAtLeast(0)
        return safeNormal * BASE_POINTS_PER_MINUTE + safePhoneDown * PHONE_DOWN_POINTS_PER_MINUTE
    }

    /**
     * Stateful hysteresis tracker for accelerometer + proximity samples.
     */
    class Tracker(private val holdConfirmMs: Long = HOLD_CONFIRM_MS) {
        private var smoothedSample: AccelSample? = null
        private var stillSinceMs: Long = 0L
        private var motionSpikeCount: Int = 0
        private var enterSpikeCount: Int = 0
        var isPhoneDownActive: Boolean = false
            private set

        fun reset() {
            smoothedSample = null
            stillSinceMs = 0L
            motionSpikeCount = 0
            enterSpikeCount = 0
            isPhoneDownActive = false
        }

        fun onSample(sample: AccelSample, nowMs: Long, proximityNear: Boolean = false): Boolean {
            if (!sample.x.isFinite() || !sample.y.isFinite() || !sample.z.isFinite()) {
                return isPhoneDownActive
            }
            val prev = smoothedSample
            val filtered = if (prev == null) {
                sample
            } else {
                AccelSample(
                    x = prev.x + EMA_ALPHA * (sample.x - prev.x),
                    y = prev.y + EMA_ALPHA * (sample.y - prev.y),
                    z = prev.z + EMA_ALPHA * (sample.z - prev.z)
                )
            }
            smoothedSample = filtered

            val mag = sqrt(filtered.x * filtered.x + filtered.y * filtered.y + filtered.z * filtered.z)
            if (mag < 5.0f || mag > 20.0f) {
                motionSpikeCount++
                if (motionSpikeCount >= 2) {
                    stillSinceMs = 0L
                    enterSpikeCount = 0
                    isPhoneDownActive = false
                }
                return isPhoneDownActive
            }

            val zRatio = abs(filtered.z) / mag
            val delta = if (prev != null) {
                abs(filtered.x - prev.x) + abs(filtered.y - prev.y) + abs(filtered.z - prev.z)
            } else 0f

            if (isPhoneDownActive) {
                // Use wider hysteresis once active so speaker audio / table micro-vibrations don't flicker the badge
                val tiltedAway = zRatio < EXIT_FLAT_Z_RATIO && !proximityNear
                val pickedUp = delta > PICKUP_DELTA
                if (tiltedAway || pickedUp) {
                    motionSpikeCount++
                    if (motionSpikeCount >= 2) {
                        stillSinceMs = 0L
                        enterSpikeCount = 0
                        isPhoneDownActive = false
                    }
                } else {
                    motionSpikeCount = 0
                }
                return isPhoneDownActive
            }

            val flatStill = zRatio >= MIN_FLAT_Z_RATIO && delta <= MAX_STILL_DELTA
            if (flatStill) {
                motionSpikeCount = 0
                enterSpikeCount = 0
                if (stillSinceMs == 0L) stillSinceMs = nowMs
                if (nowMs - stillSinceMs >= holdConfirmMs) {
                    isPhoneDownActive = true
                }
            } else {
                // Tolerate a single transient micro-vibration sample (e.g. soft speaker audio) without resetting streak
                enterSpikeCount++
                if (zRatio < EXIT_FLAT_Z_RATIO || enterSpikeCount >= 2) {
                    stillSinceMs = 0L
                    enterSpikeCount = 0
                }
                motionSpikeCount = 0
            }
            return isPhoneDownActive
        }
    }
}

/**
 * Battery-conscious Android SensorManager monitor using TYPE_ACCELEROMETER (SENSOR_DELAY_NORMAL)
 * plus optional TYPE_PROXIMITY while an active focus session is running.
 */
class PhoneDownSensorMonitor(context: Context) : SensorEventListener {
    private val sensorManager = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val proximitySensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
    private val tracker = PhoneDownDetectorLogic.Tracker()

    private val _isPhoneDownActive = MutableStateFlow(false)
    val isPhoneDownActive: StateFlow<Boolean> = _isPhoneDownActive.asStateFlow()

    @Volatile
    private var proximityNear = false
    private var registered = false

    fun startMonitoring() {
        if (registered || sensorManager == null || accelerometer == null) return
        tracker.reset()
        proximityNear = false
        _isPhoneDownActive.value = false
        sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_NORMAL)
        if (proximitySensor != null) {
            sensorManager.registerListener(this, proximitySensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
        registered = true
    }

    fun stopMonitoring() {
        if (registered) {
            sensorManager?.unregisterListener(this)
            registered = false
        }
        tracker.reset()
        proximityNear = false
        _isPhoneDownActive.value = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return
        when (event.sensor.type) {
            Sensor.TYPE_PROXIMITY -> {
                val maxRange = event.sensor.maximumRange
                val dist = event.values.firstOrNull() ?: maxRange
                proximityNear = dist < maxRange && dist <= 3.0f
            }
            Sensor.TYPE_ACCELEROMETER -> {
                if (event.values.size < 3) return
                val sample = PhoneDownDetectorLogic.AccelSample(
                    x = event.values[0],
                    y = event.values[1],
                    z = event.values[2]
                )
                val active = tracker.onSample(sample, System.currentTimeMillis(), proximityNear)
                if (_isPhoneDownActive.value != active) {
                    _isPhoneDownActive.value = active
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
