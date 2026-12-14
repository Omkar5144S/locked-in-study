package app.omkar.lockedin.nativeui.ui.shell

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

/** Fixed height of the in-app status line. */
val StatusLineHeight = 28.dp

/** Battery level changes only surface once per 5% step. */
fun batteryFifth(levelPercent: Int): Int = levelPercent / 5

fun batteryFifthChanged(lastPercent: Int, newPercent: Int): Boolean =
    batteryFifth(lastPercent) != batteryFifth(newPercent)

/** Elapsed focus time shown in the status line centre ("12m", "1h 12m"). */
fun formatElapsed(elapsedMs: Long): String = when {
    elapsedMs < 60_000 -> "< 1m"
    elapsedMs >= 3_600_000 -> "${elapsedMs / 3_600_000}h ${(elapsedMs % 3_600_000) / 60_000}m"
    else -> "${elapsedMs / 60_000}m"
}

/** HH:mm clock with tabular numerals. */
fun formatStatusClock(millis: Long): String {
    val time = LocalTime.ofInstant(java.time.Instant.ofEpochMilli(millis), ZoneId.systemDefault())
    return String.format(Locale.US, "%02d:%02d", time.hour, time.minute)
}

@Composable
fun StatusLine(
    isFocusRunning: Boolean,
    elapsedMs: Long,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val context = LocalContext.current
    val timeStyle = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")

    var clock = remember { mutableStateOf(formatStatusClock(System.currentTimeMillis())) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            clock.value = formatStatusClock(System.currentTimeMillis())
        }
    }

    var battery = remember { mutableStateOf(readBatteryPercent(context)) }
    var charging = remember { mutableStateOf(readBatteryCharging(context)) }
    var lastFifth = remember { mutableStateOf(batteryFifth(battery.value)) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent?) {
                val pct = batteryPercent(intent)
                val nowCharging = isCharging(intent)
                if (batteryFifthChanged(battery.value, pct) || nowCharging != charging.value) {
                    lastFifth.value = batteryFifth(pct)
                    battery.value = pct.coerceIn(0, 100)
                    charging.value = nowCharging
                }
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        context.registerReceiver(receiver, filter)
        onDispose { context.unregisterReceiver(receiver) }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.surface1)
            .windowInsetsPadding(
                WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
            )
            .height(StatusLineHeight),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: clock, tabular numerals so the minute tick never shifts the row.
        Text(
            text = clock.value,
            style = timeStyle,
            color = palette.textSecondary,
            modifier = Modifier.weight(1f)
        )

        // Centre: focus state + elapsed, only while a session is active.
        Spacer(modifier = Modifier.weight(1f))
        if (isFocusRunning) {
            Text(
                text = "● ${stringResource(R.string.focus_state_active)} ${formatElapsed(elapsedMs)}",
                style = timeStyle,
                color = palette.textSecondary,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.weight(1f))

        // Right: battery percent + charging indicator (emerald dot while charging).
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "${battery.value}%",
                style = timeStyle,
                color = if (charging.value) EmeraldFocus else palette.textSecondary
            )
            if (charging.value) {
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(EmeraldFocus)
                )
            }
        }
    }
}

private fun batteryPercent(intent: Intent?): Int {
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = (intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100).coerceAtLeast(1)
    return if (level in 0..100) level else level * 100 / scale
}

private fun isCharging(intent: Intent?): Boolean {
    val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
    return plugged == BatteryManager.BATTERY_PLUGGED_AC ||
        plugged == BatteryManager.BATTERY_PLUGGED_USB ||
        plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS
}

/** Sticky-intent snapshot: battery percent (0-100). */
private fun readBatteryPercent(context: Context): Int =
    batteryPercent(context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))

/** Sticky-intent snapshot: true when AC/USB/wireless charging. */
private fun readBatteryCharging(context: Context): Boolean =
    isCharging(context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
