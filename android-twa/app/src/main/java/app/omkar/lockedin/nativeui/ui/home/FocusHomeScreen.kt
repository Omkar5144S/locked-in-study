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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.material.icons.rounded.Share
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.EconomyState
import app.omkar.lockedin.nativeui.data.MistakeErrorClass
import app.omkar.lockedin.nativeui.data.PyqBankStore
import app.omkar.lockedin.nativeui.data.ReportCardFormat
import app.omkar.lockedin.nativeui.data.RetentionLogic
import app.omkar.lockedin.nativeui.data.WeeklyReport
import app.omkar.lockedin.nativeui.data.WeeklyReportCardRenderer
import app.omkar.lockedin.nativeui.data.YouTubeStudyLogic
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
    onContinueLecture: (String) -> Unit = {},
    onOpenDailyPyq: () -> Unit = {},
    onOpenStudyTab: () -> Unit = {},
    onAcceptStreakRecovery: () -> Unit = {},
    onDismissStreakRecovery: () -> Unit = {},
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

    var resumeRefreshTick by remember { mutableStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        resumeRefreshTick++
        onRefreshPermissions()
    }
    val youtubePrefs = remember(context) { context.getSharedPreferences("youtube_study", android.content.Context.MODE_PRIVATE) }
    val lastVideoId = remember(resumeRefreshTick) { YouTubeStudyLogic.lastWatchedId(youtubePrefs) }
    val lastVideoTitle = remember(resumeRefreshTick) { YouTubeStudyLogic.lastWatchedTitle(youtubePrefs) }
    val dailyPyqAnswered = remember(resumeRefreshTick) { PyqBankStore.isDailyAnsweredToday(context) }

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
                                text = if (mode == FocusMode.Custom) stringResource(R.string.focus_mode_custom, uiState.customMinutes) else mode.label,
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
                                text = stringResource(R.string.focus_cbt_pill),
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
                            text = stringResource(R.string.focus_today_mins, uiState.todayFocusMinutes),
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
                    placeholder = { Text(stringResource(R.string.focus_subject_placeholder), color = TextMuted) },
                    label = { Text(stringResource(R.string.focus_subject_label)) },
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
                ContinueLearningCard(
                    lastVideoId = lastVideoId,
                    lastVideoTitle = lastVideoTitle,
                    dailyPyqAnswered = dailyPyqAnswered,
                    onContinueLecture = onContinueLecture,
                    onOpenDailyPyq = onOpenDailyPyq,
                    onOpenStudyTab = onOpenStudyTab
                )
                uiState.weeklyReport?.let { report ->
                    WeeklyReportCard(
                        report = report,
                        remainingRecoveries = uiState.remainingMonthlyRecoveries
                    )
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
                            contentDescription = stringResource(R.string.focus_cd_log_question),
                            tint = if (uiState.questionLapOverTwoMinutes) AmberStreak else EmeraldFocus,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.focus_question_lap_short, uiState.sessionQuestionsSolved, uiState.formattedQuestionLap),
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
                        Icon(Icons.Rounded.Flag, contentDescription = stringResource(R.string.focus_cd_flag_mistake), tint = AmberStreak, modifier = Modifier.size(15.dp))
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
                                uiState.isRunning && uiState.strictLockActive -> stringResource(R.string.focus_locked_time, uiState.formattedTime)
                                uiState.isRunning -> stringResource(R.string.focus_pause)
                                uiState.isPaused -> stringResource(R.string.focus_resume)
                                else -> stringResource(R.string.focus_start)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                            contentDescription = stringResource(R.string.focus_reset),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (uiState.strictLockActive) stringResource(R.string.focus_locked) else stringResource(R.string.focus_reset), maxLines = 1)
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
                        text = if (mode == FocusMode.Custom) stringResource(R.string.focus_mode_custom, uiState.customMinutes) else mode.label,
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
                        text = stringResource(R.string.focus_cbt_pill),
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
                    Icon(Icons.Rounded.Remove, contentDescription = stringResource(R.string.focus_cd_decrease_5m), modifier = Modifier.size(16.dp))
                }
                Text(
                    text = stringResource(R.string.focus_custom_minutes_label, uiState.customMinutes),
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
                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.focus_cd_increase_5m), modifier = Modifier.size(16.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        ContinueLearningCard(
            lastVideoId = lastVideoId,
            lastVideoTitle = lastVideoTitle,
            dailyPyqAnswered = dailyPyqAnswered,
            onContinueLecture = onContinueLecture,
            onOpenDailyPyq = onOpenDailyPyq,
            onOpenStudyTab = onOpenStudyTab
        )

        Spacer(modifier = Modifier.height(14.dp))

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
                            text = stringResource(R.string.focus_today_mins, uiState.todayFocusMinutes),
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
                            contentDescription = stringResource(R.string.focus_cd_leaderboard),
                            tint = AmberStreak,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.focus_ranks),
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
                    text = stringResource(R.string.focus_phone_down_active),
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
                Text(stringResource(R.string.focus_subject_placeholder_long), color = TextMuted)
            },
            label = { Text(stringResource(R.string.focus_subject_label)) },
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
                                text = stringResource(R.string.focus_power_break_banner, uiState.powerBreakDurationMinutes, uiState.formattedPowerBreakTime),
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TextButton(onClick = onSkipPowerBreak) {
                            Text(stringResource(R.string.focus_skip), color = TextSecondary, style = MaterialTheme.typography.labelMedium)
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
                        val resumeLabel = uiState.lastCompletedSubjectTag.ifBlank { stringResource(R.string.focus_same_subject) }
                        Text(stringResource(R.string.focus_resume_same_subject, resumeLabel), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                            text = if (uiState.isLectureSession) stringResource(R.string.focus_lecture_mode_on) else stringResource(R.string.focus_lecture_mode),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.isLectureSession) TextPrimary else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                        Icon(Icons.Rounded.Coffee, contentDescription = stringResource(R.string.focus_cd_power_break), tint = EmeraldFocus, modifier = Modifier.size(15.dp))
                        listOf(5, 10, 15).forEach { minutes ->
                            TextButton(onClick = { onStartPowerBreak(minutes) }, contentPadding = PaddingValues(horizontal = 5.dp, vertical = 2.dp)) {
                                Text(stringResource(R.string.settings_duration_mins, minutes), style = MaterialTheme.typography.labelSmall, color = EmeraldFocus, fontWeight = FontWeight.SemiBold)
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
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = stringResource(R.string.focus_cd_recall_checkpoint), tint = IndigoBright, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.focus_recall_checkpoint_text, uiState.lectureCheckpointsCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                        contentDescription = stringResource(R.string.focus_cd_log_question),
                        tint = if (uiState.questionLapOverTwoMinutes) AmberStreak else EmeraldFocus,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.focus_question_lap_long, uiState.sessionQuestionsSolved, uiState.formattedQuestionLap),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (uiState.questionLapOverTwoMinutes) AmberStreak else TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                        contentDescription = stringResource(R.string.focus_cd_flag_mistake),
                        tint = AmberStreak,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    val mistakeCount = uiState.sessionMistakeNotes.size
                    Text(
                        text = if (mistakeCount > 0) stringResource(R.string.focus_flag_count, mistakeCount) else stringResource(R.string.focus_flag_mistake),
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
                        uiState.isRunning && uiState.strictLockActive -> stringResource(R.string.focus_locked_time, uiState.formattedTime)
                        uiState.isRunning -> stringResource(R.string.focus_pause)
                        uiState.isPaused -> stringResource(R.string.focus_resume)
                        else -> stringResource(R.string.focus_start)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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
                    contentDescription = if (uiState.strictLockActive) stringResource(R.string.focus_cd_emergency_unlock) else stringResource(R.string.focus_reset),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (uiState.strictLockActive) stringResource(R.string.focus_escape) else stringResource(R.string.focus_reset), maxLines = 1)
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
                        text = stringResource(R.string.focus_strict_mode_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = if (uiState.accessibilityEnabled) {
                            if (uiState.strictModeEnabled) {
                                stringResource(R.string.focus_strict_active_desc)
                            } else {
                                stringResource(R.string.focus_strict_optional_desc)
                            }
                        } else {
                            stringResource(R.string.focus_strict_setup_desc)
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
                            text = stringResource(
                                R.string.focus_companion_title,
                                economyState.effectivePetName,
                                economyState.petLevel,
                                economyState.petEvolutionTier.title
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.focus_companion_mood, economyState.petMood.label, economyState.coins),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                        Text(stringResource(R.string.focus_cheer), style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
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
                        Text(stringResource(R.string.focus_store), style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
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

        uiState.weeklyReport?.let { report ->
            Spacer(modifier = Modifier.height(12.dp))
            WeeklyReportCard(
                report = report,
                remainingRecoveries = uiState.remainingMonthlyRecoveries
            )
        }

        Spacer(modifier = Modifier.height(92.dp))
    }
    }

    if (uiState.showStreakRecoveryPrompt) {
        AlertDialog(
            onDismissRequest = onDismissStreakRecovery,
            containerColor = SlateSurface,
            title = {
                Text(
                    text = stringResource(R.string.streak_recovery_title),
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.streak_recovery_message, uiState.remainingMonthlyRecoveries),
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = onAcceptStreakRecovery,
                    colors = ButtonDefaults.buttonColors(containerColor = AmberStreak, contentColor = ObsidianBg)
                ) {
                    Text(stringResource(R.string.streak_recovery_confirm), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissStreakRecovery) {
                    Text(stringResource(R.string.streak_recovery_dismiss), color = TextSecondary)
                }
            }
        )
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
                    text = stringResource(R.string.focus_strict_dialog_title),
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    Text(
                        text = stringResource(
                            R.string.focus_strict_dialog_locking,
                            uiState.formattedTime,
                            uiState.subjectTag.ifBlank { stringResource(R.string.focus_general_focus) }
                        ),
                        color = TextPrimary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = stringResource(R.string.focus_strict_dialog_rules),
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
                    Text(stringResource(R.string.focus_lock_and_start), fontWeight = FontWeight.Bold, maxLines = 1)
                }
            },
            dismissButton = {
                TextButton(onClick = { showStrictCommitmentDialog = false }) {
                    Text(stringResource(R.string.settings_cancel), color = TextSecondary)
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
                    text = stringResource(R.string.focus_emergency_dialog_title),
                    color = AmberStreak,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    Text(
                        text = stringResource(R.string.focus_emergency_dialog_desc),
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = emergencyExitInput,
                        onValueChange = { emergencyExitInput = it.take(24) },
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.focus_emergency_placeholder), color = TextMuted) },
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
                    Text(stringResource(R.string.focus_unlock_and_exit), color = AmberStreak, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showEmergencyExitDialog = false
                    emergencyExitInput = ""
                }) {
                    Text(stringResource(R.string.focus_stay_locked), color = EmeraldFocus)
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
                    text = stringResource(R.string.focus_flag_mistake_title),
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
                                text = stringResource(R.string.focus_flag_mistake_placeholder),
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
                    Text(stringResource(R.string.focus_save_sm2), color = EmeraldFocus, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMistakeDialog = false }) {
                    Text(stringResource(R.string.settings_cancel), color = TextSecondary)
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
                        text = stringResource(R.string.focus_study_apps_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    Text(
                        text = if (permsReady) stringResource(R.string.focus_guard_ready) else stringResource(R.string.focus_guard_tap_setup),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (permsReady) EmeraldFocus else AmberStreak
                    )
                }
            }
            OutlinedButton(
                onClick = onOpenSetupSheet,
                shape = RoundedCornerShape(Dimens.radiusSm)
            ) {
                Text(if (permsReady) stringResource(R.string.focus_status) else stringResource(R.string.focus_setup), style = MaterialTheme.typography.labelSmall)
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
        ) {
            item(key = "allow_youtube") {
                AllowlistChipToggle(
                    label = stringResource(R.string.focus_chip_youtube_lectures),
                    selected = uiState.allowYouTubeStudy,
                    onClick = { onToggleAllowYouTube(!uiState.allowYouTubeStudy) }
                )
            }
            item(key = "allow_pw") {
                AllowlistChipToggle(
                    label = stringResource(R.string.focus_chip_pw),
                    selected = uiState.allowPhysicsWallah,
                    onClick = { onToggleAllowPw(!uiState.allowPhysicsWallah) }
                )
            }
            item(key = "block_shorts") {
                AllowlistChipToggle(
                    label = stringResource(R.string.focus_chip_block_shorts),
                    selected = uiState.blockShortsInFocus,
                    onClick = { onToggleBlockShorts(!uiState.blockShortsInFocus) }
                )
            }
            item(key = "floating_hud") {
                AllowlistChipToggle(
                    label = stringResource(R.string.focus_chip_floating_hud),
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
            val activeStr = stringResource(R.string.focus_state_active)
            val offStr = stringResource(R.string.focus_state_off)
            Text(
                text = stringResource(
                    R.string.focus_perm_summary,
                    if (uiState.accessibilityEnabled) activeStr else offStr,
                    if (uiState.hasUsagePermission) activeStr else offStr
                ),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            OutlinedButton(
                onClick = onOpenAppPicker,
                shape = RoundedCornerShape(Dimens.radiusSm)
            ) {
                Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.focus_more_study_apps), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                text = stringResource(R.string.focus_guard_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.focus_guard_sheet_desc),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            PermissionStepRow(
                stepNumber = "1",
                title = stringResource(R.string.settings_perm_accessibility),
                subtitle = if (hasAccessibility) stringResource(R.string.focus_perm_a11y_active) else stringResource(R.string.focus_perm_a11y_setup),
                granted = hasAccessibility,
                icon = Icons.Rounded.AccessibilityNew,
                buttonLabel = if (hasAccessibility) stringResource(R.string.focus_perm_granted) else stringResource(R.string.focus_perm_open_a11y),
                onAction = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
            )

            PermissionStepRow(
                stepNumber = "2",
                title = stringResource(R.string.settings_perm_usage_access),
                subtitle = if (hasUsageAccess) stringResource(R.string.focus_perm_usage_active) else stringResource(R.string.focus_perm_usage_setup),
                granted = hasUsageAccess,
                icon = Icons.Rounded.QueryStats,
                buttonLabel = if (hasUsageAccess) stringResource(R.string.focus_perm_granted) else stringResource(R.string.focus_perm_open_usage),
                onAction = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
            )

            PermissionStepRow(
                stepNumber = "3",
                title = stringResource(R.string.focus_perm_overlay_title),
                subtitle = if (hasOverlay) stringResource(R.string.focus_perm_overlay_active) else stringResource(R.string.focus_perm_overlay_setup),
                granted = hasOverlay,
                icon = Icons.Rounded.Layers,
                buttonLabel = if (hasOverlay) stringResource(R.string.focus_perm_granted) else stringResource(R.string.focus_perm_open_overlay),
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
                Text(stringResource(R.string.focus_done))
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
                text = stringResource(R.string.focus_step_title, stepNumber, title),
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

@Composable
private fun ContinueLearningCard(
    lastVideoId: String?,
    lastVideoTitle: String?,
    dailyPyqAnswered: Boolean,
    onContinueLecture: (String) -> Unit,
    onOpenDailyPyq: () -> Unit,
    onOpenStudyTab: () -> Unit
) {
    val hasLecture = !lastVideoId.isNullOrBlank() && !lastVideoTitle.isNullOrBlank()
    val titleText = when {
        hasLecture -> stringResource(R.string.focus_continue_lecture, lastVideoTitle!!)
        !dailyPyqAnswered -> stringResource(R.string.focus_todays_question)
        else -> stringResource(R.string.focus_start_learning)
    }
    val subText = when {
        hasLecture -> stringResource(R.string.study_tab_youtube)
        !dailyPyqAnswered -> stringResource(R.string.focus_todays_question_sub)
        else -> stringResource(R.string.focus_start_learning_sub)
    }
    val buttonText = if (hasLecture) {
        stringResource(R.string.focus_continue_resume)
    } else {
        stringResource(R.string.focus_continue_start)
    }
    val onAction: () -> Unit = {
        when {
            hasLecture -> onContinueLecture(lastVideoId!!)
            !dailyPyqAnswered -> onOpenDailyPyq()
            else -> onOpenStudyTab()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(SlateSurface)
            .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusMd))
            .clickable(onClick = onAction)
            .padding(horizontal = Dimens.space3, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.space3)
    ) {
        Icon(
            imageVector = if (hasLecture) Icons.Rounded.PlayArrow else Icons.Rounded.School,
            contentDescription = null,
            tint = IndigoBright,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titleText,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subText,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Button(
            onClick = onAction,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = IndigoPrimary,
                contentColor = TextPrimary
            ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            modifier = Modifier.height(34.dp)
        ) {
            Text(
                text = buttonText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun WeeklyReportCard(
    report: WeeklyReport,
    remainingRecoveries: Int
) {
    val palette = LocalLockedInPalette.current
    val deltaPrefix = if (report.deltaMinutes >= 0) "+" else "-"
    val deltaShort = "$deltaPrefix${RetentionLogic.formatMinutesShort(kotlin.math.abs(report.deltaMinutes))}"
    val deltaText = stringResource(R.string.weekly_report_delta, deltaShort)
    val deltaColor = if (report.deltaMinutes >= 0) EmeraldFocus else AmberStreak

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .tactileStaggeredEntrance(3)
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(horizontal = Dimens.space4, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.weekly_report_title),
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = deltaText,
                style = MaterialTheme.typography.labelSmall,
                color = deltaColor,
                fontWeight = FontWeight.Medium
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = RetentionLogic.formatMinutesShort(report.weekMinutes),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.weekly_report_last_week, RetentionLogic.formatMinutesShort(report.lastWeekMinutes)),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (report.bestDayLabel != null && report.bestDayMinutes > 0) {
                        "${report.bestDayLabel} • ${RetentionLogic.formatMinutesShort(report.bestDayMinutes)}"
                    } else {
                        "—"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.weekly_report_best_day),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.weekly_report_streak_days, report.streakDays),
                    style = MaterialTheme.typography.titleSmall,
                    color = AmberStreak,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.weekly_report_recoveries_left, remainingRecoveries),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        if (report.subjectSplit.isNotEmpty()) {
            val splitLine = report.subjectSplit.take(3).joinToString(" • ") {
                "${it.subject} ${RetentionLogic.formatMinutesShort(it.minutes)}"
            }
            Text(
                text = splitLine,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            text = report.suggestion,
            style = MaterialTheme.typography.labelSmall,
            color = palette.primaryBright,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        val shareContext = LocalContext.current
        var showShareSheetDialog by remember { mutableStateOf(false) }
        var includeNameOnCard by remember { mutableStateOf(false) }

        OutlinedButton(
            onClick = { showShareSheetDialog = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.radiusSm)
        ) {
            Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.weekly_report_share_cta),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (showShareSheetDialog) {
            val savedName = remember(shareContext) {
                shareContext.getSharedPreferences(FocusViewModel.PREFS_NAME, android.content.Context.MODE_PRIVATE)
                    .getString("user_name", "")?.trim().orEmpty()
            }
            AlertDialog(
                onDismissRequest = { showShareSheetDialog = false },
                containerColor = SlateSurface,
                titleContentColor = TextPrimary,
                textContentColor = TextSecondary,
                title = { Text(stringResource(R.string.weekly_report_share_dialog_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.weekly_report_share_dialog_body),
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (savedName.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.weekly_report_share_include_name, savedName),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = includeNameOnCard,
                                    onCheckedChange = { includeNameOnCard = it }
                                )
                            }
                        }
                        Button(
                            onClick = {
                                showShareSheetDialog = false
                                WeeklyReportCardRenderer.shareWeeklyReportCard(
                                    context = shareContext,
                                    report = report,
                                    format = ReportCardFormat.STORY,
                                    optionalName = if (includeNameOnCard) savedName else null
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(Dimens.radiusSm)
                        ) {
                            Text(stringResource(R.string.weekly_report_share_story))
                        }
                        OutlinedButton(
                            onClick = {
                                showShareSheetDialog = false
                                WeeklyReportCardRenderer.shareWeeklyReportCard(
                                    context = shareContext,
                                    report = report,
                                    format = ReportCardFormat.SQUARE,
                                    optionalName = if (includeNameOnCard) savedName else null
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(Dimens.radiusSm)
                        ) {
                            Text(stringResource(R.string.weekly_report_share_square))
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { showShareSheetDialog = false }) {
                        Text(stringResource(R.string.weekly_report_share_cancel))
                    }
                }
            )
        }
    }
}
