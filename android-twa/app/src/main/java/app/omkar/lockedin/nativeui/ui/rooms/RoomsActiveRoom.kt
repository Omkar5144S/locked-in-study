package app.omkar.lockedin.nativeui.ui.rooms

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.omkar.lockedin.nativeui.haptics.Haptics
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog
import app.omkar.lockedin.nativeui.ui.theme.LockedInTypography

import app.omkar.lockedin.nativeui.ui.theme.LockedInColors

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ContentValues
import android.content.Intent
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Paint
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import android.view.MotionEvent
import android.widget.Toast
import java.io.File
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.pointer.RequestDisallowInterceptTouchEvent
import androidx.compose.ui.input.pointer.motionEventSpy
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.ScreenShare
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.StopScreenShare
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import app.omkar.lockedin.R
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import app.omkar.lockedin.nativeui.adaptive.LocalWindowSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons as MatIcons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Palette
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import app.omkar.lockedin.nativeui.ui.navigation.openAppDetailsSettings
import app.omkar.lockedin.nativeui.ui.theme.LockedInButton
import app.omkar.lockedin.nativeui.ui.theme.ButtonVariant
import app.omkar.lockedin.nativeui.ui.theme.LockedInCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInChip
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import app.omkar.lockedin.nativeui.data.MistakeErrorClass
import app.omkar.lockedin.nativeui.data.PetMood
import app.omkar.lockedin.nativeui.data.RevisionDeck
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.ui.home.StudyPetPreview
import app.omkar.lockedin.nativeui.ui.math.FormulaParser
import app.omkar.lockedin.nativeui.ui.math.FormulaRenderer
import app.omkar.lockedin.nativeui.ui.math.InteractiveFunctionPlotterDialog
import app.omkar.lockedin.nativeui.ui.math.drawFunctionPlotToCanvas
import app.omkar.lockedin.nativeui.ui.theme.ergonomicFocusAndHoverRing
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.omkar.lockedin.nativeui.data.AcademicStream
import app.omkar.lockedin.nativeui.data.AcademicStreams
import app.omkar.lockedin.nativeui.ui.theme.AmberDim
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CheerVectorGlyph
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.EmeraldDim
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.WindowWidthTier
import app.omkar.lockedin.nativeui.ui.theme.tactilePressResistance
import app.omkar.lockedin.nativeui.ui.theme.tactileStaggeredEntrance
import app.omkar.lockedin.nativeui.ui.theme.windowWidthTier

/**
 * Clean state-driven header gear trigger that smoothly morphs into **Notebook Settings**
 * whenever the `Notes` tab is active, keeping top-bar integration decoupled.
 */

