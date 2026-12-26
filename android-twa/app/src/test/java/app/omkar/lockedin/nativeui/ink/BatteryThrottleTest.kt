package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryThrottleTest {

    @Test
    fun lowBatteryNotCharging_disablesPredictionAndThrottles() {
        val throttled = InkPowerPolicy.shouldThrottleForBattery(capacityPercent = 15, isCharging = false)
        assertTrue(throttled)
        assertFalse(InkPowerPolicy.isPredictionEnabled(baseEnabled = true, reducedMotion = false, batteryThrottled = throttled))
        assertFalse(InkPowerPolicy.shouldSkipFrame(throttled, frameCounter = 0))
        assertTrue(InkPowerPolicy.shouldSkipFrame(throttled, frameCounter = 1))
        assertFalse(InkPowerPolicy.shouldSkipFrame(throttled, frameCounter = 2))
    }

    @Test
    fun chargingOrHealthyBattery_keepsPredictionEnabled() {
        assertFalse(InkPowerPolicy.shouldThrottleForBattery(capacityPercent = 10, isCharging = true))
        assertTrue(InkPowerPolicy.isPredictionEnabled(baseEnabled = true, reducedMotion = false, batteryThrottled = false))

        assertFalse(InkPowerPolicy.shouldThrottleForBattery(capacityPercent = 20, isCharging = false))
        assertFalse(InkPowerPolicy.shouldThrottleForBattery(capacityPercent = 85, isCharging = false))
    }

    @Test
    fun reducedMotion_disablesPredictionRegardlessOfBattery() {
        assertFalse(InkPowerPolicy.isPredictionEnabled(baseEnabled = true, reducedMotion = true, batteryThrottled = false))
    }
}
