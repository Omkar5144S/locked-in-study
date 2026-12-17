package app.omkar.lockedin.nativeui.ui.rooms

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
import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.R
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
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Lock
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
import androidx.compose.ui.text.TextMeasurer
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
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalConfiguration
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
import app.omkar.lockedin.nativeui.data.RevisionDeck
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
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
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.EmeraldDim
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.IndigoBright
import app.omkar.lockedin.nativeui.ui.theme.IndigoDim
import app.omkar.lockedin.nativeui.ui.theme.IndigoPrimary
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.SlateSurface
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
fun NotesTabSettingsTrigger(
    isNotesTabActive: Boolean,
    onOpenNotebookSettings: () -> Unit,
    onOpenGlobalSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    IconButton(
        onClick = {
            if (isNotesTabActive) onOpenNotebookSettings() else onOpenGlobalSettings()
        },
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (isNotesTabActive) palette.primaryDim.copy(alpha = 0.72f) else palette.surface)
            .border(
                width = if (isNotesTabActive) 1.5.dp else 1.dp,
                color = if (isNotesTabActive) palette.primaryBright else palette.border,
                shape = CircleShape
            )
    ) {
        AnimatedContent(
            targetState = isNotesTabActive,
            transitionSpec = {
                val sp = spring<Float>(dampingRatio = 0.74f, stiffness = Spring.StiffnessMedium)
                (scaleIn(initialScale = 0.75f, animationSpec = sp) + fadeIn(sp))
                    .togetherWith(scaleOut(targetScale = 0.75f, animationSpec = sp) + fadeOut(sp))
            },
            label = "header_gear_notebook_morph"
        ) { notesActive ->
            Icon(
                imageVector = if (notesActive) Icons.Rounded.Tune else Icons.Rounded.Settings,
                contentDescription = if (notesActive) "Notebook Settings" else "Settings",
                tint = if (notesActive) palette.primaryBright else palette.textPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun RoomsScreen(
    uiState: RoomsUiState,
    mediaState: RoomMediaState = RoomMediaState(),
    webRtcClient: WebRtcRoomClient? = null,
    roomRemainingSecondsFlow: StateFlow<Int>? = null,
    diagnosticsFlow: StateFlow<String>? = null,
    whiteboardStateFlow: StateFlow<DualWhiteboardState>? = null,
    onRefreshDirectory: () -> Unit,
    onRefreshIdentity: () -> Unit,
    onJoinCodeChange: (String) -> Unit,
    onJoinByCode: () -> Unit,
    onJoinPublicRoom: (StudyRoom) -> Unit,
    onCreateRoom: (name: String, subject: String, isPrivate: Boolean) -> Unit,
    onCancelJoin: () -> Unit = {},
    onRetryJoin: () -> Unit = {},
    onDismissJoinFailure: () -> Unit = {},
    onLeaveRoom: () -> Unit,
    onToggleRoomTimer: () -> Unit,
    onResetRoomTimer: () -> Unit,
    onResetCustomTimer: (Int) -> Unit = {},
    onToggleMic: () -> Unit = {},
    onToggleCamera: () -> Unit = {},
    onToggleSpeaker: () -> Unit = {},
    onToggleTimerShare: () -> Unit = {},
    onSetIntent: (String) -> Unit = {},
    onSetPreset: (String) -> Unit = {},
    onSetDeskDim: (Boolean) -> Unit = {},
    onSetNoise: (Boolean) -> Unit = {},
    onSetNoiseColor: (app.omkar.lockedin.nativeui.audio.ProceduralNoisePlayer.Color) -> Unit = {},
    onSetNoiseVolume: (Float) -> Unit = {},
    onSetBatterySaver: (Boolean) -> Unit = {},
    onSetAudioRoute: (String) -> Unit = {},
    onSwitchCamera: () -> Unit = {},
    onChatInputChange: (String) -> Unit,
    onSendMessage: () -> Unit,
    onSaveRoomSession: (Int, String, String) -> Unit = { _, _, _ -> },
    onSyncRoom: () -> Unit = {},
    onWbSelectMode: (WhiteboardMode) -> Unit = {},
    onWbSelectTool: (WhiteboardTool) -> Unit = {},
    onWbSelectColor: (Long) -> Unit = {},
    onWbCycleThickness: () -> Unit = {},
    onWbCycleGrid: () -> Unit = {},
    onWbCommitStroke: (List<NormalizedPoint>) -> Unit = {},
    onWbUpdateStroke: (SharedStroke) -> Unit = {},
    onWbUndo: () -> Unit = {},
    onWbRedo: () -> Unit = {},
    onWbClear: () -> Unit = {},
    onWbToggleFullscreen: () -> Unit = {},
    onWbToggleCollapsed: () -> Unit = {},
    onWbResizeHeight: (Int) -> Unit = {},
    onWbZoomPan: (Float, Float, Float) -> Unit = { _, _, _ -> },
    onWbResetZoom: () -> Unit = {},
    onWbCommitText: (Float, Float, String) -> Unit = { _, _, _ -> },
    onWbCommitPhoto: (Float, Float, String) -> Unit = { _, _, _ -> },
    onWbEmitLaser: (Float, Float) -> Unit = { _, _ -> },
    onWbSnapShape: () -> Unit = {},
    onWbRecognizeInk: (Float, Float) -> Unit = { _, _ -> },
    onOpenNotebook: () -> Unit = {},
    onCloseNotebook: () -> Unit = {},
    onSelectNoteFolder: (String) -> Unit = {},
    onCreateNoteFolder: (String) -> Unit = {},
    onPrevNotePage: () -> Unit = {},
    onNextNotePage: () -> Unit = {},
    onAddNotePage: () -> Unit = {},
    onToggleShareLiveActivity: (Boolean) -> Unit = {},
    onSendSilentCheer: (String, String) -> Unit = { _, _ -> },
    onCreatePod: (name: String, examGoal: String, weeklyTargetMinutes: Int, scheduleText: String, isPrivate: Boolean, lowBandwidth: Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onOpenPod: (StudyPod) -> Unit = {},
    onPostPodCheckIn: (Int, String) -> Unit = { _, _ -> },
    onToggleLowBandwidth: (Boolean) -> Unit = {},
    onBlockOrReportPod: (String, String, Boolean) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        onRefreshIdentity()
        if (uiState.activeRoom == null) {
            onRefreshDirectory()
        }
    }

    AnimatedContent(
        targetState = uiState.activeRoom,
        contentKey = { it?.id },
        transitionSpec = {
            val springSpec = spring<Float>(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow)
            val offsetSpec = spring<IntOffset>(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow)
            (slideInVertically(animationSpec = offsetSpec) { it / 14 } +
                scaleIn(initialScale = 0.95f, animationSpec = springSpec) +
                fadeIn(animationSpec = springSpec))
                .togetherWith(
                    slideOutVertically(animationSpec = offsetSpec) { it / 14 } +
                        scaleOut(targetScale = 0.95f, animationSpec = springSpec) +
                        fadeOut(animationSpec = springSpec)
                )
        },
        label = "active_room_morph"
    ) { activeRoom ->
        if (activeRoom == null) {
            RoomsLobbyContent(
                uiState = uiState,
                onRefreshDirectory = onRefreshDirectory,
                onJoinCodeChange = onJoinCodeChange,
                onJoinByCode = onJoinByCode,
                onJoinPublicRoom = onJoinPublicRoom,
                onCreateRoom = onCreateRoom,
                onCancelJoin = onCancelJoin,
                onRetryJoin = onRetryJoin,
                onDismissJoinFailure = onDismissJoinFailure,
                onOpenNotebook = onOpenNotebook,
                onCreatePod = onCreatePod,
                onOpenPod = onOpenPod,
                onToggleLowBandwidth = onToggleLowBandwidth,
                modifier = modifier
            )
        } else if (uiState.joinPhase == JoinPhase.CONNECTING_PEERS) {
            // R2 Step 3: explicit Joining state between Directory and In-room.
            JoiningRoomContent(
                room = activeRoom,
                phase = uiState.joinPhase,
                onCancel = onCancelJoin,
                modifier = modifier
            )
        } else {
            ActiveRoomContent(
                room = activeRoom,
                uiState = uiState,
                mediaState = mediaState,
                webRtcClient = webRtcClient,
                roomRemainingSecondsFlow = roomRemainingSecondsFlow,
                diagnosticsFlow = diagnosticsFlow,
                whiteboardStateFlow = whiteboardStateFlow,
                onLeaveRoom = onLeaveRoom,
                onToggleRoomTimer = onToggleRoomTimer,
                onResetRoomTimer = onResetRoomTimer,
                onResetCustomTimer = onResetCustomTimer,
                onToggleMic = onToggleMic,
                onToggleCamera = onToggleCamera,
                onToggleSpeaker = onToggleSpeaker,
                onToggleTimerShare = onToggleTimerShare,
                onSetIntent = onSetIntent,
                onSetPreset = onSetPreset,
                onSetDeskDim = onSetDeskDim,
                onSetNoise = onSetNoise,
                onSetNoiseColor = onSetNoiseColor,
                onSetNoiseVolume = onSetNoiseVolume,
                onSetBatterySaver = onSetBatterySaver,
                onSetAudioRoute = onSetAudioRoute,
                onSwitchCamera = onSwitchCamera,
                onChatInputChange = onChatInputChange,
                onSendMessage = onSendMessage,
                onSaveRoomSession = onSaveRoomSession,
                onSyncRoom = onSyncRoom,
                onWbSelectMode = onWbSelectMode,
                onWbSelectTool = onWbSelectTool,
                onWbSelectColor = onWbSelectColor,
                onWbCycleThickness = onWbCycleThickness,
                onWbCycleGrid = onWbCycleGrid,
                onWbCommitStroke = onWbCommitStroke,
                onWbUpdateStroke = onWbUpdateStroke,
                onWbUndo = onWbUndo,
                onWbRedo = onWbRedo,
                onWbClear = onWbClear,
                onWbToggleFullscreen = onWbToggleFullscreen,
                onWbToggleCollapsed = onWbToggleCollapsed,
                onWbResizeHeight = onWbResizeHeight,
                onWbZoomPan = onWbZoomPan,
                onWbResetZoom = onWbResetZoom,
                onWbCommitText = onWbCommitText,
                onWbCommitPhoto = onWbCommitPhoto,
                onWbEmitLaser = onWbEmitLaser,
                onWbSnapShape = onWbSnapShape,
                onWbRecognizeInk = onWbRecognizeInk,
                onOpenNotebook = onOpenNotebook,
                onToggleShareLiveActivity = onToggleShareLiveActivity,
                onSendSilentCheer = onSendSilentCheer,
                onPostPodCheckIn = onPostPodCheckIn,
                onToggleLowBandwidth = onToggleLowBandwidth,
                onBlockOrReportPod = onBlockOrReportPod,
                modifier = modifier
            )
        }
    }

}

internal fun resolvePaperColor(paperBackgroundArgb: Long, fallback: Color): Color =
    if (paperBackgroundArgb != 0L) Color(paperBackgroundArgb) else fallback

internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawNotebookGrid(
    gridMode: WhiteboardGridMode,
    paperColor: Color,
    zoomScale: Float,
    minZoom: Float,
    maxZoom: Float,
    panOffsetX: Float = 0f,
    panOffsetY: Float = 0f
) {
    val w = size.width
    val h = size.height
    val isLightPaper = paperColor.luminance() > 0.5f
    val gridInk = if (isLightPaper) LockedInColors.Slate8002 else Color.White
    val z = zoomScale.coerceIn(minZoom, maxZoom)
    val vpLeft = (0.5f - (0.5f + panOffsetX / w) / z) * w
    val vpTop = (0.5f - (0.5f + panOffsetY / h) / z) * h
    val vpRight = vpLeft + w / z
    val vpBottom = vpTop + h / z
    fun firstTile(bound: Float, step: Float) = kotlin.math.floor(bound / step) * step
    when (gridMode) {
        WhiteboardGridMode.NONE -> Unit
        WhiteboardGridMode.DOTS -> {
            val step = 24.dp.toPx()
            val dotRadius = 1.35.dp.toPx() / kotlin.math.sqrt(z)
            val alpha = if (isLightPaper) 0.28f else 0.16f
            var gx = firstTile(vpLeft, step)
            while (gx <= vpRight) {
                var gy = firstTile(vpTop, step)
                while (gy <= vpBottom) {
                    drawCircle(gridInk.copy(alpha = alpha), radius = dotRadius, center = Offset(gx, gy))
                    gy += step
                }
                gx += step
            }
        }
        WhiteboardGridMode.RULED -> {
            val step = 28.dp.toPx()
            val lineW = 1.1f / z
            val alpha = if (isLightPaper) 0.24f else 0.13f
            var gy = firstTile(vpTop, step)
            while (gy <= vpBottom) {
                drawLine(gridInk.copy(alpha = alpha), Offset(vpLeft, gy), Offset(vpRight, gy), strokeWidth = lineW)
                gy += step
            }
        }
        WhiteboardGridMode.CORNELL -> {
            val lineW = 1.1f / z
            val ruleColor = CrimsonAlert.copy(alpha = if (isLightPaper) 0.45f else 0.35f)
            var pageLeft = firstTile(vpLeft, w)
            val pageTop = firstTile(vpTop, h)
            while (pageLeft <= vpRight) {
                var pageTopY = pageTop
                while (pageTopY <= vpBottom) {
                    val headerY = pageTopY + h * 0.10f
                    val summaryY = pageTopY + h * 0.84f
                    val cueX = pageLeft + w * 0.27f
                    drawLine(ruleColor, Offset(pageLeft, headerY), Offset(pageLeft + w, headerY), strokeWidth = lineW * 1.4f)
                    drawLine(ruleColor, Offset(cueX, headerY), Offset(cueX, summaryY), strokeWidth = lineW * 1.4f)
                    drawLine(ruleColor, Offset(pageLeft, summaryY), Offset(pageLeft + w, summaryY), strokeWidth = lineW * 1.4f)
                    val step = 26.dp.toPx()
                    val alpha = if (isLightPaper) 0.22f else 0.12f
                    var gy = headerY + step
                    while (gy < summaryY) {
                        drawLine(gridInk.copy(alpha = alpha), Offset(cueX + 6.dp.toPx(), gy), Offset(pageLeft + w - 8.dp.toPx(), gy), strokeWidth = lineW)
                        gy += step
                    }
                    pageTopY += h
                }
                pageLeft += w
            }
        }
        WhiteboardGridMode.SQUARE -> {
            val step = 24.dp.toPx()
            val lineW = 1f / z
            var ix = kotlin.math.floor(vpLeft / step).toInt()
            var gx = firstTile(vpLeft, step)
            while (gx <= vpRight) {
                val alpha = if (kotlin.math.abs(ix) % 4 == 0) (if (isLightPaper) 0.24f else 0.18f) else (if (isLightPaper) 0.12f else 0.08f)
                drawLine(gridInk.copy(alpha = alpha), Offset(gx, vpTop), Offset(gx, vpBottom), strokeWidth = lineW)
                gx += step
                ix++
            }
            var iy = kotlin.math.floor(vpTop / step).toInt()
            var gy = firstTile(vpTop, step)
            while (gy <= vpBottom) {
                val alpha = if (kotlin.math.abs(iy) % 4 == 0) (if (isLightPaper) 0.24f else 0.18f) else (if (isLightPaper) 0.12f else 0.08f)
                drawLine(gridInk.copy(alpha = alpha), Offset(vpLeft, gy), Offset(vpRight, gy), strokeWidth = lineW)
                gy += step
                iy++
            }
        }
        WhiteboardGridMode.ISOMETRIC -> {
            val step = 28.dp.toPx()
            val lineW = 1f / z
            val alpha = if (isLightPaper) 0.20f else 0.12f
            val tan30 = kotlin.math.tan(Math.toRadians(30.0)).toFloat()
            val dy = step * tan30
            var gy = vpTop - w
            while (gy < vpBottom + w) {
                drawLine(gridInk.copy(alpha = alpha), Offset(vpLeft, gy), Offset(vpRight, gy + w * tan30), strokeWidth = lineW)
                drawLine(gridInk.copy(alpha = alpha), Offset(vpLeft, gy), Offset(vpRight, gy - w * tan30), strokeWidth = lineW)
                gy += dy * 2f
            }
            var gx = firstTile(vpLeft, step)
            while (gx <= vpRight) {
                drawLine(gridInk.copy(alpha = alpha * 0.85f), Offset(gx, vpTop), Offset(gx, vpBottom), strokeWidth = lineW)
                gx += step
            }
        }
    }
}

@Composable
internal fun ContinuousStrokeWidthPopover(
    visible: Boolean,
    thickness: Float,
    colorArgb: Long,
    penStyle: PenStyle,
    onThicknessChange: (Float) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)) + expandVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)),
        exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) + shrinkVertically(spring(stiffness = Spring.StiffnessMedium)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.radiusSm))
                .background(palette.surface)
                .border(1.dp, palette.primaryBright.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusSm))
                .padding(horizontal = Dimens.space3, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Stroke Size • ${thickness.roundToInt()}px (${penStyle.label})",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primaryBright,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(3f, 6f, 10f).forEach { preset ->
                        val active = kotlin.math.abs(thickness - preset) < 0.8f
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (active) palette.primaryDim else palette.elevated)
                                .border(1.dp, if (active) palette.primaryBright else palette.border, RoundedCornerShape(50))
                                .clickable { onThicknessChange(preset) }
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text("${preset.toInt()}px", style = MaterialTheme.typography.labelSmall, color = if (active) palette.primaryBright else palette.textSecondary)
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close size slider",
                        tint = palette.textSecondary,
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clickable(onClick = onDismiss)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Canvas(modifier = Modifier.width(68.dp).height(26.dp)) {
                    val cy = size.height * 0.5f
                    val p = Path().apply {
                        moveTo(4f, cy + 4f)
                        quadraticTo(size.width * 0.5f, cy - 8f, size.width - 4f, cy + 2f)
                    }
                    drawPath(
                        path = p,
                        color = Color(colorArgb),
                        style = Stroke(width = thickness.coerceIn(1f, 24f), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                Slider(
                    value = thickness.coerceIn(1f, 24f),
                    onValueChange = { onThicknessChange(it.coerceIn(1f, 24f)) },
                    valueRange = 1f..24f,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
internal fun CustomColorPickerDialog(
    initialColorArgb: Long,
    savedSwatches: List<Long>,
    onSelectColor: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    val initialHsv = remember(initialColorArgb) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(initialColorArgb.toInt(), hsv)
        hsv
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1].coerceIn(0.05f, 1f)) }
    var value by remember { mutableFloatStateOf(initialHsv[2].coerceIn(0.15f, 1f)) }
    val previewInt = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))
    val previewArgb = previewInt.toLong() and 0xFFFFFFFFL
    val hexLabel = String.format(Locale.US, "#%06X", previewInt and 0xFFFFFF)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = { Text(stringResource(R.string.rooms_custom_ink_color), color = palette.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space3)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(previewArgb))
                            .border(2.dp, palette.border, CircleShape)
                    )
                    Column {
                        Text(hexLabel, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.rooms_drag_sliders), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    }
                }
                Text(stringResource(R.string.rooms_hue_deg, hue.roundToInt()), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Slider(value = hue, onValueChange = { hue = it }, valueRange = 0f..360f)
                Text(stringResource(R.string.rooms_sat_pct, (sat * 100).roundToInt()), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Slider(value = sat, onValueChange = { sat = it }, valueRange = 0f..1f)
                Text(stringResource(R.string.rooms_brightness_pct, (value * 100).roundToInt()), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Slider(value = value, onValueChange = { value = it }, valueRange = 0.08f..1f)

                val quickExtended = (listOf(
                    0xFFFFFFFFL, 0xFF0F172AL, 0xFF00F5D4L, 0xFFFACC15L,
                    0xFF38BDF8L, 0xFFFF5C72L, 0xFF34D399L, 0xFFA855F7L,
                    0xFFFB923CL, 0xFFF472B6L
                ) + savedSwatches).distinct()
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space2), verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    quickExtended.forEach { argb ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(1.5.dp, palette.border, CircleShape)
                                .clickable {
                                    onSelectColor(argb)
                                    onDismiss()
                                }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSelectColor(previewArgb)
                onDismiss()
            }) {
                Text(stringResource(R.string.rooms_use_color))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.nb_cancel)) }
        }
    )
}