@Composable
internal fun ActiveRoomContent(
    room: StudyRoom,
    uiState: RoomsUiState,
    mediaState: RoomMediaState,
    webRtcClient: WebRtcRoomClient?,
    roomRemainingSecondsFlow: StateFlow<Int>?,
    diagnosticsFlow: StateFlow<String>?,
    whiteboardStateFlow: StateFlow<DualWhiteboardState>?,
    onLeaveRoom: () -> Unit,
    onToggleRoomTimer: () -> Unit,
    onResetRoomTimer: () -> Unit,
    onResetCustomTimer: (Int) -> Unit,
    onToggleMic: () -> Unit,
    onToggleCamera: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleTimerShare: () -> Unit,
    onSetIntent: (String) -> Unit,
    onSetPreset: (String) -> Unit,
    onSetDeskDim: (Boolean) -> Unit,
    onSetNoise: (Boolean) -> Unit,
    onSetNoiseColor: (app.omkar.lockedin.nativeui.audio.ProceduralNoisePlayer.Color) -> Unit,
    onSetNoiseVolume: (Float) -> Unit,
    onSetBatterySaver: (Boolean) -> Unit,
    onSetAudioRoute: (String) -> Unit,
    onSwitchCamera: () -> Unit,
    onChatInputChange: (String) -> Unit,
    onSendMessage: () -> Unit,
    onSaveRoomSession: (Int, String, String) -> Unit,
    onSyncRoom: () -> Unit,
    onWbSelectMode: (WhiteboardMode) -> Unit,
    onWbSelectTool: (WhiteboardTool) -> Unit,
    onWbSelectColor: (Long) -> Unit,
    onWbCycleThickness: () -> Unit,
    onWbCycleGrid: () -> Unit = {},
    onWbCommitStroke: (List<NormalizedPoint>) -> Unit,
    onWbUpdateStroke: (SharedStroke) -> Unit = {},
    onWbUndo: () -> Unit,
    onWbRedo: () -> Unit = {},
    onWbClear: () -> Unit,
    onWbToggleFullscreen: () -> Unit,
    onWbToggleCollapsed: () -> Unit,
    onWbResizeHeight: (Int) -> Unit,
    onWbZoomPan: (Float, Float, Float) -> Unit = { _, _, _ -> },
    onWbResetZoom: () -> Unit = {},
    onWbCommitText: (Float, Float, String) -> Unit = { _, _, _ -> },
    onWbCommitPhoto: (Float, Float, String) -> Unit = { _, _, _ -> },
    onWbEmitLaser: (Float, Float) -> Unit = { _, _ -> },
    onWbSnapShape: () -> Unit = {},
    onWbRecognizeInk: (Float, Float) -> Unit = { _, _ -> },
    onOpenNotebook: () -> Unit = {},
    onToggleShareLiveActivity: (Boolean) -> Unit = {},
    onSendSilentCheer: (String, String) -> Unit = { _, _ -> },
    onPostPodCheckIn: (Int, String) -> Unit = { _, _ -> },
    onToggleLowBandwidth: (Boolean) -> Unit = {},
    onBlockOrReportPod: (String, String, Boolean) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    var pinnedPeer by remember(room.id) { mutableStateOf<String?>(null) }
    var controlsVisible by remember { mutableStateOf(true) }
    var lastTouchMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var noiseDrawerExpanded by remember { mutableStateOf(false) }
    var customMinutes by remember { mutableStateOf("25") }
    var sessionGoal by remember(room.id) { mutableStateOf("") }
    var scratchpad by remember(room.id) { mutableStateOf("") }
    var showLeaveSummary by remember { mutableStateOf(false) }
    var diagnosticsExpanded by remember(room.id) { mutableStateOf(false) }
    val sessionStartedAt = remember(room.id) { System.currentTimeMillis() }
    LaunchedEffect(uiState.deskDimEnabled, lastTouchMs) {
        if (uiState.deskDimEnabled) {
            delay(8_000L)
            if (System.currentTimeMillis() - lastTouchMs >= 8_000L) controlsVisible = false
        } else controlsVisible = true
    }
    val previousKeepScreenOn = remember { hostView.keepScreenOn }
    DisposableEffect(uiState.deskDimEnabled, hostView) {
        if (uiState.deskDimEnabled) hostView.keepScreenOn = true
        onDispose { hostView.keepScreenOn = previousKeepScreenOn }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { onSetNoise(false) }

    val palette = LocalLockedInPalette.current
    val isLandscape = windowWidthTier(LocalWindowSize.current.widthDp) == WindowWidthTier.STUDY_DECK_720
    var zoomWindowEnabled by remember { mutableStateOf(false) }
    var activeRoomTab by remember(room.id) { androidx.compose.runtime.mutableIntStateOf(0) } // 0 = Desk & Timer, 1 = Board & Notes, 2 = Peers & Chat
    var zoomAutoAdvance by remember { mutableStateOf(false) }
    var zoomViewfinder by remember { mutableStateOf(WhiteboardModel.ZoomViewfinder()) }
    var zoomDockSize by remember { mutableStateOf(IntSize(1, 1)) }
    val dockActivePoints = remember { mutableStateListOf<NormalizedPoint>() }
    val dockActiveWidths = remember { mutableStateListOf<Float>() }
    var lassoSelectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var activeGroupPreview by remember { mutableStateOf<List<SharedStroke>?>(null) }
    val activePointWidths = remember { mutableStateListOf<Float>() }

    val roomHeaderItem: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
        // Room Header with Copyable Room Code
        item(contentType = "room_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusMd))
                        .background(Brush.linearGradient(listOf(LockedInColors.TranslucentSlate9007, LockedInColors.Neutral950)))
                    .border(1.dp, AmberStreak.copy(alpha = 0.26f), RoundedCornerShape(Dimens.radiusMd))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = Dimens.space2)) {
                        Text(
                            text = room.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = Dimens.space1)
                        ) {
                            Icon(
                                imageVector = if (room.isPrivate) Icons.Rounded.Lock else Icons.Rounded.Public,
                                contentDescription = null, // decorative
                                tint = LocalLockedInPalette.current.primaryBright,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${room.subject} • ${if (room.isPrivate) stringResource(R.string.room_private) else stringResource(R.string.room_public)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showLeaveSummary = true },
                        modifier = Modifier.heightIn(min = 44.dp),
                        shape = RoundedCornerShape(Dimens.radiusSm),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                            contentDescription = null, // decorative
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.room_leave), maxLines = 1, softWrap = false)
                    }
                }
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.room_participants_count, uiState.participants.size),
                        color = EmeraldFocus,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false
                    )
                    // Compact Live Connection Quality Badge
                    val isOffline = uiState.isOfflineMode || room.isOfflineFallback
                    val hasConnectedP2p = !isOffline && mediaState.peerConnectionStates.values.any {
                        it.startsWith("Connected", ignoreCase = true)
                    }
                    val badgeLabel = when (uiState.connectionState) {
                        RoomConnectionState.OFFLINE -> "Offline Fallback"
                        RoomConnectionState.RECONNECTING -> "Reconnecting…"
                        RoomConnectionState.CONNECTED -> if (hasConnectedP2p) "Connected • P2P" else "Connected"
                        RoomConnectionState.CONNECTING -> if (isOffline) "Offline Fallback" else "Connecting…"
                    }
                    val badgeTint = when {
                        isOffline -> AmberStreak
                        hasConnectedP2p -> EmeraldFocus
                        else -> LocalLockedInPalette.current.primaryBright
                    }
                    val badgeBg = when {
                        isOffline -> AmberDim.copy(alpha = 0.28f)
                        hasConnectedP2p -> EmeraldDim.copy(alpha = 0.35f)
                        else -> LocalLockedInPalette.current.primaryDim.copy(alpha = 0.35f)
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(badgeBg)
                            .border(1.dp, badgeTint.copy(alpha = 0.55f), RoundedCornerShape(50))
                            .padding(horizontal = Dimens.space2, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(badgeTint)
                        )
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeTint,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    // Compact Copyable Room Code Pill
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(SlateElevated)
                            .border(1.dp, LocalLockedInPalette.current.primary.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .semantics {
                                role = Role.Button
                                contentDescription = "Copy room code ${room.code}"
                            }
                            .clickable(role = Role.Button, onClickLabel = "Copy room code") {
                                runCatching { Haptics.select(hostView) }
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("LOCKED-IN Room Code", room.code))
                                Toast.makeText(context, "Room code copied: ${room.code}", Toast.LENGTH_SHORT).show()
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = room.code,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = LocalLockedInPalette.current.primaryBright,
                            maxLines = 1,
                            softWrap = false
                        )
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.room_cd_copy_code),
                            tint = LocalLockedInPalette.current.primaryBright,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    IconButton(onClick = onSyncRoom, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.room_cd_sync), tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { diagnosticsExpanded = !diagnosticsExpanded }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.BugReport,
                            contentDescription = stringResource(R.string.room_diagnostics_title),
                            tint = if (diagnosticsExpanded) LocalLockedInPalette.current.primaryBright else TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    val deskAndTimerItems: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
        if (diagnosticsExpanded) {
            item {
                val diagnosticsText by diagnosticsFlow?.collectAsStateWithLifecycle()
                    ?: remember(uiState.connectionDiagnostics) { mutableStateOf(uiState.connectionDiagnostics) }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(Dimens.radiusSm)).background(LocalLockedInPalette.current.surface)
                        .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusSm)).padding(horizontal = Dimens.space3, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.room_diagnostics_title),
                            color = LocalLockedInPalette.current.primaryBright,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.rooms_conn_diagnostics), diagnosticsText))
                            Toast.makeText(context, "Debug log copied", Toast.LENGTH_SHORT).show()
                        }) { Text(stringResource(R.string.room_copy_debug_log), color = EmeraldFocus, style = MaterialTheme.typography.labelSmall) }
                    }
                    Text(
                        text = diagnosticsText,
                        color = TextSecondary,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.fillMaxWidth().padding(bottom = Dimens.space1)
                    )
                }
            }
        }

        // Live Synchronized Room Timer (isolated so 1Hz ticks don't recompose the whole room)
        item {
            val remainingSeconds by roomRemainingSecondsFlow?.collectAsStateWithLifecycle()
                ?: remember(uiState.roomRemainingSeconds) { mutableIntStateOf(uiState.roomRemainingSeconds) }
            val formattedTimer = remember(remainingSeconds) { RoomsUiState.formatRoomSeconds(remainingSeconds) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusMd))
                    .background(Brush.linearGradient(if (uiState.roomTimerRunning) listOf(LockedInColors.TranslucentAmber900, LockedInColors.TranslucentSlate9006) else listOf(LockedInColors.TranslucentTeal900, LockedInColors.TranslucentSlate9006)))
                    .border(
                        1.dp,
                        if (uiState.roomTimerRunning) EmeraldFocus.copy(alpha = 0.6f) else SlateBorder,
                        RoundedCornerShape(Dimens.radiusMd)
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(Dimens.space2)
            ) {
                val presetTotalSeconds = when (uiState.selectedTimerPreset) {
                    "50/10" -> 50 * 60
                    "Custom" -> (customMinutes.toIntOrNull() ?: 25).coerceIn(5, 180) * 60
                    else -> 25 * 60
                }
                val isTimerIdle = !uiState.roomTimerRunning && remainingSeconds >= presetTotalSeconds
                FocusOrb(running = uiState.roomTimerRunning, isIdle = isTimerIdle, modifier = Modifier.fillMaxWidth().height(78.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf("25/5", "50/10", "Custom").forEach { preset ->
                        val activePreset = uiState.selectedTimerPreset == preset
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (activePreset) AmberDim.copy(alpha = 0.35f) else SlateElevated)
                                .border(1.dp, if (activePreset) AmberStreak else SlateBorder, RoundedCornerShape(50))
                                .semantics {
                                    role = Role.Button
                                    stateDescription = if (activePreset) "Selected" else "Not selected"
                                }
                                .clickable(role = Role.Button) {
                                    runCatching { Haptics.select(hostView) }
                                    if (preset == "Custom") customMinutes.toIntOrNull()?.let(onResetCustomTimer)
                                    else onSetPreset(preset)
                                }
                                .padding(horizontal = Dimens.space3, vertical = 6.dp)
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (activePreset) AmberStreak else TextSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    OutlinedTextField(customMinutes, { customMinutes = it.filter(Char::isDigit).take(3) }, label = { Text(stringResource(R.string.room_min_label)) }, singleLine = true, modifier = Modifier.width(72.dp))
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Deep Focus", "Solving Problems", "Open for Doubts", "On Break").forEach { intent ->
                        val activeIntent = intent == uiState.studyIntent
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (activeIntent) EmeraldDim.copy(alpha = 0.4f) else SlateElevated)
                                .border(1.dp, if (activeIntent) EmeraldFocus else SlateBorder, RoundedCornerShape(50))
                                .semantics {
                                    role = Role.Button
                                    stateDescription = if (activeIntent) "Selected" else "Not selected"
                                }
                                .clickable(role = Role.Button) {
                                    runCatching { Haptics.select(hostView) }
                                    onSetIntent(intent)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = intent,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (activeIntent) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (activeIntent) EmeraldFocus else TextSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (uiState.roomTimerRunning) EmeraldFocus else AmberStreak)
                        )
                        Text(
                            text = if (uiState.isOfflineMode) "LOCAL ROOM TIMER" else "SYNCED ROOM TIMER",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Text(
                        text = formattedTimer,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        // R2 Step 6: fixed minimum width so per-second ticks never shift layout.
                        modifier = Modifier.defaultMinSize(minWidth = 110.dp),
                        maxLines = 1
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    IconButton(onClick = onResetRoomTimer) {
                        Icon(
                            imageVector = Icons.Rounded.Replay,
                            contentDescription = stringResource(R.string.room_cd_reset_timer),
                            tint = TextSecondary
                        )
                    }
                    FilledIconButton(
                        onClick = onToggleRoomTimer,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (uiState.roomTimerRunning) AmberStreak else LocalLockedInPalette.current.primary,
                            contentColor = if (uiState.roomTimerRunning) ObsidianBg else TextPrimary
                        )
                    ) {
                        Icon(
                            imageVector = if (uiState.roomTimerRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (uiState.roomTimerRunning) "Pause timer" else "Start timer"
                        )
                    }
                }
                }
            }
        }

        // WebRTC Audio / Video & Timer Share Controls Bar
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusMd))
                    .background(LocalLockedInPalette.current.surface)
                    .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusMd))
                    .padding(Dimens.space3),
                verticalArrangement = Arrangement.spacedBy(Dimens.space2)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.room_co_study_media),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = mediaState.mediaStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (mediaState.isMicEnabled || mediaState.isCameraEnabled) EmeraldFocus else TextSecondary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    MediaControlPill(
                        label = if (mediaState.isMicEnabled) "Mic On" else "Muted",
                        active = mediaState.isMicEnabled,
                        icon = if (mediaState.isMicEnabled) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                        onClick = onToggleMic,
                        modifier = Modifier.weight(1f)
                    )
                    MediaControlPill(
                        label = if (mediaState.isCameraEnabled) "Cam On" else "Cam Off",
                        active = mediaState.isCameraEnabled,
                        icon = if (mediaState.isCameraEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                        onClick = onToggleCamera,
                        modifier = Modifier.weight(1f)
                    )
                    MediaControlPill(
                        label = if (mediaState.isSpeakerOn) "Speaker" else "Earpiece",
                        active = mediaState.isSpeakerOn,
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        onClick = onToggleSpeaker,
                        modifier = Modifier.weight(1f)
                    )
                    MediaControlPill(
                        label = "Invite",
                        active = false,
                        icon = Icons.Rounded.Groups,
                        onClick = {
                            val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, "Join my LOCKED-IN study room ${room.code}")
                            context.startActivity(Intent.createChooser(intent, "Invite a study partner"))
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (controlsVisible) Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space1)) {
                    var routeMenuOpen by remember { mutableStateOf(false) }
                    Box {
                        TextButton(onClick = { routeMenuOpen = true }) { Text(stringResource(R.string.room_audio_route, mediaState.audioRoute), color = EmeraldFocus) }
                        androidx.compose.material3.DropdownMenu(expanded = routeMenuOpen, onDismissRequest = { routeMenuOpen = false }) {
                            listOf("Bluetooth", "Wired", "Speaker", "Earpiece").forEach { route ->
                                androidx.compose.material3.DropdownMenuItem(text = { Text(route) }, onClick = { onSetAudioRoute(route); routeMenuOpen = false })
                            }
                        }
                    }
                }
                if (controlsVisible) Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(if (uiState.deskDimEnabled) LocalLockedInPalette.current.primaryDim.copy(alpha = 0.4f) else SlateElevated)
                            .border(1.dp, if (uiState.deskDimEnabled) LocalLockedInPalette.current.primaryBright else SlateBorder, RoundedCornerShape(Dimens.radiusSm))
                            .semantics {
                                role = Role.Button
                                stateDescription = if (uiState.deskDimEnabled) "On" else "Off"
                            }
                            .clickable(role = Role.Button, onClickLabel = "Toggle desk dim") {
                                runCatching { Haptics.select(hostView) }
                                onSetDeskDim(!uiState.deskDimEnabled)
                            }
                            .padding(horizontal = Dimens.space2, vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (uiState.deskDimEnabled) "Desk Dim: ON" else "Desk Dim",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.deskDimEnabled) LocalLockedInPalette.current.primaryBright else TextSecondary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(SlateElevated)
                            .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusSm))
                            .clickable(onClick = onSwitchCamera)
                            .padding(horizontal = Dimens.space2, vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.room_switch_cam),
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalLockedInPalette.current.primaryBright,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(if (noiseDrawerExpanded) EmeraldDim.copy(alpha = 0.35f) else SlateElevated)
                            .border(1.dp, if (noiseDrawerExpanded) EmeraldFocus else SlateBorder, RoundedCornerShape(Dimens.radiusSm))
                            .semantics {
                                role = Role.Button
                                stateDescription = if (noiseDrawerExpanded) "Expanded" else "Collapsed"
                            }
                            .clickable(role = Role.Button, onClickLabel = "Toggle sound drawer") {
                                runCatching { Haptics.select(hostView) }
                                noiseDrawerExpanded = !noiseDrawerExpanded
                            }
                            .padding(horizontal = Dimens.space2, vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.room_focus_sound),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (noiseDrawerExpanded) EmeraldFocus else LocalLockedInPalette.current.primaryBright,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    MediaControlPill(
                        label = if (mediaState.batterySaver) "Saver On" else "Data Saver",
                        active = mediaState.batterySaver,
                        icon = Icons.Rounded.Hearing,
                        onClick = { onSetBatterySaver(!mediaState.batterySaver) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (controlsVisible) Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.room_share_activity), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        Text(stringResource(R.string.room_share_activity_sub), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Switch(
                        checked = uiState.shareLiveActivity,
                        onCheckedChange = onToggleShareLiveActivity
                    )
                }
                androidx.compose.animation.AnimatedVisibility(visible = noiseDrawerExpanded && controlsVisible) {
                    Column(Modifier.fillMaxWidth().background(SlateElevated, RoundedCornerShape(Dimens.radiusSm)).padding(Dimens.space3)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.room_noise_label), Modifier.weight(1f), color = TextPrimary)
                            Switch(checked = uiState.noiseEnabled, onCheckedChange = onSetNoise)
                        }
                        Row {
                            TextButton(onClick = { onSetNoiseColor(app.omkar.lockedin.nativeui.audio.ProceduralNoisePlayer.Color.BROWN) }) { Text(stringResource(R.string.room_noise_brown), color = if (uiState.noiseColor == app.omkar.lockedin.nativeui.audio.ProceduralNoisePlayer.Color.BROWN) AmberStreak else TextMuted) }
                            TextButton(onClick = { onSetNoiseColor(app.omkar.lockedin.nativeui.audio.ProceduralNoisePlayer.Color.PINK) }) { Text(stringResource(R.string.room_noise_pink), color = if (uiState.noiseColor == app.omkar.lockedin.nativeui.audio.ProceduralNoisePlayer.Color.PINK) AmberStreak else TextMuted) }
                        }
                        Slider(value = uiState.noiseVolume, onValueChange = onSetNoiseVolume, valueRange = 0f..1f)
                        Text(stringResource(R.string.room_noise_vol, (uiState.noiseVolume * 100).toInt()), color = TextMuted)
                    }
                }
            }
        }
    }

    val peersAndChatItems: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
        // Participant Grid (isolated so remoteVideoTracks & speakerLevels only recompose cards)
        item(contentType = "active_pod_bar") {
            ActivePodBar(
                room = room,
                checkIns = uiState.podCheckIns,
                blockedUids = uiState.blockedUids,
                lowBandwidthMode = uiState.lowBandwidthMode,
                onPostCheckIn = onPostPodCheckIn,
                onToggleLowBandwidth = onToggleLowBandwidth,
                onBlockOrReport = onBlockOrReportPod
            )
        }

        item(contentType = "participant_grid") {
            val remoteVideoTracks by webRtcClient?.remoteVideoTracks?.collectAsStateWithLifecycle()
                ?: remember { mutableStateOf(emptyMap()) }
            val speakerLevels by webRtcClient?.speakerLevels?.collectAsStateWithLifecycle()
                ?: remember { mutableStateOf(emptyMap()) }
            val remainingSeconds by roomRemainingSecondsFlow?.collectAsStateWithLifecycle()
                ?: remember(uiState.roomRemainingSeconds) { mutableIntStateOf(uiState.roomRemainingSeconds) }
            val formattedTimer = remember(remainingSeconds) { RoomsUiState.formatRoomSeconds(remainingSeconds) }

            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                Text(
                    text = stringResource(R.string.room_participants_parens, uiState.participants.size),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                if (!controlsVisible) Text(stringResource(R.string.room_desk_dim), color = TextMuted, modifier = Modifier.fillMaxWidth())
                val dedupedParticipants = remember(uiState.participants) {
                    uiState.participants.distinctBy { it.peerId }
                }
                val activeEditorNames = remember(dedupedParticipants, uiState.activeEditors) {
                    val nowMs = System.currentTimeMillis()
                    dedupedParticipants
                        .filter { p -> uiState.activeEditors[p.peerId]?.let { nowMs - it < 6_000L } == true }
                        .map { it.displayName.ifBlank { it.initials } }
                }
                RoomPresenceAwarenessBanner(
                    participantNames = dedupedParticipants.map { it.displayName.ifBlank { it.initials } },
                    activeEditorNames = activeEditorNames,
                    isOfflineFallback = uiState.isOfflineMode || room.isOfflineFallback,
                    pendingStrokeCount = uiState.pendingStrokeCount,
                    connectionState = uiState.connectionState
                )
                val ordered = remember(dedupedParticipants, pinnedPeer) {
                    if (pinnedPeer == null) dedupedParticipants else {
                        dedupedParticipants.filter { it.peerId == pinnedPeer } + dedupedParticipants.filterNot { it.peerId == pinnedPeer }
                    }
                }
                val spotlightPeer = ordered.firstOrNull { it.peerId == pinnedPeer }
                val rosterStatus = if (dedupedParticipants.size <= 1) "Waiting for another learner…" else "${dedupedParticipants.size - 1} peer${if (dedupedParticipants.size == 2) "" else "s"} in room"
                Text(rosterStatus, color = TextMuted, style = MaterialTheme.typography.labelSmall)
                androidx.compose.animation.AnimatedContent(targetState = spotlightPeer, label = "spotlight") { pinned ->
                    if (pinned != null) {
                        ParticipantCard(peer = pinned, mediaState = mediaState, webRtcClient = webRtcClient,
                            remoteVideoTrack = remoteVideoTracks[pinned.peerId], formattedTimer = formattedTimer,
                            speakerLevel = speakerLevels[pinned.peerId] ?: 0f, videoStalled = pinned.peerId in mediaState.videoStalled,
                            peerActivity = uiState.peerActivities[pinned.peerId],
                            peerActivityDetail = uiState.peerActivityDetails[pinned.peerId],
                            activeCheer = uiState.activeCheers[pinned.peerId],
                            onSendSilentCheer = { emoji -> onSendSilentCheer(pinned.peerId, emoji) },
                            spotlight = true, onClick = { pinnedPeer = null },
                            modifier = Modifier.fillMaxWidth())
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    ordered.filterNot { it.peerId == pinnedPeer }.forEach { peer ->
                        key(peer.peerId) {
                            ParticipantCard(peer = peer, mediaState = mediaState, webRtcClient = webRtcClient,
                                remoteVideoTrack = remoteVideoTracks[peer.peerId], formattedTimer = formattedTimer,
                                speakerLevel = speakerLevels[peer.peerId] ?: 0f, videoStalled = peer.peerId in mediaState.videoStalled,
                                peerActivity = uiState.peerActivities[peer.peerId],
                                peerActivityDetail = uiState.peerActivityDetails[peer.peerId],
                                activeCheer = uiState.activeCheers[peer.peerId],
                                onSendSilentCheer = { emoji -> onSendSilentCheer(peer.peerId, emoji) },
                                spotlight = false, onClick = { pinnedPeer = if (pinnedPeer == peer.peerId) null else peer.peerId },
                                modifier = Modifier.width(190.dp))
                        }
                    }
                }
            }
        }
    }

    val boardAndNotesItems: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
        item(contentType = "whiteboard_panel") {
            val wbState by whiteboardStateFlow?.collectAsStateWithLifecycle()
                ?: remember { mutableStateOf(DualWhiteboardState()) }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Dimens.radiusMd))
                .background(Brush.linearGradient(listOf(LockedInColors.TranslucentSlate9007, LockedInColors.TranslucentSlate9005)))
                .border(1.dp, AmberStreak.copy(alpha = 0.2f), RoundedCornerShape(Dimens.radiusMd)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                Text(stringResource(R.string.room_session_intention_title), color = AmberStreak, style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(sessionGoal, { sessionGoal = it.take(100) }, label = { Text(stringResource(R.string.room_goal_label)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(EmeraldDim.copy(alpha = 0.4f))
                        .border(1.dp, EmeraldFocus.copy(alpha = 0.65f), RoundedCornerShape(50))
                        .semantics { role = Role.Button }
                        .clickable(role = Role.Button, onClickLabel = "Save room session") {
                            runCatching { Haptics.select(hostView) }
                            onSaveRoomSession(0, room.subject, sessionGoal)
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = stringResource(R.string.room_save_goal),
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldFocus,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                DualModeWhiteboardPanel(
                    wbState = wbState,
                    isOfflineMode = uiState.isOfflineMode,
                    laserPulses = uiState.laserPulses,
                    onSelectMode = onWbSelectMode,
                    onSelectTool = onWbSelectTool,
                    onSelectColor = onWbSelectColor,
                    onCycleThickness = onWbCycleThickness,
                    onCycleGrid = onWbCycleGrid,
                    onCommitStroke = onWbCommitStroke,
                    onUpdateStroke = onWbUpdateStroke,
                    onUndo = onWbUndo,
                    onRedo = onWbRedo,
                    onClear = onWbClear,
                    onToggleFullscreen = onWbToggleFullscreen,
                    onToggleCollapsed = onWbToggleCollapsed,
                    onResizeHeight = onWbResizeHeight,
                    onZoomPan = onWbZoomPan,
                    onResetZoom = onWbResetZoom,
                    onSnapShape = onWbSnapShape,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(50))
                        .background(EmeraldDim.copy(alpha = 0.35f))
                        .border(1.dp, EmeraldFocus.copy(alpha = 0.65f), RoundedCornerShape(50))
                        .clickable(onClick = onOpenNotebook)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = EmeraldFocus, modifier = Modifier.size(16.dp)) // decorative
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.room_open_notebook),
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldFocus,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedTextField(scratchpad, { scratchpad = it.take(500) }, label = { Text(stringResource(R.string.room_scratchpad_label)) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            }
        }
    }

    // Real-time Room Chat appended to peersAndChatItems
    val roomChatItem: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
        // Real-time Room Chat
        item(contentType = "room_chat") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusMd))
                    .background(LocalLockedInPalette.current.surface)
                    .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusMd))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.room_chat_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )

                if (uiState.messages.isEmpty()) {
                    Text(
                        text = stringResource(R.string.room_chat_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        modifier = Modifier.padding(vertical = Dimens.space2)
                    )
                } else {
                    // R2 Step 6: grouped messages (same sender within 2 min share a
                    // header), HH:mm timestamps, auto-scroll to the newest message.
                    val chatScrollState = rememberScrollState()
                    LaunchedEffect(uiState.messages.size) {
                        if (uiState.messages.isNotEmpty()) {
                            chatScrollState.animateScrollTo(chatScrollState.maxValue)
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(chatScrollState),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val visibleMessages = uiState.messages.takeLast(30)
                        visibleMessages.forEachIndexed { index, msg ->
                            val previous = visibleMessages.getOrNull(index - 1)
                            val newGroup = previous == null ||
                                previous.senderName != msg.senderName ||
                                msg.timestampMs - previous.timestampMs > 120_000L
                            ChatMessageBubble(
                                msg = msg,
                                showHeader = newGroup,
                                topSpacing = newGroup && index > 0
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    OutlinedTextField(
                        value = uiState.chatInput,
                        onValueChange = onChatInputChange,
                        placeholder = { Text(stringResource(R.string.room_chat_placeholder)) },
                        singleLine = true,
                        colors = roomFieldColors(),
                        modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                    )
                    FilledIconButton(
                        onClick = onSendMessage,
                        enabled = uiState.chatInput.isNotBlank(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = LocalLockedInPalette.current.primary,
                            contentColor = TextPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.room_cd_send_message)
                        )
                    }
                }
            }
        }
    }

    if (isLandscape) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .pointerInput(uiState.deskDimEnabled) {
                    detectTapGestures(onTap = { lastTouchMs = System.currentTimeMillis(); controlsVisible = true })
                }
                .padding(horizontal = Dimens.space3, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(Dimens.space3)
        ) {
            LazyColumn(
                modifier = Modifier.weight(0.45f).fillMaxHeight(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                roomHeaderItem()
                deskAndTimerItems()
                peersAndChatItems()
            }
            LazyColumn(
                modifier = Modifier.weight(0.55f).fillMaxHeight(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                boardAndNotesItems()
                roomChatItem()
            }
        }
    } else {
        val remainingSeconds by roomRemainingSecondsFlow?.collectAsStateWithLifecycle()
            ?: remember(uiState.roomRemainingSeconds) { mutableIntStateOf(uiState.roomRemainingSeconds) }
        val formattedTimer = remember(remainingSeconds) { RoomsUiState.formatRoomSeconds(remainingSeconds) }
        Column(
            modifier = modifier
                .fillMaxSize()
                .pointerInput(uiState.deskDimEnabled) {
                    detectTapGestures(onTap = { lastTouchMs = System.currentTimeMillis(); controlsVisible = true })
                }
        ) {
            // Pinned Compact Room Header + Timer Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LocalLockedInPalette.current.surface)
                    .border(1.dp, SlateBorder)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(Dimens.space2)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = Dimens.space2)) {
                        Text(
                            text = room.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = room.code,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = LocalLockedInPalette.current.primaryBright,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .semantics {
                                        role = Role.Button
                                        contentDescription = "Copy room code ${room.code}"
                                    }
                                    .clickable(role = Role.Button, onClickLabel = "Copy room code") {
                                    runCatching { Haptics.select(hostView) }
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("LOCKED-IN Room Code", room.code))
                                    Toast.makeText(context, "Room code copied: ${room.code}", Toast.LENGTH_SHORT).show()
                                }
                            )
                            Text("•", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = stringResource(R.string.room_in_room_count, uiState.participants.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldFocus
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (uiState.roomTimerRunning) EmeraldDim.copy(alpha = 0.45f) else SlateElevated)
                                .border(
                                    1.dp,
                                    if (uiState.roomTimerRunning) EmeraldFocus else SlateBorder,
                                    RoundedCornerShape(50)
                                )
                                .padding(horizontal = 10.dp, vertical = Dimens.space1)
                        ) {
                            Text(
                                text = formattedTimer,
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = if (uiState.roomTimerRunning) EmeraldFocus else TextPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        FilledIconButton(
                            onClick = onToggleRoomTimer,
                            modifier = Modifier.size(32.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (uiState.roomTimerRunning) AmberStreak else LocalLockedInPalette.current.primary,
                                contentColor = if (uiState.roomTimerRunning) ObsidianBg else TextPrimary
                            )
                        ) {
                            Icon(
                                imageVector = if (uiState.roomTimerRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (uiState.roomTimerRunning) "Pause" else "Start",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = { showLeaveSummary = true }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                                contentDescription = stringResource(R.string.room_cd_leave),
                                tint = CrimsonAlert,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // 3 Segmented Pills: Desk & Timer | Board & Notes | Peers & Chat
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Desk & Timer", "Board & Notes", "Peers & Chat").forEachIndexed { idx, label ->
                        val selected = activeRoomTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) LocalLockedInPalette.current.primaryDim else SlateElevated)
                                .border(1.dp, if (selected) LocalLockedInPalette.current.primaryBright else SlateBorder, RoundedCornerShape(50))
                                .semantics {
                                    role = Role.Tab
                                    stateDescription = if (selected) "Selected" else "Not selected"
                                }
                                .clickable(role = Role.Tab) {
                                    runCatching { Haptics.select(hostView) }
                                    activeRoomTab = idx
                                }
                                .padding(horizontal = Dimens.space2, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) LocalLockedInPalette.current.primaryBright else TextSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(Dimens.space3)
            ) {
                when (activeRoomTab) {
                    0 -> {
                        deskAndTimerItems()
                    }
                    1 -> {
                        boardAndNotesItems()
                    }
                    else -> {
                        peersAndChatItems()
                        roomChatItem()
                    }
                }
                item(contentType = "bottom_spacer") { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
    }
    if (showLeaveSummary) {
        GlassAlertDialog(
            onDismissRequest = { showLeaveSummary = false },
            title = { Text(stringResource(R.string.room_summary_title)) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                Text(stringResource(R.string.room_summary_goal, sessionGoal.ifBlank { stringResource(R.string.room_summary_goal_default) }))
                Text(stringResource(R.string.room_summary_notes, scratchpad.ifBlank { stringResource(R.string.room_summary_notes_default) }))
                Text(stringResource(R.string.room_summary_prompt))
            } },
            confirmButton = { TextButton(onClick = {
                val mins = ((System.currentTimeMillis() - sessionStartedAt).coerceAtLeast(0L) / 60_000L).toInt()
                onSaveRoomSession(mins, room.subject, sessionGoal.ifBlank { uiState.studyIntent })
                showLeaveSummary = false
                onLeaveRoom()
            }) { Text(stringResource(R.string.room_save_and_leave)) } },
            dismissButton = { TextButton(onClick = { showLeaveSummary = false; onLeaveRoom() }) { Text(stringResource(R.string.room_leave_without_saving)) } }
        )
    }
}

@Composable
private fun FocusOrb(running: Boolean, isIdle: Boolean = false, modifier: Modifier = Modifier) {
    val pulse by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (running) 1.08f else 0.96f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(1800, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ), label = "focus-orb-pulse"
    )
    val tint = if (running) LockedInColors.TranslucentAmber4003 else LockedInColors.TranslucentTeal500
    val density = LocalDensity.current
    val labelPaint = remember(density) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = with(density) { 10.sp.toPx() }
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            alpha = 220
        }
    }
    val labelText = when {
        running -> "FOCUS IN SESSION"
        isIdle -> "READY"
        else -> "PAUSED"
    }
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
        val radius = size.height * 0.32f * pulse
        drawCircle(tint.copy(alpha = 0.10f), radius = radius * 2.2f, center = center)
        drawCircle(Brush.radialGradient(listOf(tint.copy(alpha = 0.68f), tint.copy(alpha = 0.06f), Color.Transparent), center, radius * 1.5f), radius = radius * 1.5f, center = center)
        drawCircle(tint.copy(alpha = 0.8f), radius = radius, center = center, style = Stroke(width = 1.5.dp.toPx()))
        drawCircle(LockedInColors.Neutral950, radius = radius * 0.70f, center = center)
        drawContext.canvas.nativeCanvas.drawText(
            labelText,
            center.x,
            center.y + 4.dp.toPx(),
            labelPaint
        )
    }
}

