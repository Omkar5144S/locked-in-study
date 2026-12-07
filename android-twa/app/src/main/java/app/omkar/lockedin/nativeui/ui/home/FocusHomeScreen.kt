package app.omkar.lockedin.nativeui.ui.home

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.omkar.lockedin.nativeui.data.EconomyState
import app.omkar.lockedin.nativeui.ui.theme.AmberDim
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.EmeraldDim
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.IndigoBright
import app.omkar.lockedin.nativeui.ui.theme.IndigoDim
import app.omkar.lockedin.nativeui.ui.theme.IndigoPrimary
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.SlateSurface
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.tactilePressResistance
import app.omkar.lockedin.nativeui.ui.theme.tactileStaggeredEntrance

@Composable
fun FocusHomeScreen(
    uiState: FocusUiState,
    economyState: EconomyState = EconomyState(),
    onSelectMode: (FocusMode) -> Unit,
    onAdjustCustomMinutes: (Int) -> Unit,
    onSubjectChange: (String) -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onToggleStrictMode: (Boolean) -> Unit,
    onToggleAllowYouTube: (Boolean) -> Unit = {},
    onToggleAllowPw: (Boolean) -> Unit = {},
    onToggleBlockShorts: (Boolean) -> Unit = {},
    onToggleFloatingHud: (Boolean) -> Unit = {},
    onOpenAppPicker: () -> Unit = {},
    onRefreshPermissions: () -> Unit = {},
    onOpenLeaderboard: () -> Unit = {},
    onFeedOrCheerPet: () -> Unit = {},
    onOpenStore: () -> Unit = {},
    onLogQuestionLap: () -> Unit = {},
    onFlagMistake: (String) -> Unit = {},
    onOpenNotebook: () -> Unit = {},
    onLaunchCbtMock: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val haptic = LocalHapticFeedback.current
    var showPermissionsSheet by remember { mutableStateOf(false) }
    var showMistakeDialog by remember { mutableStateOf(false) }
    var mistakeNoteInput by remember { mutableStateOf("") }

    LaunchedEffect(uiState.questionLapCueToken) {
        if (uiState.questionLapCueToken > 0) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        onRefreshPermissions()
    }

    // Smooth GPU ring interpolation across 1Hz ViewModel ticks (read in Draw phase)
    val animatedProgressState = animateFloatAsState(
        targetValue = uiState.progress,
        animationSpec = tween(durationMillis = if (uiState.isRunning) 900 else 300, easing = LinearEasing),
        label = "focus_ring_progress"
    )
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    if (isLandscape) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Pane: Large Landscape Desk-Clock Timer + Mode Pills
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FocusMode.entries.forEach { mode ->
                        val selected = uiState.mode == mode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) IndigoPrimary else SlateSurface)
                                .border(1.dp, if (selected) IndigoBright else SlateBorder, RoundedCornerShape(50))
                                .clickable(enabled = !uiState.isRunning) { onSelectMode(mode) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (mode == FocusMode.Custom) "Custom (${uiState.customMinutes}m)" else mode.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) TextPrimary else TextSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(IndigoDim.copy(alpha = 0.45f))
                            .border(1.dp, IndigoPrimary.copy(alpha = 0.5f), RoundedCornerShape(50))
                            .clickable(onClick = onLaunchCbtMock)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "CBT 180m",
                            style = MaterialTheme.typography.labelSmall,
                            color = IndigoBright,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier.size(210.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val activeAccent = if (uiState.isRunning) EmeraldFocus else IndigoPrimary
                    val activeGlow = if (uiState.isRunning) EmeraldFocus.copy(alpha = 0.22f) else IndigoPrimary.copy(alpha = 0.20f)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 12.dp.toPx()
                        val inset = strokeWidth / 2f + 6.dp.toPx()
                        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                        val topLeft = Offset(inset, inset)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(activeGlow, Color.Transparent),
                                center = center,
                                radius = size.minDimension * 0.52f
                            ),
                            radius = size.minDimension * 0.52f,
                            center = center
                        )
                        drawArc(
                            color = SlateElevated,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        val sweep = (animatedProgressState.value * 360f).coerceIn(0f, 360f)
                        if (sweep > 0f) {
                            drawArc(
                                brush = Brush.sweepGradient(colors = listOf(IndigoPrimary, activeAccent, IndigoBright)),
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = when {
                                uiState.isRunning -> "FOCUSING"
                                uiState.isPaused -> "PAUSED"
                                uiState.sessionJustCompleted -> "COMPLETED"
                                else -> "READY"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.isRunning) EmeraldFocus else TextSecondary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = uiState.formattedTime,
                            style = MaterialTheme.typography.displayMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "${uiState.todayFocusMinutes}m today",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldFocus
                        )
                    }
                }
            }

            // Right Pane: Subject Tags + Start Focus + Live Question Lap / Mistake Counter
            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                OutlinedTextField(
                    value = uiState.subjectTag,
                    onValueChange = onSubjectChange,
                    singleLine = true,
                    placeholder = { Text("What are you studying?", color = TextMuted) },
                    label = { Text("Subject / Task Tag") },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SlateSurface,
                        unfocusedContainerColor = SlateSurface,
                        focusedBorderColor = IndigoPrimary,
                        unfocusedBorderColor = SlateBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedLabelColor = IndigoBright,
                        unfocusedLabelColor = TextSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (uiState.streamSubjects.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.streamSubjects.forEach { tag ->
                            val selected = uiState.subjectTag.equals(tag, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) IndigoPrimary else SlateSurface)
                                    .border(1.dp, if (selected) IndigoBright else SlateBorder, RoundedCornerShape(50))
                                    .clickable { onSubjectChange(tag) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) TextPrimary else TextSecondary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(IndigoDim.copy(alpha = 0.45f))
                            .border(1.dp, IndigoPrimary.copy(alpha = 0.5f), RoundedCornerShape(50))
                            .clickable(onClick = onLaunchCbtMock)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "CBT 180m",
                            style = MaterialTheme.typography.labelSmall,
                            color = IndigoBright,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                // Live Question Lap & Mistake Counter
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .tactilePressResistance()
                            .clip(RoundedCornerShape(50))
                            .background(if (uiState.questionLapOverTwoMinutes) AmberDim.copy(alpha = 0.45f) else SlateElevated)
                            .border(1.dp, if (uiState.questionLapOverTwoMinutes) AmberStreak else SlateBorder, RoundedCornerShape(50))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onLogQuestionLap()
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Log question lap",
                            tint = if (uiState.questionLapOverTwoMinutes) AmberStreak else EmeraldFocus,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "+1 Q • ${uiState.sessionQuestionsSolved} (${uiState.formattedQuestionLap})",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (uiState.questionLapOverTwoMinutes) AmberStreak else TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                    Row(
                        modifier = Modifier
                            .tactilePressResistance()
                            .clip(RoundedCornerShape(50))
                            .background(SlateElevated)
                            .border(1.dp, SlateBorder, RoundedCornerShape(50))
                            .clickable {
                                mistakeNoteInput = ""
                                showMistakeDialog = true
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Flag, contentDescription = "Flag mistake", tint = AmberStreak, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        val mistakeCount = uiState.sessionMistakeNotes.size
                        Text(
                            text = if (mistakeCount > 0) "Flag ($mistakeCount)" else "Flag",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = if (uiState.isRunning) onPause else onStartOrResume,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .tactilePressResistance(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (uiState.isRunning) SlateElevated else IndigoPrimary,
                            contentColor = TextPrimary
                        )
                    ) {
                        Icon(
                            imageVector = if (uiState.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                uiState.isRunning -> "Pause"
                                uiState.isPaused -> "Resume"
                                else -> "Start Focus"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    OutlinedButton(
                        onClick = onReset,
                        modifier = Modifier
                            .height(48.dp)
                            .tactilePressResistance(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = SlateSurface,
                            contentColor = TextSecondary
                        )
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reset", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset")
                    }
                }
            }
        }
    } else {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        // Mode Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FocusMode.entries.forEach { mode ->
                val selected = uiState.mode == mode
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) IndigoPrimary else SlateSurface)
                        .border(
                            width = 1.dp,
                            color = if (selected) IndigoBright else SlateBorder,
                            shape = RoundedCornerShape(50)
                        )
                        .clickable(enabled = !uiState.isRunning) { onSelectMode(mode) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = if (mode == FocusMode.Custom) "Custom (${uiState.customMinutes}m)" else mode.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) TextPrimary else TextSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(IndigoDim.copy(alpha = 0.45f))
                    .border(1.dp, IndigoPrimary.copy(alpha = 0.5f), RoundedCornerShape(50))
                    .clickable(onClick = onLaunchCbtMock)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    text = "CBT 180m",
                    style = MaterialTheme.typography.labelMedium,
                    color = IndigoBright,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // Custom duration stepper
        AnimatedVisibility(visible = uiState.mode == FocusMode.Custom && !uiState.isRunning) {
            Row(
                modifier = Modifier
                    .padding(top = 12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.linearGradient(listOf(Color(0xFF171716), Color(0xFF0B0B0D))))
                    .border(1.dp, SlateBorder, RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FilledTonalIconButton(
                    onClick = { onAdjustCustomMinutes(-5) },
                    modifier = Modifier.size(32.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = SlateElevated,
                        contentColor = TextPrimary
                    )
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease 5 minutes", modifier = Modifier.size(16.dp))
                }
                Text(
                    text = "${uiState.customMinutes} min",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                FilledTonalIconButton(
                    onClick = { onAdjustCustomMinutes(5) },
                    modifier = Modifier.size(32.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = SlateElevated,
                        contentColor = TextPrimary
                    )
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase 5 minutes", modifier = Modifier.size(16.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Circular Progress Ring + Tabular Timer
        Box(
            modifier = Modifier.size(252.dp),
            contentAlignment = Alignment.Center
        ) {
            val activeAccent = if (uiState.isRunning) EmeraldFocus else IndigoPrimary
            val activeGlow = if (uiState.isRunning) EmeraldFocus.copy(alpha = 0.22f) else IndigoPrimary.copy(alpha = 0.20f)

            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 14.dp.toPx()
                val inset = strokeWidth / 2f + 8.dp.toPx()
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val topLeft = Offset(inset, inset)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(activeGlow, Color.Transparent),
                        center = center,
                        radius = size.minDimension * 0.52f
                    ),
                    radius = size.minDimension * 0.52f,
                    center = center
                )

                drawArc(
                    color = SlateElevated,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                val sweep = (animatedProgressState.value * 360f).coerceIn(0f, 360f)
                if (sweep > 0f) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(IndigoPrimary, activeAccent, IndigoBright)
                        ),
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = when {
                        uiState.isRunning -> "FOCUSING"
                        uiState.isPaused -> "PAUSED"
                        uiState.sessionJustCompleted -> "COMPLETED"
                        else -> "READY"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (uiState.isRunning) EmeraldFocus else TextSecondary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = uiState.formattedTime,
                    style = MaterialTheme.typography.displayLarge,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Brush.linearGradient(listOf(Color(0xFF171716), Color(0xFF0B0B0D))))
                            .border(1.dp, SlateBorder, RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = EmeraldFocus,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "${uiState.todayFocusMinutes}m today",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(AmberDim.copy(alpha = 0.25f))
                            .border(1.dp, AmberStreak.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .clickable(onClick = onOpenLeaderboard)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = "Open Focus Leaderboard",
                            tint = AmberStreak,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Ranks",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberStreak,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Tactile Phone-Down 1.5x Multiplier Badge
        AnimatedVisibility(visible = uiState.isPhoneDownActive) {
            Row(
                modifier = Modifier
                    .padding(top = 10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(EmeraldDim.copy(alpha = 0.45f))
                    .border(1.dp, EmeraldFocus.copy(alpha = 0.65f), RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhonelinkLock,
                    contentDescription = null,
                    tint = EmeraldFocus,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Phone Down • 1.5x Active",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldFocus
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Subject / Task Tag Input
        OutlinedTextField(
            value = uiState.subjectTag,
            onValueChange = onSubjectChange,
            singleLine = true,
            placeholder = {
                Text("What are you studying? (e.g., Rotational Motion)", color = TextMuted)
            },
            label = { Text("Subject / Task Tag") },
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SlateSurface,
                unfocusedContainerColor = SlateSurface,
                focusedBorderColor = IndigoPrimary,
                unfocusedBorderColor = SlateBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                focusedLabelColor = IndigoBright,
                unfocusedLabelColor = TextSecondary
            ),
            modifier = Modifier.fillMaxWidth()
        )

        if (uiState.streamSubjects.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                uiState.streamSubjects.forEach { tag ->
                    val selected = uiState.subjectTag.equals(tag, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) IndigoPrimary else SlateSurface)
                            .border(
                                width = 1.dp,
                                color = if (selected) IndigoBright else SlateBorder,
                                shape = RoundedCornerShape(50)
                            )
                            .clickable { onSubjectChange(tag) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) TextPrimary else TextSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // JEE Question Lap & Flag Mistake Row (shown while timer is running)
        AnimatedVisibility(visible = uiState.isRunning) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .tactilePressResistance()
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (uiState.questionLapOverTwoMinutes) AmberDim.copy(alpha = 0.45f)
                            else SlateElevated
                        )
                        .border(
                            1.dp,
                            if (uiState.questionLapOverTwoMinutes) AmberStreak else SlateBorder,
                            RoundedCornerShape(50)
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onLogQuestionLap()
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Log question lap",
                        tint = if (uiState.questionLapOverTwoMinutes) AmberStreak else EmeraldFocus,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "+1 Q (2:00 Lap) • ${uiState.sessionQuestionsSolved} (${uiState.formattedQuestionLap})",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (uiState.questionLapOverTwoMinutes) AmberStreak else TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                Row(
                    modifier = Modifier
                        .tactilePressResistance()
                        .clip(RoundedCornerShape(50))
                        .background(SlateElevated)
                        .border(1.dp, SlateBorder, RoundedCornerShape(50))
                        .clickable {
                            mistakeNoteInput = ""
                            showMistakeDialog = true
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = "Flag mistake",
                        tint = AmberStreak,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    val mistakeCount = uiState.sessionMistakeNotes.size
                    Text(
                        text = if (mistakeCount > 0) "Flag ($mistakeCount)" else "Flag Mistake",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        // Start / Pause / Reset Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = if (uiState.isRunning) onPause else onStartOrResume,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .tactilePressResistance(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.isRunning) SlateElevated else IndigoPrimary,
                    contentColor = TextPrimary
                )
            ) {
                Icon(
                    imageVector = if (uiState.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        uiState.isRunning -> "Pause"
                        uiState.isPaused -> "Resume"
                        else -> "Start Focus"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }

            OutlinedButton(
                onClick = onReset,
                modifier = Modifier
                    .height(52.dp)
                    .tactilePressResistance(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SlateSurface,
                    contentColor = TextSecondary
                )
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Reset", modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Reset")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Strict Focus Mode Card (wired to FocusAccessibilityService)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .tactileStaggeredEntrance(0)
                .tactilePressResistance()
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF171716), Color(0xFF0B0B0D))))
                .border(
                    width = 1.dp,
                    color = if (uiState.strictModeEnabled) EmeraldFocus.copy(alpha = 0.55f) else SlateBorder,
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (uiState.strictModeEnabled) EmeraldDim else IndigoDim.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (uiState.strictModeEnabled) EmeraldFocus else IndigoBright,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Strict Focus Mode",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = if (uiState.accessibilityEnabled) {
                            "Blocks Shorts/Reels & distracting apps"
                        } else {
                            "Tap switch or Setup Permissions below"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.accessibilityEnabled) TextSecondary else IndigoBright
                    )
                }
            }
            Switch(
                checked = uiState.strictModeEnabled,
                onCheckedChange = { enabled ->
                    if (enabled && !uiState.accessibilityEnabled) {
                        showPermissionsSheet = true
                    } else {
                        onToggleStrictMode(enabled)
                    }
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianBg,
                    checkedTrackColor = EmeraldFocus,
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = SlateElevated
                )
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Study Apps Allowed (YouTube / PW) Control Card — accessible in setup & active timer
        StudyAppsWhitelistCard(
            uiState = uiState,
            onToggleAllowYouTube = onToggleAllowYouTube,
            onToggleAllowPw = onToggleAllowPw,
            onToggleBlockShorts = onToggleBlockShorts,
            onToggleFloatingHud = onToggleFloatingHud,
            onOpenAppPicker = onOpenAppPicker,
            onOpenSetupSheet = { showPermissionsSheet = true }
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Study Companion & Store Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .tactileStaggeredEntrance(2)
                .tactilePressResistance()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.surface)
                .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Pets,
                        contentDescription = null,
                        tint = palette.primaryBright,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "${economyState.activePet.displayName} • Lv.${economyState.petLevel}",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Mood: ${economyState.petMood.label} • ${economyState.coins} 🪙",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onFeedOrCheerPet,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cheer", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = onOpenStore,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storefront,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Store", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                    }
                }
            }
            LinearProgressIndicator(
                progress = { economyState.petLevelProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(50)),
                color = palette.primaryBright,
                trackColor = palette.elevated
            )
        }

        Spacer(modifier = Modifier.height(92.dp))
    }
    }

    if (showPermissionsSheet) {
        StudyAppsPermissionsSetupSheet(
            hasAccessibility = uiState.accessibilityEnabled,
            hasUsageAccess = uiState.hasUsagePermission,
            hasOverlay = uiState.hasOverlayPermission,
            onRefresh = onRefreshPermissions,
            onDismiss = { showPermissionsSheet = false }
        )
    }

    if (showMistakeDialog) {
        AlertDialog(
            onDismissRequest = { showMistakeDialog = false },
            containerColor = SlateSurface,
            title = {
                Text(
                    text = "Flag Mistake",
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                OutlinedTextField(
                    value = mistakeNoteInput,
                    onValueChange = { mistakeNoteInput = it.take(120) },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = "e.g., Sign error in buffer pH",
                            color = TextMuted
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = IndigoPrimary,
                        unfocusedBorderColor = SlateBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = mistakeNoteInput.trim()
                        if (trimmed.isNotEmpty()) {
                            onFlagMistake(trimmed)
                        }
                        showMistakeDialog = false
                    }
                ) {
                    Text("Save Note", color = EmeraldFocus, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMistakeDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun StudyAppsWhitelistCard(
    uiState: FocusUiState,
    onToggleAllowYouTube: (Boolean) -> Unit,
    onToggleAllowPw: (Boolean) -> Unit,
    onToggleBlockShorts: (Boolean) -> Unit,
    onToggleFloatingHud: (Boolean) -> Unit,
    onOpenAppPicker: () -> Unit,
    onOpenSetupSheet: () -> Unit
) {
    val context = LocalContext.current
    val permsReady = uiState.accessibilityEnabled && uiState.hasUsagePermission
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .tactileStaggeredEntrance(1)
            .tactilePressResistance()
            .clip(RoundedCornerShape(16.dp))
            .background(SlateSurface)
            .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(EmeraldDim.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.School,
                        contentDescription = null,
                        tint = EmeraldFocus,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Study Apps Allowed (YouTube / PW)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    Text(
                        text = if (permsReady) "Guard ready • Lectures stay uninterrupted" else "Tap Setup to finish Accessibility & Usage Access",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (permsReady) EmeraldFocus else AmberStreak
                    )
                }
            }
            OutlinedButton(
                onClick = onOpenSetupSheet,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(if (permsReady) "Status" else "Setup", style = MaterialTheme.typography.labelSmall)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AllowlistChipToggle(
                label = "YouTube Lectures",
                selected = uiState.allowYouTubeStudy,
                onClick = { onToggleAllowYouTube(!uiState.allowYouTubeStudy) }
            )
            AllowlistChipToggle(
                label = "Physics Wallah (PW)",
                selected = uiState.allowPhysicsWallah,
                onClick = { onToggleAllowPw(!uiState.allowPhysicsWallah) }
            )
            AllowlistChipToggle(
                label = "Block Shorts",
                selected = uiState.blockShortsInFocus,
                onClick = { onToggleBlockShorts(!uiState.blockShortsInFocus) }
            )
            AllowlistChipToggle(
                label = "Floating HUD Bubble",
                selected = uiState.floatingHudEnabled && uiState.hasOverlayPermission,
                onClick = {
                    if (!uiState.hasOverlayPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    } else {
                        onToggleFloatingHud(!uiState.floatingHudEnabled)
                    }
                }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "A11y: ${if (uiState.accessibilityEnabled) "Active" else "Off"} • Usage: ${if (uiState.hasUsagePermission) "Active" else "Off"}",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            OutlinedButton(
                onClick = onOpenAppPicker,
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("More Study Apps", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun AllowlistChipToggle(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) EmeraldDim.copy(alpha = 0.55f) else SlateElevated)
            .border(
                width = 1.dp,
                color = if (selected) EmeraldFocus.copy(alpha = 0.7f) else SlateBorder,
                shape = RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = if (selected) "✓ $label" else label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = if (selected) EmeraldFocus else TextSecondary,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudyAppsPermissionsSetupSheet(
    hasAccessibility: Boolean,
    hasUsageAccess: Boolean,
    hasOverlay: Boolean,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        onRefresh()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Study-App Guard & Permissions",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Enable these Android permissions so LOCKED-IN blocks distracting apps & Shorts without interrupting YouTube lectures or Physics Wallah.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            PermissionStepRow(
                stepNumber = "1",
                title = "Accessibility Guard",
                subtitle = if (hasAccessibility) "Active — Shorts shield & app guard ready" else "Settings → Downloaded/Installed Apps → LOCKED-IN → Turn On",
                granted = hasAccessibility,
                icon = Icons.Rounded.AccessibilityNew,
                buttonLabel = if (hasAccessibility) "Granted" else "Open Accessibility",
                onAction = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
            )

            PermissionStepRow(
                stepNumber = "2",
                title = "Usage Access",
                subtitle = if (hasUsageAccess) "Active — accurately detects YouTube & PW sessions" else "Allow Usage Access for LOCKED-IN to detect study vs distracting apps",
                granted = hasUsageAccess,
                icon = Icons.Rounded.QueryStats,
                buttonLabel = if (hasUsageAccess) "Granted" else "Open Usage Access",
                onAction = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
            )

            PermissionStepRow(
                stepNumber = "3",
                title = "Display Over Other Apps",
                subtitle = if (hasOverlay) "Active — gentle return reminders enabled" else "Allows LOCKED-IN to show a gentle focus reminder card",
                granted = hasOverlay,
                icon = Icons.Rounded.Layers,
                buttonLabel = if (hasOverlay) "Granted" else "Open Overlay",
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                }
            )

            Button(
                onClick = {
                    onRefresh()
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary, contentColor = TextPrimary)
            ) {
                Text("Done")
            }
        }
    }
}

@Composable
private fun PermissionStepRow(
    stepNumber: String,
    title: String,
    subtitle: String,
    granted: Boolean,
    icon: ImageVector,
    buttonLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SlateElevated)
            .border(
                1.dp,
                if (granted) EmeraldFocus.copy(alpha = 0.45f) else SlateBorder,
                RoundedCornerShape(14.dp)
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (granted) EmeraldDim else IndigoDim.copy(alpha = 0.5f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) EmeraldFocus else IndigoBright,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Step $stepNumber · $title",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) EmeraldFocus else TextSecondary
            )
        }
        OutlinedButton(
            onClick = onAction,
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(buttonLabel, style = MaterialTheme.typography.labelSmall)
        }
    }
}