@Composable
internal fun PaperAndGridDialog(
    currentGridMode: WhiteboardGridMode,
    currentPaperArgb: Long,
    onSelectGrid: (WhiteboardGridMode) -> Unit,
    onSelectPaperArgb: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    val paperPresets = listOf(
        0L to "Theme",
        0xFF0B0E17L to "Obsidian",
        0xFF1A1D24L to "Charcoal",
        0xFF0B192CL to "Blueprint",
        0xFFFDF8ECL to "Warm Ivory",
        0xFFFFFFFFL to "Pure White",
        0xFFE8F3ECL to "Sage Mint"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = { Text(stringResource(R.string.rooms_paper_grid_style), color = palette.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Dimens.space3)
            ) {
                Text(stringResource(R.string.rooms_grid_mode), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, fontWeight = FontWeight.Bold)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    WhiteboardGridMode.entries.forEach { gm ->
                        val active = currentGridMode == gm
                        LockedInChip(
                            selected = active,
                            onClick = { onSelectGrid(gm) },
                            label = gm.label
                        )
                    }
                }
                Text(stringResource(R.string.rooms_paper_bg_color), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, fontWeight = FontWeight.Bold)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.space2), verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    paperPresets.forEach { (argb, label) ->
                        val active = currentPaperArgb == argb
                        val preview = resolvePaperColor(argb, palette.bg)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (active) IndigoDim else SlateElevated)
                                .border(1.dp, if (active) IndigoBright else SlateBorder, RoundedCornerShape(50))
                                .clickable { onSelectPaperArgb(argb) }
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(preview)
                                    .border(1.dp, palette.border, CircleShape)
                            )
                            Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) IndigoBright else TextPrimary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text(stringResource(R.string.nb_done)) }
        }
    )
}

