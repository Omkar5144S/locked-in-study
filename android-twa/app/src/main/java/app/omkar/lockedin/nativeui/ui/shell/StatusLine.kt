package app.omkar.lockedin.nativeui.ui.shell

import app.omkar.lockedin.nativeui.haptics.hapticClickable
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.audio.SoundscapeMixLogic
import app.omkar.lockedin.nativeui.audio.SoundscapeState
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlin.math.roundToInt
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
    val time = java.time.Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalTime()
    return String.format(Locale.US, "%02d:%02d", time.hour, time.minute)
}

data class TimeAndBatterySnapshot(
    val clock: String,
    val batteryPercent: Int,
    val isCharging: Boolean
)

/**
 * Shared singleton provider so StatusLine and LandscapeCommandTopBar share
 * a single ACTION_BATTERY_CHANGED BroadcastReceiver and clock state.
 */
object TimeAndBatteryProvider {
    private val lock = Any()
    private var refCount = 0
    private var receiver: BroadcastReceiver? = null
    private var registeredContext: Context? = null
    private val _state = MutableStateFlow(
        TimeAndBatterySnapshot(
            clock = formatStatusClock(System.currentTimeMillis()),
            batteryPercent = 100,
            isCharging = false
        )
    )
    val state: StateFlow<TimeAndBatterySnapshot> = _state

    val activeReceiverCount: Int
        get() = synchronized(lock) { if (receiver != null) 1 else 0 }

