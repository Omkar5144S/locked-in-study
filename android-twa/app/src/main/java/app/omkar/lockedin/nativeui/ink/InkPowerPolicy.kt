package app.omkar.lockedin.nativeui.ink

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import app.omkar.lockedin.nativeui.focus.FocusSessionBridge
import kotlinx.coroutines.delay

/**
 * v3.4.1.5 G5: Pure power policy for battery-aware ink throttling (<20% & not charging)
 * and focus-freeze (0fps wet layer when focus timer is running and idle >30s).
 */
object InkPowerPolicy {
    const val LOW_BATTERY_THRESHOLD_PCT = 20
    const val BATTERY_RECHECK_INTERVAL_MS = 60_000L
    const val FOCUS_IDLE_FREEZE_MS = 30_000L

    fun shouldThrottleForBattery(capacityPercent: Int, isCharging: Boolean): Boolean =
        !isCharging && capacityPercent in 0 until LOW_BATTERY_THRESHOLD_PCT

    fun shouldFreezeWetLayer(
        isFocusRunning: Boolean,
        nowMs: Long,
        lastTouchMs: Long,
        idleThresholdMs: Long = FOCUS_IDLE_FREEZE_MS
    ): Boolean = isFocusRunning && lastTouchMs > 0L && (nowMs - lastTouchMs) >= idleThresholdMs

    /** Frame-skip counter for ~30fps wet layer while battery-throttled (skips every 2nd frame). */
    fun shouldSkipFrame(throttled: Boolean, frameCounter: Int): Boolean =
        throttled && (frameCounter and 1) != 0

    fun isPredictionEnabled(
        baseEnabled: Boolean,
        reducedMotion: Boolean,
        batteryThrottled: Boolean
    ): Boolean = baseEnabled && !reducedMotion && !batteryThrottled

    /**
     * Reads battery capacity (%) and charging state via [BatteryManager] with sticky-intent fallback.
     */
    fun readBatterySnapshot(context: Context): Pair<Int, Boolean> = runCatching {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val capFromBm = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        val level = sticky?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = (sticky?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100).coerceAtLeast(1)
        val capFallback = if (level >= 0) (level * 100) / scale else -1
        val capacity = if (capFromBm in 0..100) capFromBm else capFallback

        val plugged = sticky?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val chargingFromSticky = plugged == BatteryManager.BATTERY_PLUGGED_AC ||
            plugged == BatteryManager.BATTERY_PLUGGED_USB ||
            plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS
        val charging = (bm?.isCharging == true) || chargingFromSticky
        capacity to charging
    }.getOrDefault(100 to true)
}

/**
 * Tracks whether ink should throttle for low battery: checked on note open, every 60s while active,
 * and immediately on [Intent.ACTION_BATTERY_CHANGED].
 */
@Composable
fun rememberBatteryThrottledState(): State<Boolean> {
    val context = LocalContext.current
    val throttled = remember(context) {
        val (cap, charging) = InkPowerPolicy.readBatterySnapshot(context)
        mutableStateOf(InkPowerPolicy.shouldThrottleForBattery(cap, charging))
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val targetCtx = ctx ?: context
                val (cap, charging) = InkPowerPolicy.readBatterySnapshot(targetCtx)
                throttled.value = InkPowerPolicy.shouldThrottleForBattery(cap, charging)
            }
        }
        runCatching {
            context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    LaunchedEffect(context) {
        while (true) {
            delay(InkPowerPolicy.BATTERY_RECHECK_INTERVAL_MS)
            val (cap, charging) = InkPowerPolicy.readBatterySnapshot(context)
            throttled.value = InkPowerPolicy.shouldThrottleForBattery(cap, charging)
        }
    }

    return throttled
}

/** Observes [FocusSessionBridge.snapshot] running state for focus-freeze ink idle tracking. */
@Composable
fun rememberFocusRunningState(): State<Boolean> {
    val snapshot = FocusSessionBridge.snapshot.collectAsState()
    return remember(snapshot) { derivedStateOf { snapshot.value.isRunning } }
}