@Composable
internal fun DualModeWhiteboardPanel(
    wbState: DualWhiteboardState,
    isOfflineMode: Boolean,
    laserPulses: List<LaserPointerPulse> = emptyList(),
    onSelectMode: (WhiteboardMode) -> Unit,
    onSelectTool: (WhiteboardTool) -> Unit,
    onSelectColor: (Long) -> Unit,
    onCycleThickness: () -> Unit,
    onCycleGrid: () -> Unit = {},
    onCommitStroke: (List<NormalizedPoint>) -> Unit,
    onCommitStrokeWithWidths: (List<NormalizedPoint>, List<Float>, List<InkPoint>) -> Unit = { pts, _, _ -> onCommitStroke(pts) },
    onUpdateStroke: (SharedStroke) -> Unit = {},
    onUpdateStrokeGroup: (List<SharedStroke>) -> Unit = {},
    onUndo: () -> Unit,
    onRedo: () -> Unit = {},
    onClear: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleCollapsed: () -> Unit,
    onResizeHeight: (Int) -> Unit,
    onZoomPan: (Float, Float, Float) -> Unit = { _, _, _ -> },
    onResetZoom: () -> Unit = {},
    onSnapShape: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val paletteColors = listOf(0xFFFFFFFFL, 0xFF00F5D4L, 0xFFFACC15L, 0xFF42D9E8L, 0xFFFF5C72L, 0xFF34D399L)
    val density = LocalDensity.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showInlineSizeSlider by remember { mutableStateOf(false) }
    val inlineOwner = LocalViewModelStoreOwner.current
    val inlineVm = remember(inlineOwner) {
        inlineOwner?.let { runCatching { ViewModelProvider(it)[app.omkar.lockedin.nativeui.ui.notebook.NotebookViewModel::class.java] }.getOrNull() }
    }

    @Composable
    fun BoardBody(isFull: Boolean) {
        var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
        val activePoints = remember { mutableStateListOf<NormalizedPoint>() }
        var selectedStrokeId by remember { mutableStateOf<String?>(null) }
        var activeHandlePreview by remember { mutableStateOf<SharedStroke?>(null) }
        val latestZoom by rememberUpdatedState(wbState.zoomScale)
        val latestPanX by rememberUpdatedState(wbState.panOffsetX)
        val latestPanY by rememberUpdatedState(wbState.panOffsetY)
        val latestTool by rememberUpdatedState(wbState.tool)
        val latestStrokes by rememberUpdatedState(wbState.activeStrokes)
        val latestSelectedId by rememberUpdatedState(selectedStrokeId)
        val selectionDash = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isFull) Modifier.fillMaxSize() else Modifier)
                .clip(RoundedCornerShape(if (isFull) 0.dp else 14.dp))
                .background(resolvePaperColor(wbState.paperBackgroundArgb, LockedInColors.TranslucentBlue90021))
                .border(1.dp, SlateBorder, RoundedCornerShape(if (isFull) 0.dp else 14.dp))
        ) {
            // Header: Mode Segmented Toggle + Sync Badge + Collapse / Fullscreen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LockedInColors.TranslucentBlue90024)
                    .padding(horizontal = Dimens.space2, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(LockedInColors.TranslucentBlue90016)
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    WhiteboardMode.entries.forEach { mode ->
                        val active = wbState.mode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(Dimens.radiusXs))
                                .background(if (active) IndigoPrimary else Color.Transparent)
                                .clickable { onSelectMode(mode) }
                                .padding(vertical = 6.dp, horizontal = Dimens.space1),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (mode == WhiteboardMode.PERSONAL) "Personal" else "Shared Room",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) TextPrimary else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                if (!isFull) {
                    IconButton(onClick = onToggleCollapsed, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                        Icon(
                            imageVector = if (wbState.isCollapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                            contentDescription = if (wbState.isCollapsed) "Expand whiteboard" else "Collapse whiteboard",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(onClick = onToggleFullscreen, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                    Icon(
                        imageVector = if (isFull) Icons.Rounded.CloseFullscreen else Icons.Rounded.Fullscreen,
                        contentDescription = if (isFull) "Exit fullscreen" else "Fullscreen whiteboard",
                        tint = IndigoBright,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (!wbState.isCollapsed || isFull) {
                // Status + Height Presets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = Dimens.space1),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        when {
                            wbState.mode == WhiteboardMode.PERSONAL -> Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null, // decorative
                                tint = TextMuted,
                                modifier = Modifier.size(13.dp)
                            )
                            isOfflineMode -> Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = null, // decorative
                                tint = TextMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            else -> Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldFocus)
                            )
                        }
                        Text(
                            text = when {
                                wbState.mode == WhiteboardMode.PERSONAL -> "Local scratchpad (private)"
                                isOfflineMode -> "Shared board (offline local mode)"
                                else -> "Live room board (${wbState.sharedStrokes.size} strokes)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (wbState.mode == WhiteboardMode.SHARED && !isOfflineMode) EmeraldFocus else TextMuted
                        )
                    }
                    if (!isFull) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space1)) {
                            listOf("S" to 180, "M" to 250, "L" to 360).forEach { (lbl, h) ->
                                val activeH = kotlin.math.abs(wbState.panelHeightDp - h) < 25
                                Box(
                                    modifier = Modifier
                                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .clip(RoundedCornerShape(Dimens.radiusXs))
                                        .background(if (activeH) IndigoDim else SlateElevated)
                                        .clickable { onResizeHeight(h) }
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(lbl, style = MaterialTheme.typography.labelSmall, color = if (activeH) IndigoBright else TextMuted)
                                }
                            }
                        }
                    }
                }

                // Toolbar: Colors, Pen/Eraser, Width, Undo, Clear
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = Dimens.space2, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    paletteColors.forEach { argb ->
                        val selected = wbState.tool == WhiteboardTool.PEN && wbState.selectedColorArgb == argb
                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) IndigoBright else Color.White.copy(alpha = 0.25f),
                                    shape = CircleShape
                                )
                                .clickable { onSelectColor(argb) }
                        )
                    }
                    val toolItems = listOf(
                        WhiteboardTool.PEN to "Pen",
                        WhiteboardTool.HIGHLIGHTER to "Hi-Lite",
                        WhiteboardTool.LINE to "Line",
                        WhiteboardTool.DASHED_LINE to "Dashed",
                        WhiteboardTool.ARROW to "Arrow",
                        WhiteboardTool.RECTANGLE to "Rect",
                        WhiteboardTool.CIRCLE to "Circle",
                        WhiteboardTool.LASER to "Laser",
                        WhiteboardTool.ERASER to "Eraser"
                    )
                    toolItems.forEach { (tool, label) ->
                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(Dimens.radiusXs))
                                .background(if (wbState.tool == tool) IndigoDim else SlateElevated)
                                .clickable { onSelectTool(tool) }
                                .padding(horizontal = Dimens.space2, vertical = 4.dp)
                        ) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1, softWrap = false)
                        }
                    }
                if (wbState.zoomScale != 1f || wbState.panOffsetX != 0f || wbState.panOffsetY != 0f) {
                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .background(IndigoDim)
                                .clickable(onClick = onResetZoom)
                                .padding(horizontal = Dimens.space2, vertical = 4.dp)
                        ) {
                            Text(stringResource(R.string.rooms_zoom_reset, (wbState.zoomScale * 100).toInt()), style = MaterialTheme.typography.labelSmall, color = IndigoBright, maxLines = 1)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(Dimens.radiusXs))
                            .background(if (wbState.gridMode != WhiteboardGridMode.NONE) IndigoDim else SlateElevated)
                            .clickable(onClick = onCycleGrid)
                            .padding(horizontal = Dimens.space2, vertical = 4.dp)
                    ) {
                        Text(wbState.gridMode.label, style = MaterialTheme.typography.labelSmall, color = if (wbState.gridMode != WhiteboardGridMode.NONE) IndigoBright else TextSecondary, maxLines = 1, softWrap = false)
                    }
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(Dimens.radiusXs))
                            .background(if (showInlineSizeSlider) IndigoDim else SlateElevated)
                            .clickable {
                                if (inlineVm != null) showInlineSizeSlider = !showInlineSizeSlider else onCycleThickness()
                            }
                            .padding(horizontal = Dimens.space2, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${wbState.strokeThickness.roundToInt()}px",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (showInlineSizeSlider) IndigoBright else AmberStreak,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onSnapShape, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = "Snap shape", tint = EmeraldFocus, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onUndo, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", tint = TextSecondary, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onRedo, enabled = wbState.canRedo, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo", tint = if (wbState.canRedo) TextPrimary else TextMuted, modifier = Modifier.size(16.dp))
                    }
                    IconButton(
                        onClick = {
                            scope.launch {
                                val ok = exportWhiteboardPngToGallery(context, wbState)
                                Toast.makeText(
                                    context,
                                    if (ok) "Saved diagram to Gallery" else "Unable to save diagram",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Export PNG", tint = IndigoBright, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onClear, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear board", tint = CrimsonAlert, modifier = Modifier.size(16.dp))
                    }
                }

                // Drawing Canvas
                ContinuousStrokeWidthPopover(
                    visible = showInlineSizeSlider,
                    thickness = wbState.strokeThickness,
                    colorArgb = wbState.selectedColorArgb,
                    penStyle = wbState.penStyle,
                    onThicknessChange = { inlineVm?.setStrokeThickness(it) },
                    onDismiss = { showInlineSizeSlider = false },
                    modifier = Modifier.padding(horizontal = Dimens.space2, vertical = 4.dp)
                )
                val strokes = wbState.activeStrokes
                val inlineContext = LocalContext.current
                val inlinePhotoBitmaps = remember { mutableStateMapOf<String, ImageBitmap?>() }
                LaunchedEffect(strokes) {
                    val lastSelectable = strokes.lastOrNull { WhiteboardModel.isSelectableShapeOrItem(it) }
                    if (strokes.none { it.id == selectedStrokeId }) {
                        selectedStrokeId = lastSelectable?.id
                    } else if (lastSelectable != null && strokes.lastOrNull()?.id == lastSelectable.id) {
                        selectedStrokeId = lastSelectable.id
                    }
                    val uris = strokes.asSequence()
                        .filter { it.shape == "photo" && it.imageUri.isNotBlank() }
                        .map { it.imageUri }
                        .distinct()
                        .filter { !inlinePhotoBitmaps.containsKey(it) }
                        .toList()
                    if (uris.isNotEmpty()) {
                        uris.forEach { uriStr ->
                            val bmp = withContext(Dispatchers.IO) {
                                NotesStorage.loadDownsampledImageBitmap(inlineContext, uriStr, maxDimensionPx = 480)
                            }
                            inlinePhotoBitmaps[uriStr] = bmp
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (isFull) Modifier.weight(1f) else Modifier.height(wbState.panelHeightDp.dp))
                        .clip(RoundedCornerShape(Dimens.radiusXs))
                        .background(resolvePaperColor(wbState.paperBackgroundArgb, LockedInColors.TranslucentBlue90023))
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(wbState.mode, canvasSize) {
                            awaitEachGesture {
                                val firstDown = awaitFirstDown(requireUnconsumed = false)
                                var inTransformGesture = false
                                var isDrawing = false

                                val startPt = WhiteboardModel.mapScreenToNormalizedCanvas(
                                    screenX = firstDown.position.x,
                                    screenY = firstDown.position.y,
                                    canvasWidth = canvasSize.width.toFloat(),
                                    canvasHeight = canvasSize.height.toFloat(),
                                    zoomScale = latestZoom,
                                    panOffsetX = latestPanX,
                                    panOffsetY = latestPanY
                                )

                                // Check 4-corner resize handles + center move handle on selected shape/text/photo
                                val currentSelected = latestStrokes.firstOrNull { it.id == latestSelectedId }
                                val selectedBounds = currentSelected?.let { WhiteboardModel.strokeBounds(it) }
                                val hitHandle = if (currentSelected != null && selectedBounds != null) {
                                    WhiteboardModel.hitTestSelectionHandle(startPt, selectedBounds, zoomScale = latestZoom)
                                } else null

                                if (hitHandle != null && currentSelected != null) {
                                    var prevNorm = startPt
                                    var canceled = false
                                    var workingStroke: SharedStroke = currentSelected
                                    activeHandlePreview = workingStroke
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val pressed = event.changes.filter { it.pressed }
                                        if (pressed.isEmpty()) {
                                            canceled = event.changes.any { it.previousPressed && it.isConsumed }
                                            break
                                        }
                                        if (pressed.size >= 2) {
                                            inTransformGesture = true
                                            activeHandlePreview = null
                                            val zoomChange = event.calculateZoom()
                                            val panChange = event.calculatePan()
                                            if (zoomChange != 1f || panChange != Offset.Zero) {
                                                val nextZoom = (latestZoom * zoomChange).coerceIn(0.5f, 4.0f)
                                                onZoomPan(nextZoom, latestPanX + panChange.x, latestPanY + panChange.y)
                                            }
                                            event.changes.forEach { it.consume() }
                                        } else if (!inTransformGesture) {
                                            val ch = pressed.first()
                                            ch.consume()
                                            val curNorm = WhiteboardModel.mapScreenToNormalizedCanvas(
                                                screenX = ch.position.x,
                                                screenY = ch.position.y,
                                                canvasWidth = canvasSize.width.toFloat(),
                                                canvasHeight = canvasSize.height.toFloat(),
                                                zoomScale = latestZoom,
                                                panOffsetX = latestPanX,
                                                panOffsetY = latestPanY
                                            )
                                            workingStroke = WhiteboardModel.transformStrokeByHandle(
                                                stroke = workingStroke,
                                                handle = hitHandle,
                                                deltaX = curNorm.x - prevNorm.x,
                                                deltaY = curNorm.y - prevNorm.y
                                            )
                                            activeHandlePreview = workingStroke
                                            prevNorm = curNorm
                                        }
                                    }
                                    if (!inTransformGesture && !canceled) {
                                        onUpdateStroke(workingStroke)
                                    }
                                    activeHandlePreview = null
                                    return@awaitEachGesture
                                }

                                activePoints.clear()
                                activePoints.add(startPt)
                                isDrawing = true
                                var canceled = false

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) {
                                        canceled = event.changes.any { it.previousPressed && it.isConsumed }
                                        break
                                    }
                                    if (pressed.size >= 2) {
                                        if (isDrawing) {
                                            activePoints.clear()
                                            isDrawing = false
                                        }
                                        inTransformGesture = true
                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        if (zoomChange != 1f || panChange != Offset.Zero) {
                                            val nextZoom = (latestZoom * zoomChange).coerceIn(0.5f, 4.0f)
                                            onZoomPan(nextZoom, latestPanX + panChange.x, latestPanY + panChange.y)
                                        }
                                        event.changes.forEach { it.consume() }
                                    } else if (!inTransformGesture && isDrawing) {
                                        val ch = pressed.first()
                                        ch.consume()
                                        val pt = WhiteboardModel.mapScreenToNormalizedCanvas(
                                            screenX = ch.position.x,
                                            screenY = ch.position.y,
                                            canvasWidth = canvasSize.width.toFloat(),
                                            canvasHeight = canvasSize.height.toFloat(),
                                            zoomScale = latestZoom,
                                            panOffsetX = latestPanX,
                                            panOffsetY = latestPanY
                                        )
                                        if (latestTool in setOf(
                                                WhiteboardTool.LINE,
                                                WhiteboardTool.DASHED_LINE,
                                                WhiteboardTool.ARROW,
                                                WhiteboardTool.RECTANGLE,
                                                WhiteboardTool.CIRCLE
                                            )
                                        ) {
                                            val start = activePoints.firstOrNull()
                                            if (start != null) {
                                                if (activePoints.size == 1) activePoints.add(pt)
                                                else activePoints[1] = pt
                                            }
                                        } else {
                                            val prev = activePoints.lastOrNull()
                                            if (prev == null || kotlin.math.hypot((pt.x - prev.x).toDouble(), (pt.y - prev.y).toDouble()) >= 0.003) {
                                                activePoints.add(pt)
                                            }
                                        }
                                    }
                                }

                                if (!canceled && !inTransformGesture && isDrawing && activePoints.isNotEmpty()) {
                                    onCommitStroke(activePoints.toList())
                                }
                                activePoints.clear()
                            }
                        }
                ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = wbState.zoomScale
                            scaleY = wbState.zoomScale
                            translationX = wbState.panOffsetX
                            translationY = wbState.panOffsetY
                        }
                ) {
                    val w = size.width
                    val h = size.height
                    drawNotebookGrid(
                        gridMode = wbState.gridMode,
                        paperColor = resolvePaperColor(wbState.paperBackgroundArgb, LockedInColors.TranslucentBlue90023),
                        zoomScale = wbState.zoomScale,
                        minZoom = 0.5f,
                        maxZoom = 4.0f,
                        panOffsetX = latestPanX,
                        panOffsetY = latestPanY
                    )
                    fun drawShapeOrFreehand(
                        pts: List<NormalizedPoint>,
                        color: Color,
                        width: Float,
                        shape: String,
                        isDashed: Boolean = false,
                        text: String = "",
                        imageUri: String = ""
                    ) {
                        // R3 Step 4 — tape renders as an opaque band on shared boards too.
                        if (shape == "tape" && pts.size >= 2) {
                            val a = pts.first()
                            val b = pts.last()
                            drawRect(
                                color = color,
                                topLeft = Offset(minOf(a.x, b.x) * w, minOf(a.y, b.y) * h),
                                size = Size(
                                    kotlin.math.abs(b.x - a.x) * w,
                                    kotlin.math.abs(b.y - a.y) * h
                                )
                            )
                            return
                        }
                        if (shape == "text" && pts.isNotEmpty()) {
                            val p = pts.first()
                            val tp = Paint().apply {
                                isAntiAlias = true
                                this.color = android.graphics.Color.argb(
                                    (color.alpha * 255).toInt(),
                                    (color.red * 255).toInt(),
                                    (color.green * 255).toInt(),
                                    (color.blue * 255).toInt()
                                )
                                textSize = (width * 4.5f).coerceIn(28f, 56f)
                            }
                            drawContext.canvas.nativeCanvas.drawText(text, p.x * w, p.y * h, tp)
                            return
                        }
                        if (shape == "photo" && pts.isNotEmpty()) {
                            val p = pts.first()
                            val rx = p.x * w
                            val ry = p.y * h
                            val bmp = inlinePhotoBitmaps[imageUri]
                            if (bmp != null) {
                                val targetW = (w * 0.42f).coerceIn(120f, 320f)
                                val aspect = bmp.height.toFloat() / bmp.width.coerceAtLeast(1).toFloat()
                                val targetH = (targetW * aspect).coerceIn(80f, 260f)
                                drawImage(
                                    image = bmp,
                                    dstOffset = IntOffset(rx.roundToInt(), ry.roundToInt()),
                                    dstSize = IntSize(targetW.roundToInt(), targetH.roundToInt())
                                )
                                drawRect(
                                    color = Color.White.copy(alpha = 0.25f),
                                    topLeft = Offset(rx, ry),
                                    size = androidx.compose.ui.geometry.Size(targetW, targetH),
                                    style = Stroke(1.5f)
                                )
                            } else {
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.14f),
                                    topLeft = Offset(rx, ry),
                                    size = androidx.compose.ui.geometry.Size(120f, 84f),
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f, 12f)
                                )
                                val tp = Paint().apply {
                                    isAntiAlias = true
                                    this.color = android.graphics.Color.WHITE
                                    textSize = 24f
                                }
                                val label = imageUri.substringAfterLast('/').take(12).ifBlank { "Photo" }
                                drawContext.canvas.nativeCanvas.drawText("IMG · $label", rx + 10f, ry + 48f, tp)
                            }
                            return
                        }
                        if (pts.size == 1) {
                            val p = pts.first()
                            drawCircle(color, width * 0.6f, Offset(p.x * w, p.y * h))
                        } else if (pts.size > 1) {
                            val dashEffect = if (isDashed || shape == "dashed_line") {
                                PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)
                            } else null
                            when (shape) {
                                "line", "dashed_line", "arrow" -> {
                                    val p0 = Offset(pts.first().x * w, pts.first().y * h)
                                    val p1 = Offset(pts.last().x * w, pts.last().y * h)
                                    drawLine(
                                        color = color,
                                        start = p0,
                                        end = p1,
                                        strokeWidth = width,
                                        cap = StrokeCap.Round,
                                        pathEffect = dashEffect
                                    )
                                    if (shape == "arrow") {
                                        val dx = (p1.x - p0.x).toDouble()
                                        val dy = (p1.y - p0.y).toDouble()
                                        if (kotlin.math.hypot(dx, dy) > 4.0) {
                                            val angle = kotlin.math.atan2(dy, dx)
                                            val headLen = (width * 3.2f).coerceIn(14f, 34f)
                                            val wing = Math.toRadians(28.0)
                                            val x1 = p1.x - (headLen * kotlin.math.cos(angle - wing)).toFloat()
                                            val y1 = p1.y - (headLen * kotlin.math.sin(angle - wing)).toFloat()
                                            val x2 = p1.x - (headLen * kotlin.math.cos(angle + wing)).toFloat()
                                            val y2 = p1.y - (headLen * kotlin.math.sin(angle + wing)).toFloat()
                                            drawLine(color = color, start = p1, end = Offset(x1, y1), strokeWidth = width, cap = StrokeCap.Round)
                                            drawLine(color = color, start = p1, end = Offset(x2, y2), strokeWidth = width, cap = StrokeCap.Round)
                                        }
                                    }
                                }
                                "rectangle" -> {
                                    val x0 = kotlin.math.min(pts.first().x, pts.last().x) * w
                                    val y0 = kotlin.math.min(pts.first().y, pts.last().y) * h
                                    val rw = kotlin.math.abs(pts.last().x - pts.first().x) * w
                                    val rh = kotlin.math.abs(pts.last().y - pts.first().y) * h
                                    drawRect(
                                        color = color,
                                        topLeft = Offset(x0, y0),
                                        size = androidx.compose.ui.geometry.Size(rw, rh),
                                        style = Stroke(width = width, join = StrokeJoin.Round)
                                    )
                                }
                                "circle" -> {
                                    val x0 = kotlin.math.min(pts.first().x, pts.last().x) * w
                                    val y0 = kotlin.math.min(pts.first().y, pts.last().y) * h
                                    val rw = kotlin.math.abs(pts.last().x - pts.first().x) * w
                                    val rh = kotlin.math.abs(pts.last().y - pts.first().y) * h
                                    drawOval(
                                        color = color,
                                        topLeft = Offset(x0, y0),
                                        size = androidx.compose.ui.geometry.Size(rw, rh),
                                        style = Stroke(width = width)
                                    )
                                }
                                "triangle" -> {
                                    if (pts.size >= 3) {
                                        val triPath = Path().apply {
                                            moveTo(pts[0].x * w, pts[0].y * h)
                                            lineTo(pts[1].x * w, pts[1].y * h)
                                            lineTo(pts[2].x * w, pts[2].y * h)
                                            close()
                                        }
                                        drawPath(triPath, color = color, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                    }
                                }
                                else -> {
                                    val path = Path().apply {
                                        val first = pts.first()
                                        moveTo(first.x * w, first.y * h)
                                        for (i in 1 until pts.size) {
                                            val prev = pts[i - 1]
                                            val cur = pts[i]
                                            val midX = (prev.x + cur.x) * 0.5f * w
                                            val midY = (prev.y + cur.y) * 0.5f * h
                                            quadraticTo(prev.x * w, prev.y * h, midX, midY)
                                        }
                                        val last = pts.last()
                                        lineTo(last.x * w, last.y * h)
                                    }
                                    drawPath(
                                        path = path,
                                        color = color,
                                        style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dashEffect)
                                    )
                                }
                            }
                        }
                    }
                    for (rawStroke in strokes) {
                        val stroke = if (activeHandlePreview?.id == rawStroke.id) activeHandlePreview!! else rawStroke
                        val baseColor = if (stroke.isEraser) LockedInColors.TranslucentBlue90023 else Color(stroke.colorArgb)
                        val inkAlpha = if (kotlin.math.abs(stroke.alpha - 0.35f) < 0.001f) 0.42f else stroke.alpha
                        val color = baseColor.copy(alpha = inkAlpha.coerceIn(0.1f, 1f))
                        drawShapeOrFreehand(stroke.points, color, stroke.thickness, stroke.shape, stroke.isDashed, stroke.text, stroke.imageUri)
                    }
                    // Selection bounding box + 4-corner resize handles + center move handle
                    val selectedStroke = strokes.firstOrNull { it.id == selectedStrokeId }?.let {
                        if (activeHandlePreview?.id == it.id) activeHandlePreview!! else it
                    }
                    val bounds = selectedStroke?.let { WhiteboardModel.strokeBounds(it) }
                    if (bounds != null) {
                        val left = bounds.left * w
                        val top = bounds.top * h
                        val bw = ((bounds.right - bounds.left) * w).coerceAtLeast(12f)
                        val bh = ((bounds.bottom - bounds.top) * h).coerceAtLeast(12f)
                        drawRect(
                            color = IndigoBright.copy(alpha = 0.7f),
                            topLeft = Offset(left, top),
                            size = androidx.compose.ui.geometry.Size(bw, bh),
                            style = Stroke(width = 1.6f, pathEffect = selectionDash)
                        )
                        val handleRadius = 12.dp.toPx()
                        val handleInk = if (resolvePaperColor(wbState.paperBackgroundArgb, LockedInColors.TranslucentBlue90023).luminance() > 0.5f) LockedInColors.Blue950 else Color.White
                        listOf(
                            Offset(left, top),
                            Offset(left + bw, top),
                            Offset(left, top + bh),
                            Offset(left + bw, top + bh)
                        ).forEach { corner ->
                            drawCircle(handleInk, radius = handleRadius, center = corner)
                            drawCircle(IndigoBright, radius = handleRadius, center = corner, style = Stroke(2.2f))
                        }
                        val centerPt = Offset(left + bw * 0.5f, top + bh * 0.5f)
                        drawCircle(IndigoBright, radius = handleRadius * 0.9f, center = centerPt)
                        drawCircle(Color.White, radius = handleRadius * 0.45f, center = centerPt)
                    }
                    if (activePoints.isNotEmpty()) {
                        val isHi = wbState.tool == WhiteboardTool.HIGHLIGHTER
                        val previewColor = (if (wbState.tool == WhiteboardTool.ERASER) resolvePaperColor(wbState.paperBackgroundArgb, LockedInColors.TranslucentBlue90023) else Color(wbState.selectedColorArgb))
                            .copy(alpha = if (isHi) 0.42f else 1f)
                        val previewWidth = when {
                            wbState.tool == WhiteboardTool.ERASER -> (wbState.strokeThickness * 3.5f).coerceAtLeast(12f)
                            isHi -> (wbState.strokeThickness * 2.8f).coerceAtLeast(14f)
                            else -> wbState.strokeThickness
                        }
                        val previewShape = when (wbState.tool) {
                            WhiteboardTool.LINE -> "line"
                            WhiteboardTool.DASHED_LINE -> "dashed_line"
                            WhiteboardTool.ARROW -> "arrow"
                            WhiteboardTool.RECTANGLE -> "rectangle"
                            WhiteboardTool.CIRCLE -> "circle"
                            else -> "freehand"
                        }
                        drawShapeOrFreehand(activePoints, previewColor, previewWidth, previewShape, wbState.tool == WhiteboardTool.DASHED_LINE)
                    }
                    for (pulse in laserPulses) {
                        val center = Offset(pulse.x * w, pulse.y * h)
                        drawCircle(Color(pulse.colorArgb).copy(alpha = 0.25f), radius = 22f, center = center)
                        drawCircle(Color(pulse.colorArgb), radius = 8f, center = center)
                    }
                }
                }

                // Drag Resize Bar (in inline mode)
                if (!isFull) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(18.dp)
                            .background(LockedInColors.TranslucentBlue90017)
                            .pointerInput(wbState.panelHeightDp) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val deltaDp = with(density) { dragAmount.y.toDp().value.toInt() }
                                    if (deltaDp != 0) onResizeHeight(wbState.panelHeightDp + deltaDp)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(38.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(TextMuted.copy(alpha = 0.5f))
                        )
                    }
                }
            }
        }
    }

    if (wbState.isFullscreen) {
        Dialog(
            onDismissRequest = onToggleFullscreen,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(modifier = Modifier.fillMaxSize().background(resolvePaperColor(wbState.paperBackgroundArgb, LockedInColors.TranslucentBlue90021))) {
                BoardBody(isFull = true)
            }
        }
    } else {
        Box(modifier = modifier) {
            BoardBody(isFull = false)
        }
    }
}

