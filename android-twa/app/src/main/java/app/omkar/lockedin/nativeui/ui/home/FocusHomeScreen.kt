package app.omkar.lockedin.nativeui.ui.home
import app.omkar.lockedin.nativeui.ui.theme.rememberLockedInHaptics
import app.omkar.lockedin.nativeui.ui.theme.Dimens

import app.omkar.lockedin.nativeui.ui.theme.LockedInColors

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.omkar.lockedin.nativeui.data.EconomyState
import app.omkar.lockedin.nativeui.data.MistakeErrorClass
import app.omkar.lockedin.nativeui.ui.theme.WindowWidthTier
import app.omkar.lockedin.nativeui.ui.theme.windowWidthTier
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusHomeScreen(
    uiState: FocusUiState,
    economyState: EconomyState = EconomyState(),
    onSelectMode: (FocusMode) -> Unit,
    onAdjustCustomMinutes: (Int) -> Unit,
    onAdjustDurationMinutes: (Int) -> Unit = {},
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
    onFlagMistake: (String, MistakeErrorClass) -> Unit = { _, _ -> },
    onToggleLectureSession: (Boolean) -> Unit = {},
    onLogLectureCheckpoint: () -> Unit = {},
    onStartPowerBreak: (Int) -> Unit = {},
    onResumeSameSubjectFromBreak: () -> Unit = {},
    onSkipPowerBreak: () -> Unit = {},
    onEmergencyExitStrictSession: (String) -> Unit = {},
    onOpenNotebook: () -> Unit = {},
    onLaunchCbtMock: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val haptics = rememberLockedInHaptics()
    val context = LocalContext.current
    // R5: ask for notifications only when a focus session actually starts.
    val notificationPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { }
    val startWithNotificationPermission: () -> Unit = {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.POST_NOTIFICATIONS
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        onStartOrResume()
    }
    var showPermissionsSheet by remember { mutableStateOf(false) }
    var showMistakeDialog by remember { mutableStateOf(false) }
    var mistakeNoteInput by remember { mutableStateOf("") }
    var selectedErrorClass by remember { mutableStateOf(MistakeErrorClass.CONCEPT) }
    var showStrictCommitmentDialog by remember { mutableStateOf(false) }
    var showEmergencyExitDialog by remember { mutableStateOf(false) }
    var emergencyExitInput by remember { mutableStateOf("") }
    val reducedMotion = rememberReducedMotionFlag()

    LaunchedEffect(uiState.sessionJustCompleted) {
        if (uiState.sessionJustCompleted) haptics.timerComplete()
    }

    LaunchedEffect(uiState.questionLapCueToken) {
        if (uiState.questionLapCueToken > 0) {
            haptics.longPress()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        onRefreshPermissions()
    }

    // Smooth GPU ring interpolation across 1Hz ViewModel ticks (read in Draw phase)
    val animatedProgressState = animateFloatAsState(
        targetValue = uiState.progress,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = if (uiState.isRunning) 900 else 300, easing = LinearEasing),
        label = "focus_ring_progress"
    )
    val widthTier = windowWidthTier(LocalConfiguration.current.screenWidthDp)
    val isLandscape = widthTier == WindowWidthTier.STUDY_DECK_720

    if (isLandscape) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = Dimens.space4, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(Dimens.space4),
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
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(FocusMode.entries, key = { it.name }) { mode ->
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
                    item(key = "cbt_mock_pill") {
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
                        if (isLandscape && uiState.mode != FocusMode.Stopwatch) {
                            val timerFontSp = FocusTimerLogic.landscapeTimerFontSizeSp(uiState.formattedTime)
                            val landscapeTimerStyle = MaterialTheme.typography.displayMedium.copy(
                                fontSize = timerFontSp.sp,
                                lineHeight = (timerFontSp + 6f).sp,
                                fontFeatureSettings = "tnum"
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                TextButton(
                                    enabled = !uiState.strictLockActive,
                                    onClick = { onAdjustDurationMinutes(-5) },
                                    modifier = Modifier.size(width = 44.dp, height = 40.dp),
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text(
                                        "−5m",
                                        color = TextSecondary,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                RollingTimerDigits(
                                    formattedTime = uiState.formattedTime,
                                    style = landscapeTimerStyle,
                                    color = TextPrimary,
                                    reducedMotion = reducedMotion
                                )
                                TextButton(
                                    enabled = !uiState.strictLockActive,
                                    onClick = { onAdjustDurationMinutes(5) },
                                    modifier = Modifier.size(width = 44.dp, height = 40.dp),
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text(
                                        "+5m",
                                        color = TextSecondary,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        } else {
                            RollingTimerDigits(
                                formattedTime = uiState.formattedTime,
                                style = MaterialTheme.typography.displayMedium,
                                color = TextPrimary,
                                reducedMotion = rememberReducedMotionFlag()
                            )
                        }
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
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Top,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                OutlinedTextField(
                    value = uiState.subjectTag,
                    onValueChange = onSubjectChange,
                    singleLine = true,
                    placeholder = { Text("What are you studying?", color = TextMuted) },
                    label = { Text("Subject / Task Tag") },
                    shape = RoundedCornerShape(Dimens.radiusMd),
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
                        horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                    ) {
                        uiState.streamSubjects.forEach { tag ->
                            val selected = uiState.subjectTag.equals(tag, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) IndigoPrimary else SlateSurface)
                                    .border(1.dp, if (selected) IndigoBright else SlateBorder, RoundedCornerShape(50))
                                    .clickable { onSubjectChange(tag) }
                                    .padding(horizontal = Dimens.space3, vertical = 6.dp)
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
                Spacer(modifier = Modifier.height(10.dp))
                // Live Question Lap & Mistake Counter
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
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
                                haptics.confirm()
                                onLogQuestionLap()
                            }
                            .padding(horizontal = Dimens.space3, vertical = 8.dp),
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
                            .padding(horizontal = Dimens.space3, vertical = 8.dp),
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
                        onClick = {
                            when {
                                uiState.isRunning && !uiState.strictLockActive -> onPause()
                                uiState.isRunning && uiState.strictLockActive -> showEmergencyExitDialog = true
                                !uiState.isRunning && uiState.strictModeEnabled && !uiState.isPaused && uiState.mode != FocusMode.Stopwatch ->
                                    showStrictCommitmentDialog = true
                                else -> startWithNotificationPermission()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .tactilePressResistance(),
                        shape = RoundedCornerShape(Dimens.radiusMd),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (uiState.isRunning) SlateElevated else IndigoPrimary,
                            contentColor = TextPrimary
                        )
                    ) {
                        Icon(
                            imageVector = when {
                                uiState.isRunning && uiState.strictLockActive -> Icons.Rounded.Lock
                                uiState.isRunning -> Icons.Rounded.Pause
                                else -> Icons.Rounded.PlayArrow
                            },
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                uiState.isRunning && uiState.strictLockActive -> "Locked (${uiState.formattedTime})"
                                uiState.isRunning -> "Pause"
                                uiState.isPaused -> "Resume"
                                else -> "Start Focus"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            if (uiState.strictLockActive) showEmergencyExitDialog = true else onReset()
                        },
                        enabled = !uiState.strictLockActive,
                        modifier = Modifier
                            .height(48.dp)
                            .tactilePressResistance(),
                        shape = RoundedCornerShape(Dimens.radiusMd),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = SlateSurface,
                            contentColor = TextSecondary
                        )
                    ) {
                        Icon(
                            imageVector = if (uiState.strictLockActive) Icons.Rounded.Lock else Icons.Rounded.Refresh,
                            contentDescription = "Reset",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (uiState.strictLockActive) "Locked" else "Reset")
                    }
                }
            }
        }
    } else {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .animateContentSize(animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow))
            .padding(horizontal = Dimens.space5, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        // Mode Pills (edge-to-edge rail with 12.dp gutters so chips never clip on scroll)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
        ) {
            items(FocusMode.entries, key = { it.name }) { mode ->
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
                        .padding(horizontal = 10.dp, vertical = 7.dp)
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
            item(key = "cbt_mock_pill") {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(IndigoDim.copy(alpha = 0.45f))
                        .border(1.dp, IndigoPrimary.copy(alpha = 0.5f), RoundedCornerShape(50))
                        .clickable(onClick = onLaunchCbtMock)
                        .padding(horizontal = 10.dp, vertical = 7.dp)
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
        }

        // Custom duration stepper
        AnimatedVisibility(visible = uiState.mode == FocusMode.Custom && !uiState.isRunning) {
            Row(
                modifier = Modifier
                    .padding(top = Dimens.space3)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.linearGradient(listOf(LockedInColors.TranslucentSlate9007, LockedInColors.TranslucentSlate9005)))
                    .border(1.dp, SlateBorder, RoundedCornerShape(50))
                    .padding(horizontal = Dimens.space3, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.space3)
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

            MilestoneStreakParticles(
                completed = uiState.sessionJustCompleted,
                sessionToken = uiState.todayFocusMinutes,
                reducedMotion = reducedMotion,
                accentColor = EmeraldFocus,
                modifier = Modifier.matchParentSize()
            )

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
                RollingTimerDigits(
                    formattedTime = uiState.formattedTime,
                    style = MaterialTheme.typography.displayLarge,
                    color = TextPrimary,
                    reducedMotion = rememberReducedMotionFlag()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Brush.linearGradient(listOf(LockedInColors.TranslucentSlate9007, LockedInColors.TranslucentSlate9005)))
                            .border(1.dp, SlateBorder, RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = Dimens.space1),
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
                            .padding(horizontal = 9.dp, vertical = Dimens.space1),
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
            shape = RoundedCornerShape(Dimens.radiusMd),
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
                horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                verticalArrangement = Arrangement.spacedBy(Dimens.space2)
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
                            .padding(horizontal = Dimens.space3, vertical = 6.dp)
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

        // 10-Minute Power-Break Return Ramp Card
        AnimatedVisibility(visible = uiState.isPowerBreak || (!uiState.isRunning && !uiState.isPaused)) {
            if (uiState.isPowerBreak) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = Dimens.space3)
                        .clip(RoundedCornerShape(Dimens.radiusMd))
                        .background(EmeraldDim.copy(alpha = 0.35f))
                        .border(1.dp, EmeraldFocus.copy(alpha = 0.5f), RoundedCornerShape(Dimens.radiusMd))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Coffee, contentDescription = null, tint = EmeraldFocus, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${uiState.powerBreakDurationMinutes}m Power Break • ${uiState.formattedPowerBreakTime}",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TextButton(onClick = onSkipPowerBreak) {
                            Text("Skip", color = TextSecondary, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Button(
                        onClick = onResumeSameSubjectFromBreak,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(Dimens.radiusSm),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldFocus, contentColor = ObsidianBg)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        val resumeLabel = uiState.lastCompletedSubjectTag.ifBlank { "Same Subject" }
                        Text("Resume Same Subject ($resumeLabel)", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(if (uiState.isLectureSession) IndigoDim.copy(alpha = 0.55f) else SlateSurface)
                            .border(1.dp, if (uiState.isLectureSession) IndigoBright else SlateBorder, RoundedCornerShape(50))
                            .clickable { onToggleLectureSession(!uiState.isLectureSession) }
                            .padding(horizontal = Dimens.space3, vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.MenuBook,
                            contentDescription = null,
                            tint = if (uiState.isLectureSession) IndigoBright else TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (uiState.isLectureSession) "2x Lecture Mode ON" else "Lecture Mode",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.isLectureSession) TextPrimary else TextSecondary,
                            maxLines = 1
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(EmeraldDim.copy(alpha = 0.35f))
                            .border(1.dp, EmeraldFocus.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Coffee, contentDescription = "Start a power break", tint = EmeraldFocus, modifier = Modifier.size(15.dp))
                        listOf(5, 10, 15).forEach { minutes ->
                            TextButton(onClick = { onStartPowerBreak(minutes) }, contentPadding = PaddingValues(horizontal = 5.dp, vertical = 2.dp)) {
                                Text("${minutes}m", style = MaterialTheme.typography.labelSmall, color = EmeraldFocus, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // 2x Lecture-to-Recall Checkpoint Pill (shown during active Lecture sessions)
        AnimatedVisibility(visible = uiState.isRunning && uiState.isLectureSession) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .tactilePressResistance()
                    .clip(RoundedCornerShape(Dimens.radiusMd))
                    .background(IndigoDim.copy(alpha = 0.45f))
                    .border(1.dp, IndigoBright.copy(alpha = 0.6f), RoundedCornerShape(Dimens.radiusMd))
                    .clickable {
                        haptics.confirm()
                        onLogLectureCheckpoint()
                    }
                    .padding(horizontal = Dimens.space3, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Recall checkpoint", tint = IndigoBright, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Recall Checkpoint (${uiState.lectureCheckpointsCount}): \"What can I derive without replay?\"",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        maxLines = 1
                    )
                }
            }
        }

        // JEE Question Lap & Flag Mistake Row (shown while timer is running)
        AnimatedVisibility(visible = uiState.isRunning) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = Dimens.space3),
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
                            haptics.confirm()
                            onLogQuestionLap()
                        }
                        .padding(horizontal = Dimens.space3, vertical = 9.dp),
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
                        .padding(horizontal = Dimens.space3, vertical = 9.dp),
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
            horizontalArrangement = Arrangement.spacedBy(Dimens.space3)
        ) {
            Button(
                onClick = {
                    when {
                        uiState.isRunning && !uiState.strictLockActive -> onPause()
                        uiState.isRunning && uiState.strictLockActive -> showEmergencyExitDialog = true
                        !uiState.isRunning && uiState.strictModeEnabled && !uiState.isPaused && uiState.mode != FocusMode.Stopwatch ->
                            showStrictCommitmentDialog = true
                        else -> startWithNotificationPermission()
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .tactilePressResistance(),
                shape = RoundedCornerShape(Dimens.radiusMd),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.isRunning) SlateElevated else IndigoPrimary,
                    contentColor = TextPrimary
                )
            ) {
                Icon(
                    imageVector = when {
                        uiState.isRunning && uiState.strictLockActive -> Icons.Rounded.Lock
                        uiState.isRunning -> Icons.Rounded.Pause
                        else -> Icons.Rounded.PlayArrow
                    },
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        uiState.isRunning && uiState.strictLockActive -> "Locked (${uiState.formattedTime})"
                        uiState.isRunning -> "Pause"
                        uiState.isPaused -> "Resume"
                        else -> "Start Focus"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }

            OutlinedButton(
                onClick = {
                    if (uiState.strictLockActive) showEmergencyExitDialog = true else onReset()
                },
                modifier = Modifier
                    .height(52.dp)
                    .tactilePressResistance(),
                shape = RoundedCornerShape(Dimens.radiusMd),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SlateSurface,
                    contentColor = if (uiState.strictLockActive) AmberStreak else TextSecondary
                )
            ) {
                Icon(
                    imageVector = if (uiState.strictLockActive) Icons.Rounded.Lock else Icons.Rounded.Refresh,
                    contentDescription = if (uiState.strictLockActive) "Emergency Unlock" else "Reset",
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (uiState.strictLockActive) "Escape" else "Reset")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Strict Focus Mode Card (wired to FocusAccessibilityService)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .tactileStaggeredEntrance(0)
                .tactilePressResistance()
                .clip(RoundedCornerShape(Dimens.radiusMd))
                .background(Brush.linearGradient(listOf(LockedInColors.TranslucentSlate9007, LockedInColors.TranslucentSlate9005)))
                .border(
                    width = 1.dp,
                    color = if (uiState.strictModeEnabled) EmeraldFocus.copy(alpha = 0.55f) else SlateBorder,
                    shape = RoundedCornerShape(Dimens.radiusMd)
                )
                .padding(horizontal = Dimens.space4, vertical = 14.dp),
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
                            if (uiState.strictModeEnabled) {
                                "Blocks Shorts/Reels & apps • Exit via Pause or Emergency Exit"
                            } else {
                                "Optional: blocks Shorts/Reels & distracting apps while focusing"
                            }
                        } else {
                            "Optional: tap switch to review Accessibility Guard setup"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.accessibilityEnabled) TextSecondary else IndigoBright
                    )
                }
            }
            Switch(
                checked = uiState.strictModeEnabled,
                onCheckedChange = { enabled ->
                    if (enabled) haptics.toggleOn() else haptics.toggleOff()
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
                .clip(RoundedCornerShape(Dimens.radiusMd))
                .background(palette.surface)
                .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
                .padding(horizontal = Dimens.space4, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.space2)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = Dimens.space2),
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
                            text = "${economyState.effectivePetName} • Lv.${economyState.petLevel} (${economyState.petEvolutionTier.title})",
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
                        shape = RoundedCornerShape(Dimens.radiusSm),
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
                        shape = RoundedCornerShape(Dimens.radiusSm),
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

    if (showStrictCommitmentDialog) {
        AlertDialog(
            onDismissRequest = { showStrictCommitmentDialog = false },
            containerColor = SlateSurface,
            title = {
                Text(
                    text = "Strict Focus Commitment",
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    Text(
                        text = "You are locking ${uiState.formattedTime} (${uiState.subjectTag.ifBlank { "General Focus" }}).",
                        color = TextPrimary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "• Pause & Reset are locked until the monotonic countdown finishes.\n• YouTube Shorts, Instagram Reels & distracting apps are blocked.\n• YouTube lectures & Physics Wallah stay accessible.",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showStrictCommitmentDialog = false
                        startWithNotificationPermission()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldFocus, contentColor = ObsidianBg)
                ) {
                    Text("Lock & Start", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showStrictCommitmentDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    if (showEmergencyExitDialog) {
        AlertDialog(
            onDismissRequest = { showEmergencyExitDialog = false },
            containerColor = SlateSurface,
            title = {
                Text(
                    text = "Emergency Strict Exit",
                    color = AmberStreak,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    Text(
                        text = "Strict Mode is active. Type END EARLY to confirm an emergency exit (logged to your session).",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = emergencyExitInput,
                        onValueChange = { emergencyExitInput = it.take(24) },
                        singleLine = true,
                        placeholder = { Text("Type END EARLY", color = TextMuted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = AmberStreak,
                            unfocusedBorderColor = SlateBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = emergencyExitInput.trim().equals("END EARLY", ignoreCase = true),
                    onClick = {
                        showEmergencyExitDialog = false
                        emergencyExitInput = ""
                        onEmergencyExitStrictSession("Manual emergency escape")
                    }
                ) {
                    Text("Unlock & Exit", color = AmberStreak, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showEmergencyExitDialog = false
                    emergencyExitInput = ""
                }) {
                    Text("Stay Locked", color = EmeraldFocus)
                }
            }
        )
    }

    if (showMistakeDialog) {
        AlertDialog(
            onDismissRequest = { showMistakeDialog = false },
            containerColor = SlateSurface,
            title = {
                Text(
                    text = "Flag Mistake & Error Class",
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MistakeErrorClass.entries.forEach { errClass ->
                            val selected = selectedErrorClass == errClass
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) IndigoPrimary else SlateElevated)
                                    .border(1.dp, if (selected) IndigoBright else SlateBorder, RoundedCornerShape(50))
                                    .clickable { selectedErrorClass = errClass }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = errClass.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) TextPrimary else TextSecondary
                                )
                            }
                        }
                    }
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
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = mistakeNoteInput.trim()
                        if (trimmed.isNotEmpty()) {
                            onFlagMistake(trimmed, selectedErrorClass)
                        }
                        showMistakeDialog = false
                    }
                ) {
                    Text("Save & Queue SM-2", color = EmeraldFocus, fontWeight = FontWeight.SemiBold)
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
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(SlateSurface)
            .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusMd))
            .padding(horizontal = Dimens.space1, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.space2),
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
                shape = RoundedCornerShape(Dimens.radiusSm)
            ) {
                Text(if (permsReady) "Status" else "Setup", style = MaterialTheme.typography.labelSmall)
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
        ) {
            item(key = "allow_youtube") {
                AllowlistChipToggle(
                    label = "YouTube Lectures",
                    selected = uiState.allowYouTubeStudy,
                    onClick = { onToggleAllowYouTube(!uiState.allowYouTubeStudy) }
                )
            }
            item(key = "allow_pw") {
                AllowlistChipToggle(
                    label = "Physics Wallah (PW)",
                    selected = uiState.allowPhysicsWallah,
                    onClick = { onToggleAllowPw(!uiState.allowPhysicsWallah) }
                )
            }
            item(key = "block_shorts") {
                AllowlistChipToggle(
                    label = "Block Shorts",
                    selected = uiState.blockShortsInFocus,
                    onClick = { onToggleBlockShorts(!uiState.blockShortsInFocus) }
                )
            }
            item(key = "floating_hud") {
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
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.space2),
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
                shape = RoundedCornerShape(Dimens.radiusSm)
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
            .padding(horizontal = 10.dp, vertical = 6.dp)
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
                .padding(horizontal = Dimens.space5, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.space3)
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
                modifier = Modifier.fillMaxWidth().padding(top = Dimens.space1, bottom = 16.dp),
                shape = RoundedCornerShape(Dimens.radiusSm),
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
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(SlateElevated)
            .border(
                1.dp,
                if (granted) EmeraldFocus.copy(alpha = 0.45f) else SlateBorder,
                RoundedCornerShape(Dimens.radiusMd)
            )
            .padding(Dimens.space3),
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
            shape = RoundedCornerShape(Dimens.radiusSm)
        ) {
            Text(buttonLabel, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun rememberReducedMotionFlag(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Tabular fixed-width timer digits where only changed digit slots animate with a vertical slide-flip.
 */
@Composable
private fun RollingTimerDigits(
    formattedTime: String,
    style: TextStyle,
    color: Color,
    reducedMotion: Boolean = false
) {
    val tabularStyle = remember(style) { style.copy(fontFeatureSettings = "tnum") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        formattedTime.forEachIndexed { index, ch ->
            if (ch == ':') {
                Text(text = ":", style = tabularStyle, color = color)
            } else {
                androidx.compose.runtime.key(index) {
                    AnimatedContent(
                        targetState = ch,
                        transitionSpec = {
                            if (reducedMotion) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                (slideInVertically(animationSpec = tween(160)) { it / 2 } + fadeIn(tween(140)))
                                    .togetherWith(slideOutVertically(animationSpec = tween(160)) { -it / 2 } + fadeOut(tween(120)))
                            }
                        },
                        label = "timer_digit_$index"
                    ) { digit ->
                        Text(text = digit.toString(), style = tabularStyle, color = color)
                    }
                }
            }
        }
    }
}

private class StreakParticle(
    val angleRad: Float,
    val speedFactor: Float,
    val radiusPx: Float,
    val isAccent: Boolean
)

/**
 * Bounded, pre-allocated 32-particle Canvas burst triggered once per completed session token.
 */
@Composable
private fun MilestoneStreakParticles(
    completed: Boolean,
    sessionToken: Int,
    reducedMotion: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    if (reducedMotion) return
    val particles = remember {
        Array(32) { i ->
            val angle = (2.0 * Math.PI * i / 32.0).toFloat()
            val speed = 0.55f + ((i * 7) % 11) * 0.05f
            val r = 2.5f + (i % 4) * 1.1f
            StreakParticle(angleRad = angle, speedFactor = speed, radiusPx = r, isAccent = i % 3 != 0)
        }
    }
    val progress = remember { Animatable(0f) }
    var lastTriggeredToken by remember { mutableStateOf(-1) }
    LaunchedEffect(completed, sessionToken) {
        if (completed && sessionToken != lastTriggeredToken) {
            lastTriggeredToken = sessionToken
            progress.snapTo(0f)
            progress.animateTo(1f, animationSpec = tween(durationMillis = 880))
        }
    }
    val p = progress.value
    if (p <= 0f || p >= 1f) return
    Canvas(modifier = modifier) {
        val maxDist = size.minDimension * 0.46f
        val alpha = (1f - p).coerceIn(0f, 1f)
        for (particle in particles) {
            val dist = maxDist * particle.speedFactor * p
            val dx = kotlin.math.cos(particle.angleRad) * dist
            val dy = kotlin.math.sin(particle.angleRad) * dist + (p * p * 18f)
            drawCircle(
                color = (if (particle.isAccent) accentColor else AmberStreak).copy(alpha = alpha),
                radius = particle.radiusPx * (1f - p * 0.35f),
                center = Offset(center.x + dx, center.y + dy)
            )
        }
    }
}