@Composable
private fun MediaControlPill(
    label: String,
    active: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(if (active) EmeraldDim.copy(alpha = 0.5f) else SlateElevated)
            .border(
                1.dp,
                if (active) EmeraldFocus.copy(alpha = 0.7f) else SlateBorder,
                RoundedCornerShape(Dimens.radiusSm)
            )
            .clickable(onClick = onClick)
            .padding(vertical = Dimens.space2, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.space1)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) EmeraldFocus else TextSecondary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) TextPrimary else TextSecondary,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun ParticipantCard(
    peer: RoomParticipant,
    mediaState: RoomMediaState = RoomMediaState(),
    webRtcClient: WebRtcRoomClient? = null,
    remoteVideoTrack: org.webrtc.VideoTrack? = null,
    formattedTimer: String = "25:00",
    speakerLevel: Float = 0f,
    videoStalled: Boolean = false,
    peerActivity: String? = null,
    peerActivityDetail: PeerActivityEntry? = null,
    activeCheer: SilentCheerPulse? = null,
    onSendSilentCheer: (String) -> Unit = {},
    spotlight: Boolean = false,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val focusing = peer.status.equals("FOCUSING", ignoreCase = true) ||
        peer.status.equals("STUDYING", ignoreCase = true)
    val micOn = if (peer.isSelf) mediaState.isMicEnabled else peer.micEnabled
    val camOn = if (peer.isSelf) mediaState.isCameraEnabled else peer.camEnabled
    val timerShared = if (peer.isSelf) mediaState.isTimerShared else peer.timerShared

    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(LocalLockedInPalette.current.surface)
            .border(
                1.dp,
                if (speakerLevel > 0.12f) EmeraldFocus.copy(alpha = speakerLevel.coerceIn(0f, 1f)) else if (peer.isSelf) LocalLockedInPalette.current.primary.copy(alpha = 0.6f) else SlateBorder,
                RoundedCornerShape(Dimens.radiusMd)
            )
            .padding(Dimens.space3),
        verticalArrangement = Arrangement.spacedBy(Dimens.space2)
    ) {
        val videoTrack = if (peer.isSelf) mediaState.localVideoTrack else remoteVideoTrack
        if ((peer.isSelf && camOn || !peer.isSelf) && videoTrack != null && webRtcClient != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (spotlight) 300.dp else 110.dp)
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(ObsidianBg)
            ) {
                var rendererRef by remember { mutableStateOf<org.webrtc.SurfaceViewRenderer?>(null) }
                AndroidView(
                    factory = { ctx ->
                        org.webrtc.SurfaceViewRenderer(ctx).also { r ->
                            rendererRef = r
                            webRtcClient.attachRenderer(r, videoTrack, mirror = peer.isSelf)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                DisposableEffect(videoTrack) {
                    onDispose {
                        rendererRef?.let { webRtcClient.detachRenderer(it, videoTrack) }
                    }
                }
            }
        } else if (videoStalled && !peer.isSelf) {
            Box(Modifier.fillMaxWidth().height(if (spotlight) 300.dp else 90.dp).background(Brush.radialGradient(listOf(EmeraldFocus.copy(alpha = 0.22f), ObsidianBg))), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.room_audio_recovering), color = EmeraldFocus)
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(LocalLockedInPalette.current.primary, LocalLockedInPalette.current.primaryBright))),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = peer.initials,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            }
            // Peer companion (R5): the real procedural pet they study with, static for performance.
            StudyPetPreview(
                petId = peer.petId,
                petMood = if (peer.status.equals("FOCUSING", ignoreCase = true)) PetMood.STUDYING else PetMood.IDLE,
                isStandby = true,
                equippedAccessories = peer.petAccessories,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (peer.isSelf) "${peer.displayName} (You)" else peer.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = peer.subject,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(peer.studyIntent, style = MaterialTheme.typography.labelSmall, color = EmeraldFocus, maxLines = 1)
                if (!peer.isSelf) {
                    // R2 Steps 4+6: consistent status chip; DISCONNECTED/FAILED peers
                    // read "Reconnecting…" here instead of freezing silently.
                    val connState = mediaState.peerConnectionStates[peer.peerId] ?: "Joining…"
                    val connTint = when {
                        connState.startsWith("Connected") -> EmeraldFocus
                        connState.contains("Reconnect") -> AmberStreak
                        else -> LocalLockedInPalette.current.primaryBright
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(Dimens.radiusPill))
                            .background(connTint.copy(alpha = 0.15f))
                            .border(1.dp, connTint.copy(alpha = 0.5f), RoundedCornerShape(Dimens.radiusPill))
                            .padding(horizontal = Dimens.space2, vertical = Dimens.space1),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(connTint)
                        )
                        Text(
                            text = connState,
                            style = MaterialTheme.typography.labelSmall,
                            color = connTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Icon(
                imageVector = if (micOn) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                contentDescription = if (micOn) "Mic on" else "Muted",
                tint = if (micOn) EmeraldFocus else TextMuted,
                modifier = Modifier.size(16.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (focusing) EmeraldFocus.copy(alpha = 0.18f)
                        else LocalLockedInPalette.current.primaryDim.copy(alpha = 0.4f)
                    )
                    .padding(horizontal = Dimens.space2, vertical = 3.dp)
            ) {
                Text(
                    text = if (timerShared) "TIMER $formattedTimer" else peer.status.replace('_', ' '),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (focusing || timerShared) EmeraldFocus else LocalLockedInPalette.current.primaryBright,
                    maxLines = 1
                )
            }
            if (micOn) {
                Text(
                    text = stringResource(R.string.room_live_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldFocus,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        val formattedActivity = remember(peerActivity, peerActivityDetail) {
            when {
                peerActivityDetail != null && peerActivityDetail.intent.isNotBlank() ->
                    RoomsUiState.formatPresencePill(peerActivityDetail.intent, peerActivityDetail.startedAtMs)
                !peerActivity.isNullOrBlank() -> peerActivity
                else -> ""
            }
        }
        if (formattedActivity.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusXs))
                    .background(LocalLockedInPalette.current.primaryDim.copy(alpha = 0.28f))
                    .padding(horizontal = Dimens.space2, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Headphones,
                    contentDescription = null, // decorative
                    tint = LocalLockedInPalette.current.primaryBright,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = formattedActivity,
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalLockedInPalette.current.primaryBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!peer.isSelf || activeCheer != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!peer.isSelf) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space1)) {
                        listOf("🔥", "⚡", "🎯").forEach { emoji ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(SlateElevated)
                                    .border(1.dp, SlateBorder, RoundedCornerShape(50))
                                    .semantics {
                                        role = Role.Button
                                        contentDescription = "Send silent cheer $emoji"
                                    }
                                    .clickable(role = Role.Button, onClickLabel = "Send silent cheer") { onSendSilentCheer(emoji) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CheerVectorGlyph(key = emoji, size = 13.dp)
                            }
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                if (activeCheer != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(EmeraldFocus.copy(alpha = 0.22f))
                            .border(1.dp, EmeraldFocus.copy(alpha = 0.55f), RoundedCornerShape(50))
                            .padding(horizontal = Dimens.space2, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        CheerVectorGlyph(key = activeCheer.emoji, size = 13.dp)
                        Text(text = "!", style = LockedInTypography.bodySmall, color = EmeraldFocus, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    msg: RoomMessage,
    showHeader: Boolean = true,
    topSpacing: Boolean = false
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (topSpacing) Dimens.space2 else 0.dp)
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(if (msg.isSelf) LocalLockedInPalette.current.primaryDim.copy(alpha = 0.35f) else SlateElevated)
            .padding(horizontal = Dimens.space3, vertical = Dimens.space2),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (showHeader) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (msg.isSelf) "${msg.senderName} (You)" else msg.senderName,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (msg.isSelf) LocalLockedInPalette.current.primaryBright else EmeraldFocus,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = SimpleDateFormat("HH:mm", Locale.US).format(Date(msg.timestampMs)),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1
                )
            }
        }
        Text(
            text = msg.text,
            style = MaterialTheme.typography.bodySmall,
            color = TextPrimary
        )
    }
}