@Composable
private fun JoinStepsCard(
    phase: JoinPhase,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val steps = listOf(
        "Finding room" to (phase == JoinPhase.FINDING_ROOM),
        "Connecting to peers" to (phase == JoinPhase.CONNECTING_PEERS),
        "Connected" to (phase == JoinPhase.CONNECTED)
    )
    LockedInCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(Dimens.space4),
            verticalArrangement = Arrangement.spacedBy(Dimens.space3)
        ) {
            steps.forEachIndexed { index, (label, active) ->
                val done = when (index) {
                    0 -> phase == JoinPhase.CONNECTING_PEERS || phase == JoinPhase.CONNECTED
                    1 -> phase == JoinPhase.CONNECTED
                    else -> false
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space3)
                ) {
                    when {
                        done -> Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null, // decorative
                            tint = EmeraldFocus,
                            modifier = Modifier.size(20.dp)
                        )
                        active -> CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = IndigoBright
                        )
                        else -> Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, TextMuted, CircleShape)
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (done || active) TextPrimary else TextSecondary,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold
                    )
                }
            }
            LockedInButton(onClick = onCancel, variant = ButtonVariant.Secondary) {
                Text(stringResource(R.string.settings_cancel), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun JoiningRoomContent(
    room: StudyRoom,
    phase: JoinPhase,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(Dimens.space5),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = room.name,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(modifier = Modifier.height(Dimens.space2))
        Text(
            text = stringResource(R.string.rooms_cancel_joining_title, room.code, room.subject),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(modifier = Modifier.height(Dimens.space5))
        JoinStepsCard(phase = phase, onCancel = onCancel)
    }
}

@Composable
private fun SkeletonRoomRow() {
    val transition = rememberInfiniteTransition(label = "room_skeleton_shimmer")
    val shift by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(animation = tween(1100), repeatMode = RepeatMode.Restart),
        label = "room_skeleton_shift"
    )
    val shimmerBrush = Brush.linearGradient(
        colors = listOf(
            SlateSurface,
            SlateElevated.copy(alpha = 0.85f),
            SlateSurface
        ),
        start = androidx.compose.ui.geometry.Offset(shift, 0f),
        end = androidx.compose.ui.geometry.Offset(shift + 300f, 0f)
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(shimmerBrush)
            .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusMd))
    )
}