    fun acquire(context: Context) {
        val appCtx = context.applicationContext
        synchronized(lock) {
            refCount++
            if (receiver != null) return
            val initial = appCtx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            _state.value = TimeAndBatterySnapshot(
                clock = formatStatusClock(System.currentTimeMillis()),
                batteryPercent = batteryPercent(initial).coerceIn(0, 100),
                isCharging = isCharging(initial)
            )
            val rx = object : BroadcastReceiver() {
                override fun onReceive(c: Context, intent: Intent?) {
                    val cur = _state.value
                    val pct = batteryPercent(intent).coerceIn(0, 100)
                    val nowCharging = isCharging(intent)
                    if (batteryFifthChanged(cur.batteryPercent, pct) || nowCharging != cur.isCharging) {
                        _state.value = cur.copy(batteryPercent = pct, isCharging = nowCharging)
                    }
                }
            }
            appCtx.registerReceiver(rx, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            receiver = rx
            registeredContext = appCtx
        }
    }

    fun release() {
        synchronized(lock) {
            refCount = (refCount - 1).coerceAtLeast(0)
            if (refCount > 0) return
            val rx = receiver
            val ctx = registeredContext
            receiver = null
            registeredContext = null
            if (rx != null && ctx != null) {
                runCatching { ctx.unregisterReceiver(rx) }
            }
        }
    }

    fun tickClock(nowMs: Long = System.currentTimeMillis()) {
        val formatted = formatStatusClock(nowMs)
        if (_state.value.clock != formatted) {
            _state.value = _state.value.copy(clock = formatted)
        }
    }
}

@Composable
fun rememberTimeAndBatteryState(): TimeAndBatterySnapshot {
    val context = LocalContext.current
    DisposableEffect(context) {
        TimeAndBatteryProvider.acquire(context)
        onDispose { TimeAndBatteryProvider.release() }
    }
    LaunchedEffect(Unit) {
        while (true) {
            TimeAndBatteryProvider.tickClock()
            delay(60_000)
        }
    }
    val snap by TimeAndBatteryProvider.state.collectAsState()
    return snap
}

@Composable
fun StatusLine(
    isFocusRunning: Boolean,
    elapsedMs: Long,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val timeStyle = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
    val snapshot = rememberTimeAndBatteryState()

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
            text = snapshot.clock,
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
                text = "${snapshot.batteryPercent}%",
                style = timeStyle,
                color = if (snapshot.isCharging) EmeraldFocus else palette.textSecondary
            )
            if (snapshot.isCharging) {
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

val LandscapeCommandBarHeight = 44.dp

/**
 * Pinned landscape command bar (H5 v2.5.0): Focus Timer + Micro-Goal + Ambient Soundscape
 * mini-pill with compact dual-layer mixer popover, display-cutout safe insets, and tabular clock.
 */
@Composable
fun LandscapeCommandTopBar(
    isFocusRunning: Boolean,
    formattedTimer: String,
    microGoal: String,
    fallbackSubjectTag: String,
    soundscapeState: SoundscapeState,
    soundscapeMiniPillExpanded: Boolean,
    onToggleFocusTimer: () -> Unit,
    onUpdateMicroGoal: (String) -> Unit,
    onToggleSoundscapePlayPause: () -> Unit,
    onToggleSoundscapeMiniPill: (Boolean) -> Unit,
    onPrimaryVolumeChange: (Float) -> Unit,
    onToggleSecondaryLayer: (Boolean) -> Unit,
    onSecondaryVolumeChange: (Float) -> Unit,
    onOpenSoundscapesSheet: () -> Unit,
    onDialogOpenChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val timeStyle = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
    val snapshot = rememberTimeAndBatteryState()

    var showMicroGoalDialog by remember { mutableStateOf(false) }
    var microGoalDraft by remember(microGoal) { mutableStateOf(microGoal) }

    LaunchedEffect(showMicroGoalDialog) {
        onDialogOpenChanged(showMicroGoalDialog)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.surface1)
            .windowInsetsPadding(
                WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
            )
            .height(LandscapeCommandBarHeight)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Left: Clock + Pinned Focus Timer Pill
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = snapshot.clock,
                style = timeStyle,
                color = palette.textSecondary,
                maxLines = 1,
                softWrap = false
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (isFocusRunning) EmeraldFocus.copy(alpha = 0.16f) else palette.surface2
                    )
                    .border(
                        1.dp,
                        if (isFocusRunning) EmeraldFocus.copy(alpha = 0.55f) else palette.border,
                        RoundedCornerShape(50)
                    )
                    .clickable(onClick = onToggleFocusTimer)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isFocusRunning) EmeraldFocus else palette.textMuted)
                )
                Text(
                    text = formattedTimer,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    softWrap = false
                )
                Icon(
                    imageVector = if (isFocusRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isFocusRunning) "Pause focus timer" else "Start focus timer",
                    tint = if (isFocusRunning) EmeraldFocus else palette.primaryBright,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        // Center: Micro-Goal Pill
        val displayGoal = microGoal.ifBlank {
            fallbackSubjectTag.ifBlank { "Set micro-goal" }
        }
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .clip(RoundedCornerShape(50))
                    .background(palette.surface2)
                    .border(1.dp, palette.border, RoundedCornerShape(50))
                    .hapticClickable {
                        microGoalDraft = microGoal
                        showMicroGoalDialog = true
                    }
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = displayGoal,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (microGoal.isNotBlank()) palette.textPrimary else palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit micro-goal",
                    tint = palette.textMuted,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        // Right: Ambient Soundscape Mini-Pill + Battery
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (soundscapeState.isPlaying) palette.primary.copy(alpha = 0.2f) else palette.surface2
                        )
                        .border(
                            1.dp,
                            if (soundscapeState.isPlaying) palette.primaryBright.copy(alpha = 0.6f) else palette.border,
                            RoundedCornerShape(50)
                        )
                        .hapticClickable { onToggleSoundscapeMiniPill(!soundscapeMiniPillExpanded) }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Headphones,
                        contentDescription = "Ambient soundscape mixer",
                        tint = if (soundscapeState.isPlaying) palette.primaryBright else palette.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = SoundscapeMixLogic.formatMixSummary(soundscapeState),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 150.dp)
                    )
                    Icon(
                        imageVector = if (soundscapeState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (soundscapeState.isPlaying) "Pause soundscape" else "Play soundscape",
                        tint = if (soundscapeState.isPlaying) EmeraldFocus else palette.textSecondary,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable(onClick = onToggleSoundscapePlayPause)
                    )
                }

                DropdownMenu(
                    expanded = soundscapeMiniPillExpanded,
                    onDismissRequest = { onToggleSoundscapeMiniPill(false) }
                ) {
                    Column(
                        modifier = Modifier
                            .width(260.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = soundscapeState.activeTrack.title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${(soundscapeState.primaryVolume * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primaryBright
                            )
                        }
                        Slider(
                            value = soundscapeState.primaryVolume,
                            onValueChange = onPrimaryVolumeChange,
                            valueRange = 0f..1f
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Layer: ${soundscapeState.secondaryTrack.title}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = soundscapeState.secondaryEnabled,
                                onCheckedChange = onToggleSecondaryLayer
                            )
                        }
                        if (soundscapeState.secondaryEnabled) {
                            Slider(
                                value = soundscapeState.secondaryVolume,
                                onValueChange = onSecondaryVolumeChange,
                                valueRange = 0f..1f
                            )
                        }
                        TextButton(
                            onClick = {
                                onToggleSoundscapeMiniPill(false)
                                onOpenSoundscapesSheet()
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("All Soundscapes")
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${snapshot.batteryPercent}%",
                    style = timeStyle,
                    color = if (snapshot.isCharging) EmeraldFocus else palette.textSecondary,
                    maxLines = 1,
                    softWrap = false
                )
                if (snapshot.isCharging) {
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

    if (showMicroGoalDialog) {
        GlassAlertDialog(
            onDismissRequest = { showMicroGoalDialog = false },
            title = { Text("Session Micro-Goal") },
            text = {
                OutlinedTextField(
                    value = microGoalDraft,
                    onValueChange = { microGoalDraft = it.take(WorkspaceLayoutPolicy.MAX_MICRO_GOAL_CHARS) },
                    placeholder = { Text("e.g., Rotational Dynamics 20 PYQs") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateMicroGoal(microGoalDraft)
                        showMicroGoalDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        if (microGoal.isNotBlank()) {
                            onUpdateMicroGoal("")
                        }
                        showMicroGoalDialog = false
                    }
                ) { Text(if (microGoal.isNotBlank()) "Clear" else "Cancel") }
            }
        )
    }
}