@Composable
private fun RoomsLobbyContent(
    uiState: RoomsUiState,
    onRefreshDirectory: () -> Unit,
    onJoinCodeChange: (String) -> Unit,
    onJoinByCode: () -> Unit,
    onJoinPublicRoom: (StudyRoom) -> Unit,
    onCreateRoom: (name: String, subject: String, isPrivate: Boolean) -> Unit,
    onCancelJoin: () -> Unit = {},
    onRetryJoin: () -> Unit = {},
    onDismissJoinFailure: () -> Unit = {},
    onOpenNotebook: () -> Unit = {},
    onCreatePod: (name: String, examGoal: String, weeklyTargetMinutes: Int, scheduleText: String, isPrivate: Boolean, lowBandwidth: Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onOpenPod: (StudyPod) -> Unit = {},
    onToggleLowBandwidth: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var showRulesSetupDialog by remember { mutableStateOf(false) }
    var selectedRoomCategory by rememberSaveable { mutableStateOf("All") }
    val roomCategories = listOf("All", "Main", "JEE", "NEET", "Night Owls", "Commerce", "Humanities")
    val visibleRooms = remember(uiState.rooms, selectedRoomCategory) {
        if (selectedRoomCategory == "All") uiState.rooms else uiState.rooms.filter {
            (if (it.subject == "Main Study Hall") "Main" else it.subject) == selectedRoomCategory
        }
    }
    var directoryTimedOut by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.isLoadingDirectory, visibleRooms.isEmpty()) {
        if (uiState.isLoadingDirectory && visibleRooms.isEmpty()) {
            directoryTimedOut = false
            kotlinx.coroutines.delay(5_000L)
            directoryTimedOut = true
        } else {
            directoryTimedOut = false
        }
    }
    val context = LocalContext.current

    // R2 Step 5: before joining, say what will be shared and why. Denial never
    // blocks the join — the pending action runs whatever the user picks.
    var pendingJoinAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingJoinPermissions by remember { mutableStateOf<List<String>>(emptyList()) }
    var showJoinPermissionsDialog by remember { mutableStateOf(false) }
    val joinPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        showJoinPermissionsDialog = false
        pendingJoinAction?.invoke()
        pendingJoinAction = null
    }
    fun guardedJoin(action: () -> Unit) {
        val missing = listOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA).filter { permission ->
            ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            action()
        } else {
            pendingJoinAction = action
            pendingJoinPermissions = missing
            showJoinPermissionsDialog = true
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
            ) {
                roomCategories.forEach { category ->
                    val selected = selectedRoomCategory == category
                    Text(
                        text = category,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (selected) EmeraldDim else SlateSurface)
                            .border(1.dp, if (selected) EmeraldFocus else SlateBorder, RoundedCornerShape(50))
                            .clickable { selectedRoomCategory = category }.padding(horizontal = 14.dp, vertical = Dimens.space2),
                        color = if (selected) EmeraldFocus else TextSecondary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = Dimens.space2)
                ) {
                    Text(
                        text = stringResource(R.string.rooms_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.rooms_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(onClick = onRefreshDirectory) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.rooms_cd_refresh),
                            tint = TextSecondary
                        )
                    }
                    Button(
                        onClick = { showCreateDialog = true },
                        enabled = !uiState.isEnteringRoom,
                        modifier = Modifier.tactilePressResistance(),
                        shape = RoundedCornerShape(Dimens.radiusSm),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IndigoPrimary,
                            contentColor = TextPrimary
                        )
                    ) {
                        if (uiState.isEnteringRoom) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.rooms_joining),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        } else {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp)) // decorative
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.rooms_create),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // Instant Room Joining / P2P Connecting Loader
        item {
            AnimatedVisibility(
                visible = uiState.isEnteringRoom && uiState.joinPhase == JoinPhase.FINDING_ROOM,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                // R2 Step 3: explicit steps + cancel — never a bare spinner.
                JoinStepsCard(phase = uiState.joinPhase, onCancel = onCancelJoin)
            }
        }

        // Cloud Sync Status Badge + Retry Sync
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isOffline = uiState.isOfflineMode
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (isOffline) AmberDim.copy(alpha = 0.28f)
                            else EmeraldDim.copy(alpha = 0.35f)
                        )
                        .border(
                            1.dp,
                            if (isOffline) AmberStreak.copy(alpha = 0.55f)
                            else EmeraldFocus.copy(alpha = 0.55f),
                            RoundedCornerShape(50)
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isOffline) AmberStreak else EmeraldFocus)
                    )
                    Text(
                        text = if (isOffline) "Offline Fallback" else "Live Cloud Sync",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isOffline) AmberStreak else EmeraldFocus,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                if (uiState.isOfflineMode) {
                    OutlinedButton(
                        onClick = onRefreshDirectory,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null, // decorative
                            modifier = Modifier.size(14.dp),
                            tint = AmberStreak
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.rooms_retry_sync),
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberStreak,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            if (uiState.isOfflineMode && !uiState.syncErrorReason.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = uiState.syncErrorReason,
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberStreak,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (uiState.isPermissionDenied) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusMd))
                        .background(CrimsonAlert.copy(alpha = 0.14f))
                        .border(1.dp, CrimsonAlert.copy(alpha = 0.55f), RoundedCornerShape(Dimens.radiusMd))
                        .padding(Dimens.space3),
                    verticalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    Text(
                        text = stringResource(R.string.rooms_cloud_blocked_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = CrimsonAlert,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.rooms_cloud_blocked_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(
                                    ClipData.newPlainText(
                                        "Firestore Rules",
                                        FirebaseRoomsRepository.PUBLIC_ROOMS_FIRESTORE_RULES
                                    )
                                )
                                Toast.makeText(context, context.getString(R.string.rooms_rules_copied), Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(Dimens.radiusSm)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp)) // decorative
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.rooms_copy_rules), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                        }
                        Button(
                            onClick = { showRulesSetupDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(Dimens.radiusSm),
                            colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, modifier = Modifier.size(15.dp)) // decorative
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.rooms_setup_guide), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        } else if (!uiState.statusBanner.isNullOrBlank() && !uiState.isOfflineMode && uiState.joinPhase != JoinPhase.FAILED) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(AmberDim.copy(alpha = 0.3f))
                        .border(1.dp, AmberStreak.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusSm))
                        .padding(horizontal = Dimens.space3, vertical = 8.dp)
                ) {
                    Text(
                        text = uiState.statusBanner,
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberStreak
                    )
                }
            }
        }

        // R2 Step 3: Failed state — real reason + retry, never a dead end.
        if (uiState.joinPhase == JoinPhase.FAILED && !uiState.joinFailureReason.isNullOrBlank()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusMd))
                        .background(CrimsonAlert.copy(alpha = 0.14f))
                        .border(1.dp, CrimsonAlert.copy(alpha = 0.55f), RoundedCornerShape(Dimens.radiusMd))
                        .padding(Dimens.space4),
                    verticalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    Text(
                        text = stringResource(R.string.rooms_join_error_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = CrimsonAlert,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = uiState.joinFailureReason.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                    ) {
                        Button(
                            onClick = onRetryJoin,
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                            shape = RoundedCornerShape(Dimens.radiusSm),
                            colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary, contentColor = TextPrimary)
                        ) {
                            Text(stringResource(R.string.rooms_retry), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onDismissJoinFailure,
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                            shape = RoundedCornerShape(Dimens.radiusSm)
                        ) {
                            Text(stringResource(R.string.rooms_dismiss), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Study Pods 2.0 (Private squads, 7-day target, low-bandwidth mode)
        item {
            PodsLobbySection(
                savedPods = uiState.savedPods,
                lowBandwidthMode = uiState.lowBandwidthMode,
                onCreatePod = onCreatePod,
                onOpenPod = onOpenPod,
                onToggleLowBandwidth = onToggleLowBandwidth
            )
        }

        // Join by Code Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .tactilePressResistance()
                    .clip(RoundedCornerShape(Dimens.radiusMd))
                    .background(Brush.linearGradient(listOf(LockedInColors.TranslucentSlate9007, LockedInColors.Neutral950)))
                    .border(1.dp, AmberStreak.copy(alpha = 0.26f), RoundedCornerShape(Dimens.radiusMd))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.rooms_join_by_code),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = uiState.joinCodeInput,
                        onValueChange = onJoinCodeChange,
                        placeholder = { Text(stringResource(R.string.rooms_code_placeholder)) },
                        singleLine = true,
                        colors = roomFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { guardedJoin(onJoinByCode) },
                        enabled = !uiState.isEnteringRoom && uiState.joinCodeInput.isNotBlank(),
                        modifier = Modifier.tactilePressResistance(),
                        shape = RoundedCornerShape(Dimens.radiusSm),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IndigoPrimary,
                            contentColor = TextPrimary
                        )
                    ) {
                        if (uiState.isEnteringRoom) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = TextPrimary
                            )
                        } else {
                            Text(stringResource(R.string.rooms_join), fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // Directory Section Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.rooms_public_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                if (uiState.isLoadingDirectory) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = IndigoBright
                    )
                } else {
                    Text(
                        text = stringResource(R.string.rooms_active_count, uiState.rooms.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }

        if (visibleRooms.isEmpty() && uiState.isLoadingDirectory && !directoryTimedOut) {
            // R2 Step 6: shimmer rows while the directory loads (5s timeout fallback).
            items(3) {
                SkeletonRoomRow()
            }
        } else if (visibleRooms.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusMd))
                        .background(SlateSurface)
                        .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusMd))
                        .padding(Dimens.space6),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = null, // decorative
                        tint = IndigoBright,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = stringResource(R.string.rooms_empty_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(R.string.rooms_empty_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                        OutlinedButton(
                            onClick = onRefreshDirectory,
                            modifier = Modifier.heightIn(min = 44.dp),
                            shape = RoundedCornerShape(Dimens.radiusSm)
                        ) {
                            Text("Retry", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        Button(
                            onClick = { showCreateDialog = true },
                            enabled = !uiState.isEnteringRoom,
                            modifier = Modifier.heightIn(min = 44.dp),
                            shape = RoundedCornerShape(Dimens.radiusSm),
                            colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary, contentColor = TextPrimary)
                        ) {
                            Text(stringResource(R.string.rooms_create_cta), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        } else {
            itemsIndexed(
                items = visibleRooms,
                key = { _, room -> room.id },
                contentType = { _, _ -> "public_room_row" }
            ) { index, room ->
                PublicRoomRow(
                    room = room,
                    isEntering = uiState.isEnteringRoom,
                    onJoin = { guardedJoin { onJoinPublicRoom(room) } },
                    modifier = Modifier.tactileStaggeredEntrance(index)
                )
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }

    if (showJoinPermissionsDialog) {
        // R2 Step 5: explain before asking; every path still lets the user join.
        val activity = context as? Activity
        val permanentlyDenied = pendingJoinPermissions.any { permission ->
            activity != null && !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
        }
        AlertDialog(
            onDismissRequest = {
                showJoinPermissionsDialog = false
                pendingJoinAction = null
            },
            containerColor = SlateSurface,
            shape = RoundedCornerShape(Dimens.radiusLg),
            title = {
                Text(
                    text = stringResource(R.string.rooms_perm_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    Text(
                        text = stringResource(R.string.rooms_perm_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    if (permanentlyDenied) {
                        Text(
                            text = stringResource(R.string.rooms_perm_denied),
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberStreak
                        )
                        TextButton(onClick = {
                            showJoinPermissionsDialog = false
                            pendingJoinAction = null
                            openAppDetailsSettings(context)
                        }) {
                            Text(stringResource(R.string.rooms_open_app_settings), color = IndigoBright)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { joinPermissionLauncher.launch(pendingJoinPermissions.toTypedArray()) },
                    shape = RoundedCornerShape(Dimens.radiusSm),
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary, contentColor = TextPrimary)
                ) {
                    Text(if (permanentlyDenied) stringResource(R.string.rooms_try_again) else stringResource(R.string.rooms_allow_and_join))
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showJoinPermissionsDialog = false
                        val action = pendingJoinAction
                        pendingJoinAction = null
                        action?.invoke()
                    }) {
                        Text(stringResource(R.string.rooms_join_without), color = TextSecondary)
                    }
                    TextButton(onClick = {
                        showJoinPermissionsDialog = false
                        pendingJoinAction = null
                    }) {
                        Text(stringResource(R.string.action_not_now), color = TextSecondary)
                    }
                }
            }
        )
    }

    if (showCreateDialog) {
        CreateRoomDialog(
            defaultSubject = uiState.studentSubject,
            streams = uiState.availableStreams,
            initialStreamId = uiState.selectedStreamId,
            onCreate = { name, subject, isPrivate ->
                showCreateDialog = false
                guardedJoin { onCreateRoom(name, subject, isPrivate) }
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    if (showRulesSetupDialog) {
        AlertDialog(
            onDismissRequest = { showRulesSetupDialog = false },
            containerColor = SlateSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text(stringResource(R.string.rooms_setup_guide_title), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    Text(stringResource(R.string.rooms_setup_step1))
                    Text(stringResource(R.string.rooms_setup_step2))
                    Text(stringResource(R.string.rooms_setup_step3))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(
                            ClipData.newPlainText(
                                "Firestore Rules",
                                FirebaseRoomsRepository.PUBLIC_ROOMS_FIRESTORE_RULES
                            )
                        )
                        Toast.makeText(context, context.getString(R.string.rooms_rules_copied), Toast.LENGTH_SHORT).show()
                        showRulesSetupDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
                ) {
                    Text(stringResource(R.string.rooms_copy_rules))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRulesSetupDialog = false }) {
                    Text(stringResource(R.string.rooms_close), color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun PublicRoomRow(
    room: StudyRoom,
    isEntering: Boolean,
    onJoin: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .tactilePressResistance()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(SlateSurface)
            .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusMd))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = room.name,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(IndigoDim.copy(alpha = 0.45f))
                        .border(1.dp, IndigoPrimary.copy(alpha = 0.5f), RoundedCornerShape(50))
                        .padding(horizontal = Dimens.space2, vertical = 2.dp)
                ) {
                    Text(
                        text = room.subject,
                        style = MaterialTheme.typography.labelSmall,
                        color = IndigoBright,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = stringResource(R.string.rooms_studying_count, room.activeCount, room.maxParticipants),
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldFocus,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "• ${room.code}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = TextMuted,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        Button(
            onClick = onJoin,
            enabled = !isEntering,
            modifier = Modifier.tactilePressResistance(),
            shape = RoundedCornerShape(Dimens.radiusSm),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = IndigoPrimary,
                contentColor = TextPrimary
            )
        ) {
            if (isEntering) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = TextPrimary
                )
            } else {
                Text(stringResource(R.string.rooms_join), fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            }
        }
    }
}


@Composable
private fun CreateRoomDialog(
    defaultSubject: String,
    streams: List<AcademicStream>,
    initialStreamId: String,
    onCreate: (name: String, subject: String, isPrivate: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val effectiveStreams = streams.ifEmpty {
        listOf(
            AcademicStreams.SCIENCE_STREAM,
            AcademicStreams.COMMERCE_STREAM,
            AcademicStreams.ARTS_STREAM,
            AcademicStreams.CODING_STREAM
        )
    }
    var selectedStreamId by remember {
        mutableStateOf(
            effectiveStreams.firstOrNull { it.id == initialStreamId }?.id
                ?: effectiveStreams.first().id
        )
    }
    val activeStream = effectiveStreams.firstOrNull { it.id == selectedStreamId } ?: effectiveStreams.first()
    var roomName by remember { mutableStateOf("") }
    var subject by remember {
        mutableStateOf(defaultSubject.takeIf { it in listOf("JEE 2028", "NEET", "Boards", "Coding", "General") } ?: "General")
    }
    var isPrivate by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextPrimary,
        title = { Text(stringResource(R.string.rooms_create_dialog_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space3)) {
                OutlinedTextField(
                    value = roomName,
                    onValueChange = { roomName = it.take(50) },
                    label = { Text(stringResource(R.string.rooms_room_name_label)) },
                    placeholder = { Text(stringResource(R.string.rooms_room_name_placeholder)) },
                    singleLine = true,
                    colors = roomFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(R.string.profile_academic_stream),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    effectiveStreams.forEach { stream ->
                        val selected = stream.id == activeStream.id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) EmeraldDim.copy(alpha = 0.65f) else SlateElevated)
                                .border(
                                    1.dp,
                                    if (selected) EmeraldFocus else SlateBorder,
                                    RoundedCornerShape(50)
                                )
                                .clickable {
                                    selectedStreamId = stream.id
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = stream.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) EmeraldFocus else TextSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = subject,
                    onValueChange = {},
                    label = { Text(stringResource(R.string.rooms_subject_tag_label)) },
                    singleLine = true,
                    readOnly = true,
                    colors = roomFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("JEE 2028", "NEET", "Boards", "Coding", "General").forEach { tag ->
                        val selected = subject.equals(tag, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) IndigoPrimary else SlateElevated)
                                .border(
                                    1.dp,
                                    if (selected) IndigoBright else SlateBorder,
                                    RoundedCornerShape(50)
                                )
                                .clickable { subject = tag }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPrivate) stringResource(R.string.rooms_private_room) else stringResource(R.string.rooms_public_room),
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = if (isPrivate) stringResource(R.string.rooms_private_room_desc) else stringResource(R.string.rooms_public_room_desc),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = isPrivate,
                        onCheckedChange = { isPrivate = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBg,
                            checkedTrackColor = IndigoPrimary
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(roomName, subject, isPrivate) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = IndigoPrimary,
                    contentColor = TextPrimary
                )
            ) {
                Text(stringResource(R.string.rooms_create_and_enter), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) }
        }
    )
}

@Composable
internal fun roomFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedBorderColor = IndigoBright,
    unfocusedBorderColor = SlateBorder,
    focusedLabelColor = IndigoBright,
    unfocusedLabelColor = TextSecondary,
    cursorColor = IndigoBright,
    focusedContainerColor = ObsidianBg.copy(alpha = 0.5f),
    unfocusedContainerColor = ObsidianBg.copy(alpha = 0.35f)
)

private suspend fun exportWhiteboardPngToGallery(
    context: Context,
    wbState: DualWhiteboardState
): Boolean = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    val width = 1600
    val height = 1000
    val bgColor = 0xFF12141F.toInt()
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    try {
        val canvas = android.graphics.Canvas(bitmap)
        canvas.drawColor(bgColor)

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val step = 48f
        when (wbState.gridMode) {
            WhiteboardGridMode.NONE -> Unit
            WhiteboardGridMode.DOTS -> {
                gridPaint.color = 0x24FFFFFF
                gridPaint.style = Paint.Style.FILL
                var gx = step
                while (gx < width) {
                    var gy = step
                    while (gy < height) {
                        canvas.drawCircle(gx, gy, 2.5f, gridPaint)
                        gy += step
                    }
                    gx += step
                }
            }
            WhiteboardGridMode.RULED -> {
                gridPaint.style = Paint.Style.STROKE
                gridPaint.strokeWidth = 1.5f
                gridPaint.color = 0x20FFFFFF
                var gy = 56f
                while (gy < height) {
                    canvas.drawLine(0f, gy, width.toFloat(), gy, gridPaint)
                    gy += 56f
                }
            }
            WhiteboardGridMode.CORNELL -> {
                gridPaint.style = Paint.Style.STROKE
                gridPaint.strokeWidth = 2.0f
                gridPaint.color = 0x55EF4444
                val headerY = height * 0.10f
                val summaryY = height * 0.84f
                val cueX = width * 0.27f
                canvas.drawLine(0f, headerY, width.toFloat(), headerY, gridPaint)
                canvas.drawLine(cueX, headerY, cueX, summaryY, gridPaint)
                canvas.drawLine(0f, summaryY, width.toFloat(), summaryY, gridPaint)
                gridPaint.strokeWidth = 1.4f
                gridPaint.color = 0x20FFFFFF
                var gy = headerY + 52f
                while (gy < summaryY) {
                    canvas.drawLine(cueX + 12f, gy, width - 12f, gy, gridPaint)
                    gy += 52f
                }
            }
            WhiteboardGridMode.SQUARE -> {
                gridPaint.style = Paint.Style.STROKE
                gridPaint.strokeWidth = 1.5f
                var ix = 1
                var gx = step
                while (gx < width) {
                    gridPaint.color = if (ix % 4 == 0) 0x24FFFFFF else 0x12FFFFFF
                    canvas.drawLine(gx, 0f, gx, height.toFloat(), gridPaint)
                    gx += step
                    ix++
                }
                var iy = 1
                var gy = step
                while (gy < height) {
                    gridPaint.color = if (iy % 4 == 0) 0x24FFFFFF else 0x12FFFFFF
                    canvas.drawLine(0f, gy, width.toFloat(), gy, gridPaint)
                    gy += step
                    iy++
                }
            }
            WhiteboardGridMode.ISOMETRIC -> {
                gridPaint.style = Paint.Style.STROKE
                gridPaint.strokeWidth = 1.4f
                gridPaint.color = 0x1EFFFFFF
                val tan30 = kotlin.math.tan(Math.toRadians(30.0)).toFloat()
                val dy = step * tan30
                var gy = -height.toFloat()
                while (gy < height * 2f) {
                    canvas.drawLine(0f, gy, width.toFloat(), gy + width * tan30, gridPaint)
                    canvas.drawLine(0f, gy, width.toFloat(), gy - width * tan30, gridPaint)
                    gy += dy * 2f
                }
                var gx = step
                while (gx < width) {
                    canvas.drawLine(gx, 0f, gx, height.toFloat(), gridPaint)
                    gx += step
                }
            }
        }

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val scale = 2.0f
        for (stroke in wbState.activeStrokes) {
            val pts = stroke.points
            if (pts.isEmpty()) continue
            val strokeColor = if (stroke.isEraser) bgColor else stroke.colorArgb.toInt()
            val strokeWidth = (stroke.thickness * scale).coerceAtLeast(2f)
            strokePaint.color = strokeColor
            strokePaint.strokeWidth = strokeWidth

            if (pts.size == 1) {
                strokePaint.style = Paint.Style.FILL
                canvas.drawCircle(pts[0].x * width, pts[0].y * height, strokeWidth * 0.6f, strokePaint)
            } else if (stroke.shape == "line" || stroke.shape == "arrow") {
                strokePaint.style = Paint.Style.STROKE
                val x0 = pts.first().x * width
                val y0 = pts.first().y * height
                val x1 = pts.last().x * width
                val y1 = pts.last().y * height
                canvas.drawLine(x0, y0, x1, y1, strokePaint)
                if (stroke.shape == "arrow") {
                    val dx = (x1 - x0).toDouble()
                    val dy = (y1 - y0).toDouble()
                    if (kotlin.math.hypot(dx, dy) > 8.0) {
                        val angle = kotlin.math.atan2(dy, dx)
                        val headLen = (strokeWidth * 3.2f).coerceIn(24f, 64f)
                        val wing = Math.toRadians(28.0)
                        val ax1 = x1 - (headLen * kotlin.math.cos(angle - wing)).toFloat()
                        val ay1 = y1 - (headLen * kotlin.math.sin(angle - wing)).toFloat()
                        val ax2 = x1 - (headLen * kotlin.math.cos(angle + wing)).toFloat()
                        val ay2 = y1 - (headLen * kotlin.math.sin(angle + wing)).toFloat()
                        canvas.drawLine(x1, y1, ax1, ay1, strokePaint)
                        canvas.drawLine(x1, y1, ax2, ay2, strokePaint)
                    }
                }
            } else {
                strokePaint.style = Paint.Style.STROKE
                val path = android.graphics.Path().apply {
                    moveTo(pts.first().x * width, pts.first().y * height)
                    for (i in 1 until pts.size) {
                        val prev = pts[i - 1]
                        val cur = pts[i]
                        val midX = (prev.x + cur.x) * 0.5f * width
                        val midY = (prev.y + cur.y) * 0.5f * height
                        quadTo(prev.x * width, prev.y * height, midX, midY)
                    }
                    lineTo(pts.last().x * width, pts.last().y * height)
                }
                canvas.drawPath(path, strokePaint)
            }
        }

        val fileName = WhiteboardModel.exportFileName(wbState.mode)
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/LOCKED-IN")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
        val saved = resolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        } ?: false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        saved
    } catch (_: Exception) {
        false
    } finally {
        bitmap.recycle()
    }
}

