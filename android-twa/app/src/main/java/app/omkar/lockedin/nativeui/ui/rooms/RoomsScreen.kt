package app.omkar.lockedin.nativeui.ui.rooms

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
                modifier = modifier
            )
        }
    }

}

private fun resolvePaperColor(paperBackgroundArgb: Long, fallback: Color): Color =
    if (paperBackgroundArgb != 0L) Color(paperBackgroundArgb) else fallback

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawNotebookGrid(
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
    val gridInk = if (isLightPaper) Color(0xFF1E293B) else Color.White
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
private fun ContinuousStrokeWidthPopover(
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
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surface)
                .border(1.dp, palette.primaryBright.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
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
                            Text("${preset.toInt()}px", style = MaterialTheme.typography.labelSmall, color = if (active) palette.primaryBright else palette.textSecondary, fontSize = 10.sp)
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
private fun CustomColorPickerDialog(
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
        title = { Text("Custom Ink Color", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                        Text("Drag sliders or pick a swatch below", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    }
                }
                Text("Hue (${hue.roundToInt()}°)", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Slider(value = hue, onValueChange = { hue = it }, valueRange = 0f..360f)
                Text("Saturation (${(sat * 100).roundToInt()}%)", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Slider(value = sat, onValueChange = { sat = it }, valueRange = 0f..1f)
                Text("Brightness (${(value * 100).roundToInt()}%)", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Slider(value = value, onValueChange = { value = it }, valueRange = 0.08f..1f)

                val quickExtended = (listOf(
                    0xFFFFFFFFL, 0xFF0F172AL, 0xFF00F5D4L, 0xFFFACC15L,
                    0xFF38BDF8L, 0xFFFF5C72L, 0xFF34D399L, 0xFFA855F7L,
                    0xFFFB923CL, 0xFFF472B6L
                ) + savedSwatches).distinct()
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                Text("Use Color")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun PaperAndGridDialog(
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
        title = { Text("Paper & Grid Style", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Grid Mode", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, fontWeight = FontWeight.Bold)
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
                Text("Paper Background Color", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, fontWeight = FontWeight.Bold)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
            Button(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
private fun DualModeWhiteboardPanel(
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
        inlineOwner?.let { runCatching { ViewModelProvider(it)[RoomsViewModel::class.java] }.getOrNull() }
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
                .background(resolvePaperColor(wbState.paperBackgroundArgb, Color(0xFF0E1420)))
                .border(1.dp, SlateBorder, RoundedCornerShape(if (isFull) 0.dp else 14.dp))
        ) {
            // Header: Mode Segmented Toggle + Sync Badge + Collapse / Fullscreen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF131A29))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF090D16))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    WhiteboardMode.entries.forEach { mode ->
                        val active = wbState.mode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) IndigoPrimary else Color.Transparent)
                                .clickable { onSelectMode(mode) }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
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
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = when {
                            wbState.mode == WhiteboardMode.PERSONAL -> "🔒 Local scratchpad (private)"
                            isOfflineMode -> "📝 Shared board (offline local mode)"
                            else -> "🟢 Live room board (${wbState.sharedStrokes.size} strokes)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (wbState.mode == WhiteboardMode.SHARED && !isOfflineMode) EmeraldFocus else TextMuted
                    )
                    if (!isFull) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("S" to 180, "M" to 250, "L" to 360).forEach { (lbl, h) ->
                                val activeH = kotlin.math.abs(wbState.panelHeightDp - h) < 25
                                Box(
                                    modifier = Modifier
                                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .clip(RoundedCornerShape(6.dp))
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
                        .padding(horizontal = 8.dp, vertical = 4.dp),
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
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (wbState.tool == tool) IndigoDim else SlateElevated)
                                .clickable { onSelectTool(tool) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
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
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("${(wbState.zoomScale * 100).toInt()}% • Reset", style = MaterialTheme.typography.labelSmall, color = IndigoBright, maxLines = 1)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (wbState.gridMode != WhiteboardGridMode.NONE) IndigoDim else SlateElevated)
                            .clickable(onClick = onCycleGrid)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(wbState.gridMode.label, style = MaterialTheme.typography.labelSmall, color = if (wbState.gridMode != WhiteboardGridMode.NONE) IndigoBright else TextSecondary, maxLines = 1, softWrap = false)
                    }
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (showInlineSizeSlider) IndigoDim else SlateElevated)
                            .clickable {
                                if (inlineVm != null) showInlineSizeSlider = !showInlineSizeSlider else onCycleThickness()
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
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
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
                        .clip(RoundedCornerShape(0.dp))
                        .background(resolvePaperColor(wbState.paperBackgroundArgb, Color(0xFF101722)))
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
                        paperColor = resolvePaperColor(wbState.paperBackgroundArgb, Color(0xFF101722)),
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
                                drawContext.canvas.nativeCanvas.drawText("🖼 $label", rx + 10f, ry + 48f, tp)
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
                        val baseColor = if (stroke.isEraser) Color(0xFF101722) else Color(stroke.colorArgb)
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
                        val handleInk = if (resolvePaperColor(wbState.paperBackgroundArgb, Color(0xFF101722)).luminance() > 0.5f) Color(0xFF172554) else Color.White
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
                        val previewColor = (if (wbState.tool == WhiteboardTool.ERASER) resolvePaperColor(wbState.paperBackgroundArgb, Color(0xFF101722)) else Color(wbState.selectedColorArgb))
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
                            .background(Color(0xFF0A0E17))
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
            Box(modifier = Modifier.fillMaxSize().background(resolvePaperColor(wbState.paperBackgroundArgb, Color(0xFF0E1420)))) {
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
                            contentDescription = null,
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
                Text("Cancel", fontWeight = FontWeight.SemiBold)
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
            text = "Room ${room.code} • ${room.subject}",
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
    val transition = rememberInfiniteTransition(label = "room_skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(animation = tween(900), repeatMode = RepeatMode.Reverse),
        label = "room_skeleton_alpha"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(SlateSurface.copy(alpha = alpha))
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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                roomCategories.forEach { category ->
                    val selected = selectedRoomCategory == category
                    Text(
                        text = category,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (selected) EmeraldDim else SlateSurface)
                            .border(1.dp, if (selected) EmeraldFocus else SlateBorder, RoundedCornerShape(50))
                            .clickable { selectedRoomCategory = category }.padding(horizontal = 14.dp, vertical = 8.dp),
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
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = "Study Rooms",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Live co-study & synchronized timers",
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
                            contentDescription = "Refresh rooms",
                            tint = TextSecondary
                        )
                    }
                    Button(
                        onClick = { showCreateDialog = true },
                        enabled = !uiState.isEnteringRoom,
                        modifier = Modifier.tactilePressResistance(),
                        shape = RoundedCornerShape(12.dp),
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
                                text = "Joining…",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        } else {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Create",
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

        // Hero Launch Card: Offline Subject Notebooks & Rough-Work Pad
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .tactilePressResistance()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                EmeraldDim.copy(alpha = 0.35f),
                                IndigoDim.copy(alpha = 0.45f)
                            )
                        )
                    )
                    .border(1.2.dp, EmeraldFocus.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenNotebook)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(EmeraldFocus.copy(alpha = 0.18f))
                            .border(1.dp, EmeraldFocus.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = null,
                            tint = EmeraldFocus,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Subject Notebooks & Rough-Work Pad",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Offline .json.gz slide decks • ${uiState.selectedFolder} • + Photo • ML Kit Ink",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(EmeraldFocus.copy(alpha = 0.2f))
                        .border(1.dp, EmeraldFocus.copy(alpha = 0.5f), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Open",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldFocus,
                        fontWeight = FontWeight.Bold
                    )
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
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = AmberStreak
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Retry Sync",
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
                        .clip(RoundedCornerShape(14.dp))
                        .background(CrimsonAlert.copy(alpha = 0.14f))
                        .border(1.dp, CrimsonAlert.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Cloud Sync Blocked (HTTP 403: PERMISSION_DENIED)",
                        style = MaterialTheme.typography.titleSmall,
                        color = CrimsonAlert,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Offline/local room mode is active so your timer and chat still work. To enable live cloud sync, deploy firestore.rules or enable Anonymous Sign-In in Firebase Console.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                Toast.makeText(context, "Firestore rules copied to clipboard", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Rules", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium)
                        }
                        Button(
                            onClick = { showRulesSetupDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Setup Guide", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        } else if (!uiState.statusBanner.isNullOrBlank() && !uiState.isOfflineMode && uiState.joinPhase != JoinPhase.FAILED) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AmberDim.copy(alpha = 0.3f))
                        .border(1.dp, AmberStreak.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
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
                        text = "Couldn't join room",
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
                            Text("Retry", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = onDismissJoinFailure,
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                            shape = RoundedCornerShape(Dimens.radiusSm)
                        ) {
                            Text("Dismiss", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // Join by Code Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .tactilePressResistance()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF171716), Color(0xFF090A0A))))
                    .border(1.dp, AmberStreak.copy(alpha = 0.26f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Join by Room Code",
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
                        placeholder = { Text("e.g. X7K9M2") },
                        singleLine = true,
                        colors = roomFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { guardedJoin(onJoinByCode) },
                        enabled = !uiState.isEnteringRoom && uiState.joinCodeInput.isNotBlank(),
                        modifier = Modifier.tactilePressResistance(),
                        shape = RoundedCornerShape(12.dp),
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
                            Text("Join", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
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
                    text = "Public Study Rooms",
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
                        text = "${uiState.rooms.size} active",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }

        if (visibleRooms.isEmpty() && uiState.isLoadingDirectory) {
            // R2 Step 6: skeleton rows while the directory loads — never a blank screen.
            items(3) {
                SkeletonRoomRow()
            }
        } else if (visibleRooms.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SlateSurface)
                        .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = IndigoBright,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = "No public rooms right now — create one",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "Start a 6-character room and invite peers with the code.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Button(
                        onClick = { showCreateDialog = true },
                        enabled = !uiState.isEnteringRoom,
                        modifier = Modifier.heightIn(min = 44.dp),
                        shape = RoundedCornerShape(Dimens.radiusSm),
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary, contentColor = TextPrimary)
                    ) {
                        Text("Create a room", fontWeight = FontWeight.SemiBold)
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
                    text = "Camera & microphone",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    Text(
                        text = "Rooms can share your camera and microphone — only if you turn them on inside the room, so friends can see and hear you while studying. Joining works without either permission: timer, chat and whiteboard always work.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    if (permanentlyDenied) {
                        Text(
                            text = "A permission was permanently denied. Enable it in system settings, or just join without it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberStreak
                        )
                        TextButton(onClick = {
                            showJoinPermissionsDialog = false
                            pendingJoinAction = null
                            openAppDetailsSettings(context)
                        }) {
                            Text("Open app settings", color = IndigoBright)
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
                    Text(if (permanentlyDenied) "Try again" else "Allow & join")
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
                        Text("Join without", color = TextSecondary)
                    }
                    TextButton(onClick = {
                        showJoinPermissionsDialog = false
                        pendingJoinAction = null
                    }) {
                        Text("Not now", color = TextSecondary)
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
            title = { Text("Firebase Rooms Setup Guide", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("1. Open Firebase Console -> Authentication -> Sign-in method and enable Anonymous Sign-In.")
                    Text("2. Or open Firestore Database -> Rules, tap 'Copy Rules' on the banner, paste the rules, and click Publish.")
                    Text("3. Tap Refresh in Study Rooms. Meanwhile, local/offline room creation, timer, and chat continue working.")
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
                        Toast.makeText(context, "Firestore rules copied!", Toast.LENGTH_SHORT).show()
                        showRulesSetupDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
                ) {
                    Text("Copy Rules")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRulesSetupDialog = false }) {
                    Text("Close", color = TextSecondary)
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
            .clip(RoundedCornerShape(16.dp))
            .background(SlateSurface)
            .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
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
                        .padding(horizontal = 8.dp, vertical = 2.dp)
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
                    text = "${room.activeCount}/${room.maxParticipants} Studying",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldFocus,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "• ${room.code}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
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
            shape = RoundedCornerShape(10.dp),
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
                Text("Join", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun ActiveRoomContent(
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
    val isLandscape = windowWidthTier(LocalConfiguration.current.screenWidthDp) == WindowWidthTier.STUDY_DECK_720
    var zoomWindowEnabled by remember { mutableStateOf(false) }
    var activeRoomTab by remember(room.id) { mutableStateOf(0) } // 0 = Desk & Timer, 1 = Board & Notes, 2 = Peers & Chat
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
                    .clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF171716), Color(0xFF090A0A))))
                    .border(1.dp, AmberStreak.copy(alpha = 0.26f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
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
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (room.isPrivate) Icons.Rounded.Lock else Icons.Rounded.Public,
                                contentDescription = null,
                                tint = IndigoBright,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${room.subject} • ${if (room.isPrivate) "Private" else "Public"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showLeaveSummary = true },
                        modifier = Modifier.heightIn(min = 44.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Leave", maxLines = 1, softWrap = false)
                    }
                }
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Participants ${uiState.participants.size}",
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
                    val badgeLabel = when {
                        isOffline -> "Offline Fallback"
                        hasConnectedP2p -> "Connected • P2P"
                        else -> "Syncing"
                    }
                    val badgeTint = when {
                        isOffline -> AmberStreak
                        hasConnectedP2p -> EmeraldFocus
                        else -> IndigoBright
                    }
                    val badgeBg = when {
                        isOffline -> AmberDim.copy(alpha = 0.28f)
                        hasConnectedP2p -> EmeraldDim.copy(alpha = 0.35f)
                        else -> IndigoDim.copy(alpha = 0.35f)
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(badgeBg)
                            .border(1.dp, badgeTint.copy(alpha = 0.55f), RoundedCornerShape(50))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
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
                            .border(1.dp, IndigoPrimary.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .clickable {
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
                            color = IndigoBright,
                            maxLines = 1,
                            softWrap = false
                        )
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy room code",
                            tint = IndigoBright,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    IconButton(onClick = onSyncRoom, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Sync room", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { diagnosticsExpanded = !diagnosticsExpanded }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.BugReport,
                            contentDescription = "Connection Diagnostics",
                            tint = if (diagnosticsExpanded) IndigoBright else TextMuted,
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
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SlateSurface)
                        .border(1.dp, SlateBorder, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Connection Diagnostics",
                            color = IndigoBright,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Room connection diagnostics", diagnosticsText))
                            Toast.makeText(context, "Debug log copied", Toast.LENGTH_SHORT).show()
                        }) { Text("Copy Debug Log", color = EmeraldFocus, style = MaterialTheme.typography.labelSmall) }
                    }
                    Text(
                        text = diagnosticsText,
                        color = TextSecondary,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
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
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(if (uiState.roomTimerRunning) listOf(Color(0xFF261A0C), Color(0xFF0D0E0D)) else listOf(Color(0xFF0B211D), Color(0xFF0D0E0D))))
                    .border(
                        1.dp,
                        if (uiState.roomTimerRunning) EmeraldFocus.copy(alpha = 0.6f) else SlateBorder,
                        RoundedCornerShape(16.dp)
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                .clickable {
                                    if (preset == "Custom") customMinutes.toIntOrNull()?.let(onResetCustomTimer)
                                    else onSetPreset(preset)
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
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
                    OutlinedTextField(customMinutes, { customMinutes = it.filter(Char::isDigit).take(3) }, label = { Text("min") }, singleLine = true, modifier = Modifier.width(72.dp))
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Deep Focus", "Solving Problems", "Open for Doubts", "On Break").forEach { intent ->
                        val activeIntent = intent == uiState.studyIntent
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (activeIntent) EmeraldDim.copy(alpha = 0.4f) else SlateElevated)
                                .border(1.dp, if (activeIntent) EmeraldFocus else SlateBorder, RoundedCornerShape(50))
                                .clickable { onSetIntent(intent) }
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = onResetRoomTimer) {
                        Icon(
                            imageVector = Icons.Rounded.Replay,
                            contentDescription = "Reset room timer",
                            tint = TextSecondary
                        )
                    }
                    FilledIconButton(
                        onClick = onToggleRoomTimer,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (uiState.roomTimerRunning) AmberStreak else IndigoPrimary,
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
                    .clip(RoundedCornerShape(16.dp))
                    .background(SlateSurface)
                    .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Co-Study Media",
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                if (controlsVisible) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    var routeMenuOpen by remember { mutableStateOf(false) }
                    Box {
                        TextButton(onClick = { routeMenuOpen = true }) { Text("Audio · ${mediaState.audioRoute} ▾", color = EmeraldFocus) }
                        androidx.compose.material3.DropdownMenu(expanded = routeMenuOpen, onDismissRequest = { routeMenuOpen = false }) {
                            listOf("Bluetooth", "Wired", "Speaker", "Earpiece").forEach { route ->
                                androidx.compose.material3.DropdownMenuItem(text = { Text(route) }, onClick = { onSetAudioRoute(route); routeMenuOpen = false })
                            }
                        }
                    }
                }
                if (controlsVisible) Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (uiState.deskDimEnabled) IndigoDim.copy(alpha = 0.4f) else SlateElevated)
                            .border(1.dp, if (uiState.deskDimEnabled) IndigoBright else SlateBorder, RoundedCornerShape(12.dp))
                            .clickable { onSetDeskDim(!uiState.deskDimEnabled) }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (uiState.deskDimEnabled) "Desk Dim: ON" else "Desk Dim",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.deskDimEnabled) IndigoBright else TextSecondary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SlateElevated)
                            .border(1.dp, SlateBorder, RoundedCornerShape(12.dp))
                            .clickable(onClick = onSwitchCamera)
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Switch cam",
                            style = MaterialTheme.typography.labelSmall,
                            color = IndigoBright,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (noiseDrawerExpanded) EmeraldDim.copy(alpha = 0.35f) else SlateElevated)
                            .border(1.dp, if (noiseDrawerExpanded) EmeraldFocus else SlateBorder, RoundedCornerShape(12.dp))
                            .clickable { noiseDrawerExpanded = !noiseDrawerExpanded }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Focus sound",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (noiseDrawerExpanded) EmeraldFocus else IndigoBright,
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
                        Text("Share Live Study Activity", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        Text("P2P DataChannel only • 0 Firestore quota", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Switch(
                        checked = uiState.shareLiveActivity,
                        onCheckedChange = onToggleShareLiveActivity
                    )
                }
                androidx.compose.animation.AnimatedVisibility(visible = noiseDrawerExpanded && controlsVisible) {
                    Column(Modifier.fillMaxWidth().background(SlateElevated, RoundedCornerShape(12.dp)).padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Brown / Pink noise", Modifier.weight(1f), color = TextPrimary)
                            Switch(checked = uiState.noiseEnabled, onCheckedChange = onSetNoise)
                        }
                        Row {
                            TextButton(onClick = { onSetNoiseColor(app.omkar.lockedin.nativeui.audio.ProceduralNoisePlayer.Color.BROWN) }) { Text("Brown", color = if (uiState.noiseColor == app.omkar.lockedin.nativeui.audio.ProceduralNoisePlayer.Color.BROWN) AmberStreak else TextMuted) }
                            TextButton(onClick = { onSetNoiseColor(app.omkar.lockedin.nativeui.audio.ProceduralNoisePlayer.Color.PINK) }) { Text("Pink", color = if (uiState.noiseColor == app.omkar.lockedin.nativeui.audio.ProceduralNoisePlayer.Color.PINK) AmberStreak else TextMuted) }
                        }
                        Slider(value = uiState.noiseVolume, onValueChange = onSetNoiseVolume, valueRange = 0f..1f)
                        Text("${(uiState.noiseVolume * 100).toInt()}% • local playback only", color = TextMuted)
                    }
                }
            }
        }
    }

    val peersAndChatItems: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
        // Participant Grid (isolated so remoteVideoTracks & speakerLevels only recompose cards)
        item(contentType = "participant_grid") {
            val remoteVideoTracks by webRtcClient?.remoteVideoTracks?.collectAsStateWithLifecycle()
                ?: remember { mutableStateOf(emptyMap()) }
            val speakerLevels by webRtcClient?.speakerLevels?.collectAsStateWithLifecycle()
                ?: remember { mutableStateOf(emptyMap()) }
            val remainingSeconds by roomRemainingSecondsFlow?.collectAsStateWithLifecycle()
                ?: remember(uiState.roomRemainingSeconds) { mutableIntStateOf(uiState.roomRemainingSeconds) }
            val formattedTimer = remember(remainingSeconds) { RoomsUiState.formatRoomSeconds(remainingSeconds) }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Participants (${uiState.participants.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                if (!controlsVisible) Text("Desk Dim • tap to wake", color = TextMuted, modifier = Modifier.fillMaxWidth())
                val dedupedParticipants = remember(uiState.participants) {
                    uiState.participants.distinctBy { it.peerId }
                }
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
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF171716), Color(0xFF0B0B0D))))
                .border(1.dp, AmberStreak.copy(alpha = 0.2f), RoundedCornerShape(16.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Session intention & Whiteboard", color = AmberStreak, style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(sessionGoal, { sessionGoal = it.take(100) }, label = { Text("Chapter / problem set goal") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(EmeraldDim.copy(alpha = 0.4f))
                        .border(1.dp, EmeraldFocus.copy(alpha = 0.65f), RoundedCornerShape(50))
                        .clickable { onSaveRoomSession(0, room.subject, sessionGoal) }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "Save goal",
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
                    Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, tint = EmeraldFocus, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Open Full-Screen Notebook (${uiState.selectedFolder})",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldFocus,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedTextField(scratchpad, { scratchpad = it.take(500) }, label = { Text("Quick text / math note") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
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
                    .clip(RoundedCornerShape(16.dp))
                    .background(SlateSurface)
                    .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Room Chat",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )

                if (uiState.messages.isEmpty()) {
                    Text(
                        text = "No messages yet. Say hi or share your study goal!",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        modifier = Modifier.padding(vertical = 8.dp)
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = uiState.chatInput,
                        onValueChange = onChatInputChange,
                        placeholder = { Text("Send a message…") },
                        singleLine = true,
                        colors = roomFieldColors(),
                        modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                    )
                    FilledIconButton(
                        onClick = onSendMessage,
                        enabled = uiState.chatInput.isNotBlank(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = IndigoPrimary,
                            contentColor = TextPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send message"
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
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                    .background(SlateSurface)
                    .border(1.dp, SlateBorder)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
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
                                color = IndigoBright,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("LOCKED-IN Room Code", room.code))
                                    Toast.makeText(context, "Room code copied: ${room.code}", Toast.LENGTH_SHORT).show()
                                }
                            )
                            Text("•", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = "${uiState.participants.size} in room",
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
                                .padding(horizontal = 10.dp, vertical = 4.dp)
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
                                containerColor = if (uiState.roomTimerRunning) AmberStreak else IndigoPrimary,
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
                                contentDescription = "Leave room",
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
                                .background(if (selected) IndigoDim else SlateElevated)
                                .border(1.dp, if (selected) IndigoBright else SlateBorder, RoundedCornerShape(50))
                                .clickable { activeRoomTab = idx }
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) IndigoBright else TextSecondary,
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
        AlertDialog(
            onDismissRequest = { showLeaveSummary = false },
            title = { Text("Room session summary") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Goal: ${sessionGoal.ifBlank { "Study session" }}")
                Text("Notes: ${scratchpad.ifBlank { "No scratchpad notes" }}")
                Text("Save session time before leaving?")
            } },
            confirmButton = { TextButton(onClick = {
                val mins = ((System.currentTimeMillis() - sessionStartedAt).coerceAtLeast(0L) / 60_000L).toInt()
                onSaveRoomSession(mins, room.subject, sessionGoal.ifBlank { uiState.studyIntent })
                showLeaveSummary = false
                onLeaveRoom()
            }) { Text("Save & Leave") } },
            dismissButton = { TextButton(onClick = { showLeaveSummary = false; onLeaveRoom() }) { Text("Leave without saving") } }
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
    val tint = if (running) Color(0xFFFFB94D) else Color(0xFF42D6B0)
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
        drawCircle(Color(0xFF090A0A), radius = radius * 0.70f, center = center)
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
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) EmeraldDim.copy(alpha = 0.5f) else SlateElevated)
            .border(
                1.dp,
                if (active) EmeraldFocus.copy(alpha = 0.7f) else SlateBorder,
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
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
            .background(SlateSurface)
            .border(
                1.dp,
                if (speakerLevel > 0.12f) EmeraldFocus.copy(alpha = speakerLevel.coerceIn(0f, 1f)) else if (peer.isSelf) IndigoPrimary.copy(alpha = 0.6f) else SlateBorder,
                RoundedCornerShape(Dimens.radiusMd)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val videoTrack = if (peer.isSelf) mediaState.localVideoTrack else remoteVideoTrack
        if ((peer.isSelf && camOn || !peer.isSelf) && videoTrack != null && webRtcClient != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (spotlight) 300.dp else 110.dp)
                    .clip(RoundedCornerShape(10.dp))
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
                Text("◉  Audio connected • video recovering", color = EmeraldFocus)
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
                    .background(Brush.linearGradient(listOf(IndigoPrimary, IndigoBright))),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = peer.initials,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            }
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
                        else -> IndigoBright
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
                        else IndigoDim.copy(alpha = 0.4f)
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (timerShared) "TIMER $formattedTimer" else peer.status.replace('_', ' '),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (focusing || timerShared) EmeraldFocus else IndigoBright,
                    maxLines = 1
                )
            }
            if (micOn) {
                Text(
                    text = "LIVE",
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(IndigoDim.copy(alpha = 0.28f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "🎧 $formattedActivity",
                    style = MaterialTheme.typography.labelSmall,
                    color = IndigoBright,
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
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("🔥", "⚡", "🎯").forEach { emoji ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(SlateElevated)
                                    .border(1.dp, SlateBorder, RoundedCornerShape(50))
                                    .clickable { onSendSilentCheer(emoji) }
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Text(text = emoji, fontSize = 11.sp)
                            }
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                if (activeCheer != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(EmeraldFocus.copy(alpha = 0.22f))
                            .border(1.dp, EmeraldFocus.copy(alpha = 0.55f), RoundedCornerShape(50))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(text = "${activeCheer.emoji}!", fontSize = 12.sp, color = EmeraldFocus, fontWeight = FontWeight.Bold)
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
            .background(if (msg.isSelf) IndigoDim.copy(alpha = 0.35f) else SlateElevated)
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
                    color = if (msg.isSelf) IndigoBright else EmeraldFocus,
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
        title = { Text("Create Study Room", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = roomName,
                    onValueChange = { roomName = it.take(50) },
                    label = { Text("Room Name") },
                    placeholder = { Text("Late Night Focus Grind") },
                    singleLine = true,
                    colors = roomFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Academic Stream",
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
                    label = { Text("Subject Tag") },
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
                        text = if (isPrivate) "Private Room" else "Public Room",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                        text = if (isPrivate) "Hidden from Rooms; join with its exact 6-character code" else "Listed in Rooms for 1-tap joining",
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
                Text("Create & Enter")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun roomFieldColors() = OutlinedTextFieldDefaults.colors(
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

private enum class StudioGestureMode {
    NONE,
    RULER_ROTATE,
    RULER_DRAG,
    HANDS_PAN,
    VIEWFINDER_DRAG,
    LASSO_GROUP_DRAG,
    SINGLE_ITEM_DRAG,
    INK_DRAW,
    MULTI_TRANSFORM
}

private class StudioCanvasPointerState {
    var stylusHoverActive: Boolean = false
    var stylusTouching: Boolean = false
    var lastStylusActivityMs: Long = 0L
    var activePointerId: Int = -1
    var activePointerIsStylus: Boolean = false
    val palmRejectedIds: HashSet<Int> = HashSet(8)
    var mode: StudioGestureMode = StudioGestureMode.NONE
    var effectiveTool: WhiteboardTool = WhiteboardTool.PEN
    var barrelLasso: Boolean = false
    var isErasingGesture: Boolean = false
    var activeRulerEdgeSign: Float? = null
    var downPos: Offset = Offset.Zero
    var downTimeMs: Long = 0L
    var movedDistancePx: Float = 0f
    var lastScreenPos: Offset = Offset.Zero
    var lastScreenTimeMs: Long = 0L
    var lastSignificantMoveMs: Long = 0L
    var lastSignificantMovePos: Offset = Offset.Zero
    var rulerBaseAngle: Float = 0f
    var rulerStartPointerAngle: Float = 0f
    var prevRulerPos: Offset = Offset.Zero
    var prevPanPos: Offset = Offset.Zero
    var vfHandle: WhiteboardModel.SelectionHandle? = null
    var vfPrevNorm: NormalizedPoint = NormalizedPoint(0f, 0f)
    var vfWorking: WhiteboardModel.ZoomViewfinder = WhiteboardModel.ZoomViewfinder()
    var lassoHandle: WhiteboardModel.SelectionHandle? = null
    var lassoPrevNorm: NormalizedPoint = NormalizedPoint(0f, 0f)
    var lassoWorkingBounds: WhiteboardModel.NormalizedBounds? = null
    var singleWorking: SharedStroke? = null
    var singleHandle: WhiteboardModel.SelectionHandle? = null
    var singlePrevNorm: NormalizedPoint = NormalizedPoint(0f, 0f)
    var multiStartMs: Long = 0L
    var suppressMultiTapUndoRedo: Boolean = false
    var multiMaxPointers: Int = 1
    var multiPrevCentroid: Offset = Offset.Zero
    var multiPrevSpan: Float = 0f
    var multiStartSpan: Float = 0f
    var multiMovedPx: Float = 0f
}

private fun isStylusToolType(toolType: Int): Boolean =
    toolType == MotionEvent.TOOL_TYPE_STYLUS || toolType == MotionEvent.TOOL_TYPE_ERASER

private fun gridNormalizedStep(
    gridMode: WhiteboardGridMode,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    densityPx: Float
): Pair<Float, Float> {
    val stepDp = when (gridMode) {
        WhiteboardGridMode.RULED, WhiteboardGridMode.ISOMETRIC -> 28f
        WhiteboardGridMode.CORNELL -> 26f
        else -> 24f
    }
    val stepPx = stepDp * densityPx
    val sx = (stepPx / canvasWidthPx.coerceAtLeast(1f)).coerceIn(0.005f, 0.25f)
    val sy = (stepPx / canvasHeightPx.coerceAtLeast(1f)).coerceIn(0.005f, 0.25f)
    return sx to sy
}

private fun snapPointToGrid(
    pt: NormalizedPoint,
    stepX: Float,
    stepY: Float,
    unrestricted: Boolean
): NormalizedPoint {
    val rx = kotlin.math.round(pt.x / stepX) * stepX
    val ry = kotlin.math.round(pt.y / stepY) * stepY
    return if (unrestricted) {
        NormalizedPoint(rx, ry)
    } else {
        NormalizedPoint(rx.coerceIn(0f, 1f), ry.coerceIn(0f, 1f))
    }
}

private fun loadSavedNotebooksIndex(context: Context): List<NoteDeck> {
    val dir = File(context.filesDir, "notebooks")
    if (!dir.exists() || !dir.isDirectory) return emptyList()
    val files = dir.listFiles { f ->
        f.isFile && f.name.endsWith(".json.gz") && f.name != "_folders.json.gz"
    }.orEmpty()
    return files.mapNotNull { file ->
        runCatching {
            val raw = NotesStorage.gzipDecompress(file.readBytes())
            NotesStorage.deserializeDeck(raw)?.let { deck ->
                val effectiveTs = maxOf(deck.updatedAtMs, file.lastModified())
                if (effectiveTs > deck.updatedAtMs) deck.copy(updatedAtMs = effectiveTs) else deck
            }
        }.getOrNull()
    }.sortedByDescending { it.updatedAtMs }
}

private fun loadFreshNotebookDeck(context: Context, fallback: NoteDeck): NoteDeck {
    val dir = File(context.filesDir, "notebooks")
    val safeFolder = fallback.folderName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "default" }
    val safeId = fallback.id.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "default" }
    val file = File(dir, "${safeFolder}__${safeId}.json.gz")
    if (!file.exists() || !file.isFile) return fallback
    return runCatching {
        NotesStorage.deserializeDeck(NotesStorage.gzipDecompress(file.readBytes()))
    }.getOrNull() ?: fallback
}

private fun DrawScope.drawLiveStrokeZeroAlloc(
    pts: List<NormalizedPoint>,
    widths: List<Float>,
    color: Color,
    width: Float,
    shape: String,
    isDashed: Boolean,
    penStyleId: String,
    isLasso: Boolean,
    canvasW: Float,
    canvasH: Float,
    nativePath: android.graphics.Path,
    nativePaint: android.graphics.Paint,
    haloPaint: android.graphics.Paint,
    lassoDashEffect: android.graphics.DashPathEffect,
    strokeDashEffect: android.graphics.DashPathEffect,
    originX: Float = 0f,
    originY: Float = 0f,
    spanX: Float = 1f,
    spanY: Float = 1f,
    widthMultiplier: Float = 1f
) {
    if (pts.isEmpty()) return
    val safeSpanX = spanX.coerceAtLeast(0.005f)
    val safeSpanY = spanY.coerceAtLeast(0.005f)
    fun mx(nx: Float): Float = ((nx - originX) / safeSpanX) * canvasW
    fun my(ny: Float): Float = ((ny - originY) / safeSpanY) * canvasH

    val nc = drawContext.canvas.nativeCanvas
    val argb = color.toArgb()
    nativePaint.style = android.graphics.Paint.Style.STROKE
    nativePaint.strokeCap = android.graphics.Paint.Cap.ROUND
    nativePaint.strokeJoin = android.graphics.Paint.Join.ROUND
    nativePaint.color = argb
    nativePaint.pathEffect = when {
        isLasso -> lassoDashEffect
        isDashed || shape == "dashed_line" -> strokeDashEffect
        else -> null
    }
    val scaledWidth = (width * widthMultiplier).coerceAtLeast(0.8f)

    if (isLasso) {
        if (pts.size < 2) return
        nativePaint.strokeWidth = 2.2f
        nativePath.rewind()
        nativePath.moveTo(mx(pts[0].x), my(pts[0].y))
        for (i in 1 until pts.size) {
            nativePath.lineTo(mx(pts[i].x), my(pts[i].y))
        }
        nc.drawPath(nativePath, nativePaint)
        return
    }

    if (pts.size == 1) {
        nativePaint.style = android.graphics.Paint.Style.FILL
        nc.drawCircle(mx(pts[0].x), my(pts[0].y), scaledWidth * 0.55f, nativePaint)
        nativePaint.style = android.graphics.Paint.Style.STROKE
        return
    }

    when (shape) {
        "line", "dashed_line", "arrow" -> {
            val x0 = mx(pts.first().x)
            val y0 = my(pts.first().y)
            val x1 = mx(pts.last().x)
            val y1 = my(pts.last().y)
            nativePaint.strokeWidth = scaledWidth
            nc.drawLine(x0, y0, x1, y1, nativePaint)
            if (shape == "arrow") {
                val dx = (x1 - x0).toDouble()
                val dy = (y1 - y0).toDouble()
                if (kotlin.math.hypot(dx, dy) > 4.0) {
                    val angle = kotlin.math.atan2(dy, dx)
                    val headLen = (scaledWidth * 3.2f).coerceIn(14f, 34f)
                    val wing = Math.toRadians(28.0)
                    nativePaint.pathEffect = null
                    nc.drawLine(
                        x1,
                        y1,
                        x1 - (headLen * kotlin.math.cos(angle - wing)).toFloat(),
                        y1 - (headLen * kotlin.math.sin(angle - wing)).toFloat(),
                        nativePaint
                    )
                    nc.drawLine(
                        x1,
                        y1,
                        x1 - (headLen * kotlin.math.cos(angle + wing)).toFloat(),
                        y1 - (headLen * kotlin.math.sin(angle + wing)).toFloat(),
                        nativePaint
                    )
                }
            }
        }
        "rectangle" -> {
            val left = minOf(mx(pts.first().x), mx(pts.last().x))
            val top = minOf(my(pts.first().y), my(pts.last().y))
            val right = maxOf(mx(pts.first().x), mx(pts.last().x))
            val bottom = maxOf(my(pts.first().y), my(pts.last().y))
            nativePaint.strokeWidth = scaledWidth
            nc.drawRect(left, top, right, bottom, nativePaint)
        }
        "circle", "ellipse" -> {
            val left = minOf(mx(pts.first().x), mx(pts.last().x))
            val top = minOf(my(pts.first().y), my(pts.last().y))
            val right = maxOf(mx(pts.first().x), mx(pts.last().x))
            val bottom = maxOf(my(pts.first().y), my(pts.last().y))
            nativePaint.strokeWidth = scaledWidth
            nc.drawOval(left, top, right, bottom, nativePaint)
        }
        "triangle" -> {
            val (a, b, c) = if (pts.size >= 3) {
                Triple(pts[0], pts[1], pts[2])
            } else {
                val left = minOf(pts.first().x, pts.last().x)
                val right = maxOf(pts.first().x, pts.last().x)
                val top = minOf(pts.first().y, pts.last().y)
                val bottom = maxOf(pts.first().y, pts.last().y)
                Triple(
                    NormalizedPoint((left + right) * 0.5f, top),
                    NormalizedPoint(left, bottom),
                    NormalizedPoint(right, bottom)
                )
            }
            nativePaint.strokeWidth = scaledWidth
            nativePath.rewind()
            nativePath.moveTo(mx(a.x), my(a.y))
            nativePath.lineTo(mx(b.x), my(b.y))
            nativePath.lineTo(mx(c.x), my(c.y))
            nativePath.close()
            nc.drawPath(nativePath, nativePaint)
        }
        "cloze" -> {
            val left = minOf(mx(pts.first().x), mx(pts.last().x))
            val top = minOf(my(pts.first().y), my(pts.last().y))
            val right = maxOf(left + 96f, maxOf(mx(pts.first().x), mx(pts.last().x)))
            val bottom = maxOf(top + 36f, maxOf(my(pts.first().y), my(pts.last().y)))
            nativePaint.style = android.graphics.Paint.Style.FILL
            nativePaint.color = Color(0xCC151824).toArgb()
            nc.drawRoundRect(left, top, right, bottom, 12f, 12f, nativePaint)
            nativePaint.style = android.graphics.Paint.Style.STROKE
            nativePaint.color = IndigoPrimary.toArgb()
            nativePaint.strokeWidth = 2f
            nc.drawRoundRect(left, top, right, bottom, 12f, 12f, nativePaint)
        }
        else -> {
            val hasDash = nativePaint.pathEffect != null
            val isBrushStyle = penStyleId == PenStyle.BRUSH.id && !hasDash
            val isChiselStyle = penStyleId == PenStyle.CHISEL_CALLIGRAPHY.id
            val isPencilStyle = penStyleId == PenStyle.PENCIL.id
            if (isChiselStyle) {
                nativePaint.strokeCap = android.graphics.Paint.Cap.SQUARE
                nativePaint.strokeJoin = android.graphics.Paint.Join.BEVEL
            } else if (isPencilStyle) {
                nativePaint.color = color.copy(alpha = (color.alpha * 0.78f).coerceIn(0.15f, 0.85f)).toArgb()
            }
            if (isBrushStyle && pts.size >= 2) {
                nativePath.rewind()
                nativePath.moveTo(mx(pts[0].x), my(pts[0].y))
                for (i in 1 until pts.lastIndex) {
                    val cx = mx(pts[i].x)
                    val cy = my(pts[i].y)
                    val midX = (cx + mx(pts[i + 1].x)) * 0.5f
                    val midY = (cy + my(pts[i + 1].y)) * 0.5f
                    nativePath.quadTo(cx, cy, midX, midY)
                }
                nativePath.lineTo(mx(pts.last().x), my(pts.last().y))
                haloPaint.color = color.copy(alpha = (color.alpha * 0.24f).coerceIn(0.05f, 0.3f)).toArgb()
                haloPaint.strokeWidth = scaledWidth * 1.45f
                nc.drawPath(nativePath, haloPaint)
            }

            if (widths.size == pts.size && pts.size >= 2 && !hasDash && penStyleId != PenStyle.BALLPOINT.id) {
                if (pts.size == 2) {
                    nativePaint.strokeWidth = (((widths[0] + widths[1]) * 0.5f) * widthMultiplier).coerceAtLeast(0.8f)
                    nc.drawLine(mx(pts[0].x), my(pts[0].y), mx(pts[1].x), my(pts[1].y), nativePaint)
                } else {
                    var prevMidX = mx(pts[0].x)
                    var prevMidY = my(pts[0].y)
                    for (i in 1 until pts.lastIndex) {
                        val curX = mx(pts[i].x)
                        val curY = my(pts[i].y)
                        val nextX = mx(pts[i + 1].x)
                        val nextY = my(pts[i + 1].y)
                        val midX = (curX + nextX) * 0.5f
                        val midY = (curY + nextY) * 0.5f
                        val segW = (((widths[i - 1] + widths[i] * 2f + widths[i + 1]) * 0.25f) * widthMultiplier).coerceAtLeast(0.8f)
                        nativePaint.strokeWidth = segW
                        nativePath.rewind()
                        nativePath.moveTo(prevMidX, prevMidY)
                        nativePath.quadTo(curX, curY, midX, midY)
                        nc.drawPath(nativePath, nativePaint)
                        prevMidX = midX
                        prevMidY = midY
                    }
                    nativePaint.strokeWidth = (widths.last() * widthMultiplier).coerceAtLeast(0.8f)
                    nc.drawLine(prevMidX, prevMidY, mx(pts.last().x), my(pts.last().y), nativePaint)
                }
            } else {
                nativePaint.strokeWidth = scaledWidth
                nativePath.rewind()
                nativePath.moveTo(mx(pts[0].x), my(pts[0].y))
                for (i in 1 until pts.lastIndex) {
                    val cx = mx(pts[i].x)
                    val cy = my(pts[i].y)
                    val midX = (cx + mx(pts[i + 1].x)) * 0.5f
                    val midY = (cy + my(pts[i + 1].y)) * 0.5f
                    nativePath.quadTo(cx, cy, midX, midY)
                }
                nativePath.lineTo(mx(pts.last().x), my(pts.last().y))
                nc.drawPath(nativePath, nativePaint)
            }
        }
    }
}

private fun DrawScope.drawZoomBoxGrid(
    gridMode: WhiteboardGridMode,
    paperColor: Color,
    viewfinder: WhiteboardModel.ZoomViewfinder,
    pageWidthPx: Float,
    pageHeightPx: Float
) {
    val dw = size.width
    val dh = size.height
    if (dw <= 1f || dh <= 1f) return
    val isLight = paperColor.luminance() > 0.5f
    val ink = if (isLight) Color(0xFF1E293B) else Color.White
    val vfW = viewfinder.width.coerceAtLeast(0.05f)
    val vfH = viewfinder.height.coerceAtLeast(0.05f)
    fun mapX(nx: Float): Float = ((nx - viewfinder.left) / vfW) * dw
    fun mapY(ny: Float): Float = ((ny - viewfinder.top) / vfH) * dh

    val refW = pageWidthPx.coerceAtLeast(dw)
    val refH = pageHeightPx.coerceAtLeast(dh)
    when (gridMode) {
        WhiteboardGridMode.NONE -> Unit
        WhiteboardGridMode.DOTS -> {
            val stepNx = (24.dp.toPx() / refW).coerceAtLeast(0.015f)
            val stepNy = (24.dp.toPx() / refH).coerceAtLeast(0.015f)
            val c = ink.copy(alpha = if (isLight) 0.25f else 0.16f)
            var gx = (kotlin.math.ceil(viewfinder.left / stepNx) * stepNx).coerceAtLeast(stepNx)
            while (gx < viewfinder.right) {
                var gy = (kotlin.math.ceil(viewfinder.top / stepNy) * stepNy).coerceAtLeast(stepNy)
                val sx = mapX(gx)
                while (gy < viewfinder.bottom) {
                    drawCircle(c, radius = 2.dp.toPx(), center = Offset(sx, mapY(gy)))
                    gy += stepNy
                }
                gx += stepNx
            }
        }
        WhiteboardGridMode.RULED, WhiteboardGridMode.CORNELL -> {
            val stepNy = (28.dp.toPx() / refH).coerceAtLeast(0.018f)
            val c = ink.copy(alpha = if (isLight) 0.22f else 0.14f)
            var gy = (kotlin.math.ceil(viewfinder.top / stepNy) * stepNy).coerceAtLeast(stepNy)
            while (gy < viewfinder.bottom) {
                val sy = mapY(gy)
                drawLine(c, Offset(0f, sy), Offset(dw, sy), strokeWidth = 1.2f)
                gy += stepNy
            }
        }
        WhiteboardGridMode.SQUARE, WhiteboardGridMode.ISOMETRIC -> {
            val stepNx = (24.dp.toPx() / refW).coerceAtLeast(0.015f)
            val stepNy = (24.dp.toPx() / refH).coerceAtLeast(0.015f)
            val c = ink.copy(alpha = if (isLight) 0.18f else 0.12f)
            var gx = (kotlin.math.ceil(viewfinder.left / stepNx) * stepNx).coerceAtLeast(stepNx)
            while (gx < viewfinder.right) {
                val sx = mapX(gx)
                drawLine(c, Offset(sx, 0f), Offset(sx, dh), strokeWidth = 1f)
                gx += stepNx
            }
            var gy = (kotlin.math.ceil(viewfinder.top / stepNy) * stepNy).coerceAtLeast(stepNy)
            while (gy < viewfinder.bottom) {
                val sy = mapY(gy)
                drawLine(c, Offset(0f, sy), Offset(dw, sy), strokeWidth = 1f)
                gy += stepNy
            }
        }
    }
}

@Composable
internal fun FullScreenNotebookDialog(
    uiState: RoomsUiState,
    wbState: DualWhiteboardState,
    onDismiss: () -> Unit,
    onSelectFolder: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onAddPage: () -> Unit,
    onSelectTool: (WhiteboardTool) -> Unit,
    onSelectColor: (Long) -> Unit,
    onCycleThickness: () -> Unit,
    onCycleGrid: () -> Unit,
    onCommitStroke: (List<NormalizedPoint>) -> Unit,
    onCommitStrokeWithWidths: (List<NormalizedPoint>, List<Float>, List<InkPoint>) -> Unit = { pts, _, _ -> onCommitStroke(pts) },
    onUpdateStroke: (SharedStroke) -> Unit = {},
    onUpdateStrokeGroup: (List<SharedStroke>) -> Unit = {},
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClear: () -> Unit,
    onZoomPan: (Float, Float, Float) -> Unit,
    onResetZoom: () -> Unit,
    onCommitText: (Float, Float, String) -> Unit,
    onCommitPhoto: (Float, Float, String) -> Unit,
    onEmitLaser: (Float, Float) -> Unit,
    onSnapShape: () -> Unit,
    onRecognizeInk: (Float, Float) -> Unit,
    onCommitCustomItem: (shape: String, points: List<NormalizedPoint>, text: String, colorArgb: Long?) -> Unit = { _, _, _, _ -> },
    onCommitMindMap: (hubTitle: String, branches: List<String>) -> Unit = { _, _ -> },
    onLaunchFlashcards: (RevisionDeck) -> Unit = {}
) {
    var dialogImmersiveFullscreen by rememberSaveable { mutableStateOf(false) }
    val vmOwner = LocalViewModelStoreOwner.current
    val dialogVm = remember(vmOwner) {
        vmOwner?.let { runCatching { ViewModelProvider(it)[RoomsViewModel::class.java] }.getOrNull() }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ProNotebookStudio(
            uiState = uiState,
            wbState = wbState,
            showCloseButton = true,
            isImmersiveFullscreen = dialogImmersiveFullscreen,
            onToggleImmersiveFullscreen = { dialogImmersiveFullscreen = it },
            onDismiss = onDismiss,
            onSelectFolder = onSelectFolder,
            onCreateFolder = onCreateFolder,
            onPrevPage = onPrevPage,
            onNextPage = onNextPage,
            onAddPage = onAddPage,
            onSelectTool = onSelectTool,
            onSelectColor = onSelectColor,
            onCycleThickness = onCycleThickness,
            onCycleGrid = onCycleGrid,
            onCommitStroke = onCommitStroke,
            onCommitStrokeWithWidths = onCommitStrokeWithWidths,
            onUpdateStroke = onUpdateStroke,
            onUpdateStrokeGroup = onUpdateStrokeGroup,
            onUndo = onUndo,
            onRedo = onRedo,
            onClear = onClear,
            onZoomPan = onZoomPan,
            onResetZoom = onResetZoom,
            onCommitText = onCommitText,
            onCommitPhoto = onCommitPhoto,
            onEmitLaser = onEmitLaser,
            onSnapShape = onSnapShape,
            onRecognizeInk = onRecognizeInk,
            onCommitCustomItem = onCommitCustomItem,
            onCommitMindMap = onCommitMindMap,
            onLaunchFlashcards = onLaunchFlashcards,
            onToggleZoomWindow = { dialogVm?.toggleZoomWindow() },
            onToggleZoomAutoAdvance = { dialogVm?.toggleZoomAutoAdvance() },
            onUpdateZoomViewfinder = { dialogVm?.updateZoomViewfinder(it) },
            onToggleRecallView = { dialogVm?.toggleRecallView() },
            onTogglePalmGuard = { dialogVm?.togglePalmGuard() },
            onSetGridMode = { dialogVm?.setWhiteboardGridMode(it) },
            onCommitSnappedStroke = { rawPts, rawWidths, shape, snappedPts ->
                if (dialogVm != null) {
                    dialogVm.commitSnappedStroke(rawPts, rawWidths, shape, snappedPts)
                } else {
                    onCommitStroke(rawPts)
                }
            },
            onJumpToPage = { dialogVm?.jumpToNotePage(it) },
            onDuplicatePage = { dialogVm?.duplicateNotePage(it) },
            onInsertPageAfter = { dialogVm?.insertNotePageAfter(it) },
            onDeletePage = { dialogVm?.deleteNotePage(it) },
            onFlagLassoMistake = { err, strokes -> dialogVm?.flagLassoSelectionAsMistake(err, strokes) },
            onOpenFolderInShelf = { dialogVm?.openFolderInShelf(it) },
            onOpenNotebookDeck = { dialogVm?.openNotebookDeck(it) },
            onNavigateBackInShelf = { dialogVm?.navigateBackInShelf() },
            onCreateCustomNotebook = { folder, title, accent, fmt, grid, smart ->
                dialogVm?.createCustomNotebook(folder, title, accent, fmt, grid, smart)
            },
            onUpdateNotebookPreferences = { dialogVm?.updateNotebookPreferences(it) },
            onSetPinnedFormula = { dialogVm?.setPinnedFormula(it) }
        )
    }
}

private fun DrawScope.renderStudioStroke(
    strokeId: String,
    pts: List<NormalizedPoint>,
    color: Color,
    width: Float,
    shape: String,
    isDashed: Boolean,
    text: String,
    imageUri: String,
    pointWidths: List<Float>,
    penStyleId: String,
    w: Float,
    h: Float,
    textMeasurer: TextMeasurer,
    textPaint: Paint,
    reusablePath: Path,
    densityScale: Float,
    photoBitmaps: Map<String, ImageBitmap?>,
    revealedItemIds: Map<String, Boolean>,
    recallViewEnabled: Boolean
) {
    if (shape == "text" && pts.isNotEmpty()) {
        val p = pts.first()
        val looksLikeFormula = text.contains("\\") || text.contains("$") || text.contains("^") || text.contains("_")
        val oldTextSize = textPaint.textSize
        val oldTextColor = textPaint.color
        try {
            textPaint.textSize = width.coerceIn(12f, 72f)
            textPaint.color = color.toArgb()
            if (looksLikeFormula) {
                val cleanLatex = text.trim().removePrefix("$$").removeSuffix("$$").removePrefix("$").removeSuffix("$")
                val node = FormulaParser.parse(cleanLatex)
                val fontSizePx = width.coerceIn(12f, 72f)
                val measured = FormulaRenderer.measure(node, textMeasurer, fontSizePx, densityScale)
                FormulaRenderer.draw(
                    drawScope = this,
                    node = node,
                    textMeasurer = textMeasurer,
                    x = p.x * w,
                    baselineY = p.y * h,
                    fontSizePx = fontSizePx,
                    color = color,
                    density = densityScale
                )
                if (measured.width < 1f) {
                    drawContext.canvas.nativeCanvas.drawText(text, p.x * w, p.y * h, textPaint)
                }
            } else {
                drawContext.canvas.nativeCanvas.drawText(text, p.x * w, p.y * h, textPaint)
            }
        } finally {
            textPaint.textSize = oldTextSize
            textPaint.color = oldTextColor
        }
        return
    }
    if (shape == "plot" && pts.isNotEmpty()) {
        val p0 = pts.first()
        val p1 = if (pts.size >= 2) pts.last() else NormalizedPoint(p0.x + 0.48f, p0.y + 0.34f)
        val rect = Rect(
            left = minOf(p0.x, p1.x) * w,
            top = minOf(p0.y, p1.y) * h,
            right = maxOf(p0.x, p1.x) * w,
            bottom = maxOf(p0.y, p1.y) * h
        )
        drawFunctionPlotToCanvas(
            drawScope = this,
            textMeasurer = textMeasurer,
            bounds = rect,
            expression = text.ifBlank { "sin(x)" },
            curveColor = color
        )
        return
    }
    if (shape == "cloze" && pts.isNotEmpty()) {
        val p0 = pts.first()
        val p1 = if (pts.size >= 2) pts.last() else NormalizedPoint(p0.x + 0.24f, p0.y + 0.08f)
        val left = minOf(p0.x, p1.x) * w
        val top = minOf(p0.y, p1.y) * h
        val rw = (kotlin.math.abs(p1.x - p0.x) * w).coerceAtLeast(96f)
        val rh = (kotlin.math.abs(p1.y - p0.y) * h).coerceAtLeast(36f)
        val isRevealed = revealedItemIds[strokeId] == true
        if (isRevealed) {
            drawRoundRect(
                color = Color(0x336366F1),
                topLeft = Offset(left, top),
                size = Size(rw, rh),
                cornerRadius = CornerRadius(12f, 12f)
            )
            drawRoundRect(
                color = IndigoBright.copy(alpha = 0.7f),
                topLeft = Offset(left, top),
                size = Size(rw, rh),
                cornerRadius = CornerRadius(12f, 12f),
                style = Stroke(width = 1.5f)
            )
            val revealLabel = text.ifBlank { "Tap to hide" }
            drawContext.canvas.nativeCanvas.drawText(revealLabel, left + 10f, top + rh * 0.62f, textPaint)
        } else {
            drawRoundRect(
                color = Color(0xF0151824),
                topLeft = Offset(left, top),
                size = Size(rw, rh),
                cornerRadius = CornerRadius(12f, 12f)
            )
            drawRoundRect(
                color = IndigoPrimary.copy(alpha = 0.85f),
                topLeft = Offset(left, top),
                size = Size(rw, rh),
                cornerRadius = CornerRadius(12f, 12f),
                style = Stroke(width = 2f)
            )
            val pillRes = textMeasurer.measure(
                text = "Reveal",
                style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold)
            )
            drawText(
                textLayoutResult = pillRes,
                color = IndigoBright,
                topLeft = Offset(
                    left + (rw - pillRes.size.width) / 2f,
                    top + (rh - pillRes.size.height) / 2f
                )
            )
        }
        return
    }
    if ((shape == "mindmap_hub" || shape == "mindmap_branch") && pts.isNotEmpty()) {
        val p = pts.first()
        val hidden = recallViewEnabled && shape == "mindmap_branch" && revealedItemIds[strokeId] != true
        val display = if (hidden) "Tap to recall" else text
        val pillRes = textMeasurer.measure(
            text = display,
            style = TextStyle(
                fontSize = if (shape == "mindmap_hub") 13.sp else 11.5.sp,
                fontWeight = if (shape == "mindmap_hub") FontWeight.Bold else FontWeight.SemiBold
            )
        )
        val padX = 14f
        val padY = 8f
        val bx = p.x * w - padX
        val by = p.y * h - pillRes.size.height - padY
        val bw = pillRes.size.width + padX * 2f
        val bh = pillRes.size.height + padY * 2f
        drawRoundRect(
            color = if (hidden) Color(0xEE181C28) else Color(0xCC111726),
            topLeft = Offset(bx, by),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(18f, 18f)
        )
        drawRoundRect(
            color = if (hidden) IndigoPrimary else color,
            topLeft = Offset(bx, by),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(18f, 18f),
            style = Stroke(width = if (shape == "mindmap_hub") 2.5f else 1.5f)
        )
        drawText(
            textLayoutResult = pillRes,
            color = if (hidden) IndigoBright else color,
            topLeft = Offset(bx + padX, by + padY)
        )
        return
    }
    if (shape == "photo" && pts.isNotEmpty()) {
        val p0 = pts.first()
        val rx = p0.x * w
        val ry = p0.y * h
        val bmp = photoBitmaps[imageUri]
        val targetW = if (pts.size >= 2) {
            (kotlin.math.abs(pts.last().x - p0.x) * w).coerceAtLeast(80f)
        } else {
            (w * 0.42f).coerceIn(140f, 400f)
        }
        val targetH = if (pts.size >= 2) {
            (kotlin.math.abs(pts.last().y - p0.y) * h).coerceAtLeast(60f)
        } else if (bmp != null) {
            val aspect = bmp.height.toFloat() / bmp.width.coerceAtLeast(1).toFloat()
            (targetW * aspect).coerceIn(90f, 360f)
        } else 88f
        if (bmp != null) {
            drawImage(
                image = bmp,
                dstOffset = IntOffset(rx.roundToInt(), ry.roundToInt()),
                dstSize = IntSize(targetW.roundToInt(), targetH.roundToInt())
            )
            drawRect(
                color = Color.White.copy(alpha = 0.25f),
                topLeft = Offset(rx, ry),
                size = Size(targetW, targetH),
                style = Stroke(1.5f)
            )
        } else {
            drawRoundRect(
                color = Color.White.copy(alpha = 0.14f),
                topLeft = Offset(rx, ry),
                size = Size(targetW, targetH),
                cornerRadius = CornerRadius(12f, 12f)
            )
            val label = imageUri.substringAfterLast('/').take(14).ifBlank { "Photo" }
            drawContext.canvas.nativeCanvas.drawText("🖼 $label", rx + 10f, ry + 50f, textPaint)
        }
        return
    }
    if (pts.size == 1) {
        val p = pts.first()
        drawCircle(color, width * 0.55f, Offset(p.x * w, p.y * h))
        return
    }
    if (pts.size > 1) {
        val dash = if (isDashed || shape == "dashed_line") {
            PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)
        } else null
        when (shape) {
            "line", "dashed_line", "arrow" -> {
                val p0 = Offset(pts.first().x * w, pts.first().y * h)
                val p1 = Offset(pts.last().x * w, pts.last().y * h)
                drawLine(color, p0, p1, strokeWidth = width, cap = StrokeCap.Round, pathEffect = dash)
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
                        drawLine(color, p1, Offset(x1, y1), strokeWidth = width, cap = StrokeCap.Round)
                        drawLine(color, p1, Offset(x2, y2), strokeWidth = width, cap = StrokeCap.Round)
                    }
                }
            }
            "rectangle" -> {
                val x0 = kotlin.math.min(pts.first().x, pts.last().x) * w
                val y0 = kotlin.math.min(pts.first().y, pts.last().y) * h
                val rw = kotlin.math.abs(pts.last().x - pts.first().x) * w
                val rh = kotlin.math.abs(pts.last().y - pts.first().y) * h
                drawRect(color, Offset(x0, y0), Size(rw, rh), style = Stroke(width, join = StrokeJoin.Round))
            }
            "circle", "ellipse" -> {
                val x0 = kotlin.math.min(pts.first().x, pts.last().x) * w
                val y0 = kotlin.math.min(pts.first().y, pts.last().y) * h
                val rw = kotlin.math.abs(pts.last().x - pts.first().x) * w
                val rh = kotlin.math.abs(pts.last().y - pts.first().y) * h
                drawOval(color, Offset(x0, y0), Size(rw, rh), style = Stroke(width))
            }
            "triangle" -> {
                val (a, b, c) = if (pts.size >= 3) {
                    Triple(pts[0], pts[1], pts[2])
                } else {
                    val left = minOf(pts.first().x, pts.last().x)
                    val right = maxOf(pts.first().x, pts.last().x)
                    val top = minOf(pts.first().y, pts.last().y)
                    val bottom = maxOf(pts.first().y, pts.last().y)
                    Triple(
                        NormalizedPoint((left + right) * 0.5f, top),
                        NormalizedPoint(left, bottom),
                        NormalizedPoint(right, bottom)
                    )
                }
                reusablePath.reset()
                reusablePath.moveTo(a.x * w, a.y * h)
                reusablePath.lineTo(b.x * w, b.y * h)
                reusablePath.lineTo(c.x * w, c.y * h)
                reusablePath.close()
                drawPath(reusablePath, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            else -> {
                val isBrushStyle = penStyleId == PenStyle.BRUSH.id && dash == null
                val isChiselStyle = penStyleId == PenStyle.CHISEL_CALLIGRAPHY.id
                val isPencilStyle = penStyleId == PenStyle.PENCIL.id
                val effectiveCap = if (isChiselStyle) StrokeCap.Square else StrokeCap.Round
                val effectiveJoin = if (isChiselStyle) StrokeJoin.Bevel else StrokeJoin.Round
                val effectiveColor = if (isPencilStyle) color.copy(alpha = (color.alpha * 0.78f).coerceIn(0.15f, 0.85f)) else color
                if (isBrushStyle && pts.size >= 2) {
                    reusablePath.reset()
                    reusablePath.moveTo(pts.first().x * w, pts.first().y * h)
                    for (i in 1 until pts.lastIndex) {
                        val cx = pts[i].x * w
                        val cy = pts[i].y * h
                        val midX = (cx + pts[i + 1].x * w) * 0.5f
                        val midY = (cy + pts[i + 1].y * h) * 0.5f
                        reusablePath.quadraticTo(cx, cy, midX, midY)
                    }
                    reusablePath.lineTo(pts.last().x * w, pts.last().y * h)
                    drawPath(
                        reusablePath,
                        effectiveColor.copy(alpha = (effectiveColor.alpha * 0.24f).coerceIn(0.05f, 0.3f)),
                        style = Stroke(width * 1.45f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                if (pointWidths.size == pts.size && pts.size >= 2 && dash == null && penStyleId != PenStyle.BALLPOINT.id) {
                    if (pts.size == 2) {
                        val segW = ((pointWidths[0] + pointWidths[1]) * 0.5f).coerceAtLeast(0.8f)
                        drawLine(
                            color = effectiveColor,
                            start = Offset(pts[0].x * w, pts[0].y * h),
                            end = Offset(pts[1].x * w, pts[1].y * h),
                            strokeWidth = segW,
                            cap = effectiveCap
                        )
                    } else {
                        var prevMidX = pts[0].x * w
                        var prevMidY = pts[0].y * h
                        for (i in 1 until pts.lastIndex) {
                            val curX = pts[i].x * w
                            val curY = pts[i].y * h
                            val nextX = pts[i + 1].x * w
                            val nextY = pts[i + 1].y * h
                            val midX = (curX + nextX) * 0.5f
                            val midY = (curY + nextY) * 0.5f
                            val segW = ((pointWidths[i - 1] + pointWidths[i] * 2f + pointWidths[i + 1]) * 0.25f).coerceAtLeast(0.8f)
                            reusablePath.reset()
                            reusablePath.moveTo(prevMidX, prevMidY)
                            reusablePath.quadraticTo(curX, curY, midX, midY)
                            drawPath(
                                reusablePath,
                                effectiveColor,
                                style = Stroke(segW, cap = effectiveCap, join = effectiveJoin)
                            )
                            prevMidX = midX
                            prevMidY = midY
                        }
                        val lastW = pointWidths.last().coerceAtLeast(0.8f)
                        drawLine(
                            color = effectiveColor,
                            start = Offset(prevMidX, prevMidY),
                            end = Offset(pts.last().x * w, pts.last().y * h),
                            strokeWidth = lastW,
                            cap = effectiveCap
                        )
                    }
                } else {
                    reusablePath.reset()
                    reusablePath.moveTo(pts.first().x * w, pts.first().y * h)
                    for (i in 1 until pts.lastIndex) {
                        val cx = pts[i].x * w
                        val cy = pts[i].y * h
                        val midX = (cx + pts[i + 1].x * w) * 0.5f
                        val midY = (cy + pts[i + 1].y * h) * 0.5f
                        reusablePath.quadraticTo(cx, cy, midX, midY)
                    }
                    reusablePath.lineTo(pts.last().x * w, pts.last().y * h)
                    drawPath(reusablePath, effectiveColor, style = Stroke(width, cap = effectiveCap, join = effectiveJoin, pathEffect = dash))
                }
            }
        }
    }
}

@Composable
private fun InfiniteCanvasMinimap(
    strokes: List<SharedStroke>,
    zoomScale: Float,
    panOffsetX: Float,
    panOffsetY: Float,
    canvasSize: IntSize,
    onFitView: () -> Unit,
    onResetView: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val cw = canvasSize.width.coerceAtLeast(1).toFloat()
    val ch = canvasSize.height.coerceAtLeast(1).toFloat()
    val z = zoomScale.coerceAtLeast(0.25f)
    val vpLeft = 0.5f - (0.5f + panOffsetX / cw) / z
    val vpTop = 0.5f - (0.5f + panOffsetY / ch) / z
    val vpRight = vpLeft + (1f / z)
    val vpBottom = vpTop + (1f / z)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xD90E1320))
            .border(1.dp, palette.border.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val minimapBounds = remember(strokes) {
            var wMinX = 0f
            var wMinY = 0f
            var wMaxX = 1f
            var wMaxY = 1f
            for (s in strokes) {
                val b = WhiteboardModel.computeStrokeBounds(s) ?: continue
                if (b.minX < wMinX) wMinX = b.minX
                if (b.minY < wMinY) wMinY = b.minY
                if (b.maxX > wMaxX) wMaxX = b.maxX
                if (b.maxY > wMaxY) wMaxY = b.maxY
            }
            floatArrayOf(wMinX, wMinY, wMaxX, wMaxY)
        }
        val minimapReusablePath = remember { Path() }
        val minimapDensity = LocalDensity.current
        val minimapLayoutDir = LocalLayoutDirection.current
        val minimapDrawScope = remember { CanvasDrawScope() }
        val cachedMinimapInk = remember(strokes, minimapBounds, vpLeft, vpTop, vpRight, vpBottom) {
            val worldMinX = minOf(minimapBounds[0], vpLeft)
            val worldMinY = minOf(minimapBounds[1], vpTop)
            val worldMaxX = maxOf(minimapBounds[2], vpRight)
            val worldMaxY = maxOf(minimapBounds[3], vpBottom)
            val spanX = (worldMaxX - worldMinX).coerceAtLeast(0.5f)
            val spanY = (worldMaxY - worldMinY).coerceAtLeast(0.5f)
            val wPx = with(minimapDensity) { 96.dp.toPx() }.roundToInt().coerceAtLeast(1)
            val hPx = with(minimapDensity) { 62.dp.toPx() }.roundToInt().coerceAtLeast(1)
            val bmp = ImageBitmap(wPx, hPx)
            minimapDrawScope.draw(
                density = minimapDensity,
                layoutDirection = minimapLayoutDir,
                canvas = androidx.compose.ui.graphics.Canvas(bmp),
                size = Size(wPx.toFloat(), hPx.toFloat())
            ) {
                fun mapX(nx: Float): Float = ((nx - worldMinX) / spanX) * size.width
                fun mapY(ny: Float): Float = ((ny - worldMinY) / spanY) * size.height
                for (s in strokes) {
                    val pts = s.points
                    if (pts.isEmpty()) continue
                    minimapReusablePath.reset()
                    minimapReusablePath.moveTo(mapX(pts.first().x), mapY(pts.first().y))
                    val stride = (pts.size / 64).coerceAtLeast(1)
                    var i = stride
                    while (i < pts.size) {
                        minimapReusablePath.lineTo(mapX(pts[i].x), mapY(pts[i].y))
                        i += stride
                    }
                    if (pts.size > 1 && (pts.size - 1) % stride != 0) {
                        minimapReusablePath.lineTo(mapX(pts.last().x), mapY(pts.last().y))
                    }
                    drawPath(
                        path = minimapReusablePath,
                        color = Color(s.colorArgb).copy(alpha = 0.82f),
                        style = Stroke(width = 1.15f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
            Triple(bmp, floatArrayOf(worldMinX, worldMinY, spanX, spanY), Unit)
        }
        Canvas(
            modifier = Modifier
                .size(width = 96.dp, height = 62.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF070A12))
        ) {
            drawImage(cachedMinimapInk.first)
            val worldMinX = cachedMinimapInk.second[0]
            val worldMinY = cachedMinimapInk.second[1]
            val spanX = cachedMinimapInk.second[2]
            val spanY = cachedMinimapInk.second[3]
            fun mapX(nx: Float): Float = ((nx - worldMinX) / spanX) * size.width
            fun mapY(ny: Float): Float = ((ny - worldMinY) / spanY) * size.height
            val vx = mapX(vpLeft)
            val vy = mapY(vpTop)
            val vw = (mapX(vpRight) - vx).coerceAtLeast(6f)
            val vh = (mapY(vpBottom) - vy).coerceAtLeast(6f)
            drawRect(
                color = palette.primaryBright.copy(alpha = 0.16f),
                topLeft = Offset(vx, vy),
                size = Size(vw, vh)
            )
            drawRect(
                color = palette.primaryBright,
                topLeft = Offset(vx, vy),
                size = Size(vw, vh),
                style = Stroke(width = 1.6f)
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(IndigoDim.copy(alpha = 0.75f))
                    .clickable(onClick = onFitView)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "Fit View",
                    style = MaterialTheme.typography.labelSmall,
                    color = IndigoBright,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(SlateElevated)
                    .clickable(onClick = onResetView)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "Reset",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

private data class EquationAnswerSuggestion(
    val answer: String,
    val anchor: NormalizedPoint,
    val colorArgb: Long
)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun ProNotebookStudio(
    uiState: RoomsUiState,
    wbState: DualWhiteboardState,
    showCloseButton: Boolean = false,
    onDismiss: () -> Unit = {},
    onSelectFolder: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onAddPage: () -> Unit,
    onSelectTool: (WhiteboardTool) -> Unit,
    onSelectColor: (Long) -> Unit,
    onCycleThickness: () -> Unit,
    onCycleGrid: () -> Unit,
    onCommitStroke: (List<NormalizedPoint>) -> Unit,
    onCommitStrokeWithWidths: (List<NormalizedPoint>, List<Float>, List<InkPoint>) -> Unit = { pts, _, _ -> onCommitStroke(pts) },
    onUpdateStroke: (SharedStroke) -> Unit = {},
    onUpdateStrokeGroup: (List<SharedStroke>) -> Unit = {},
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClear: () -> Unit,
    onZoomPan: (Float, Float, Float) -> Unit,
    onResetZoom: () -> Unit,
    onCommitText: (Float, Float, String) -> Unit,
    onCommitPhoto: (Float, Float, String) -> Unit,
    onEmitLaser: (Float, Float) -> Unit,
    onSnapShape: () -> Unit,
    onRecognizeInk: (Float, Float) -> Unit,
    onCommitCustomItem: (shape: String, points: List<NormalizedPoint>, text: String, colorArgb: Long?) -> Unit = { _, _, _, _ -> },
    onCommitMindMap: (hubTitle: String, branches: List<String>) -> Unit = { _, _ -> },
    onLaunchFlashcards: (RevisionDeck) -> Unit = {},
    onToggleZoomWindow: () -> Unit = {},
    onToggleZoomAutoAdvance: () -> Unit = {},
    onUpdateZoomViewfinder: (WhiteboardModel.ZoomViewfinder) -> Unit = {},
    onToggleRecallView: () -> Unit = {},
    onTogglePalmGuard: () -> Unit = {},
    onSetGridMode: (WhiteboardGridMode) -> Unit = {},
    onCommitSnappedStroke: (List<NormalizedPoint>, List<Float>, String, List<NormalizedPoint>) -> Unit = { pts, _, _, _ -> onCommitStroke(pts) },
    onJumpToPage: (Int) -> Unit = {},
    onDuplicatePage: (Int) -> Unit = {},
    onInsertPageAfter: (Int) -> Unit = {},
    onDeletePage: (Int) -> Unit = {},
    onFlagLassoMistake: (MistakeErrorClass, List<SharedStroke>) -> Unit = { _, _ -> },
    onOpenFolderInShelf: (String) -> Unit = {},
    onOpenNotebookDeck: (NoteDeck) -> Unit = {},
    onNavigateBackInShelf: () -> Unit = {},
    onCreateCustomNotebook: (String, String, Long, NotebookCanvasFormat, WhiteboardGridMode, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onUpdateNotebookPreferences: (NotebookUserPreferences) -> Unit = {},
    onSetPinnedFormula: (String?) -> Unit = {},
    isImmersiveFullscreen: Boolean = false,
    onToggleImmersiveFullscreen: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val config = LocalConfiguration.current
    val showTabletOnlyTools = windowWidthTier(config.screenWidthDp) == WindowWidthTier.STUDY_DECK_720
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE ||
        windowWidthTier(config.screenWidthDp) == WindowWidthTier.STUDY_DECK_720
    val isInfiniteBoard = uiState.activeDeck?.isInfiniteCanvas == true
    val minZoom = if (isInfiniteBoard) 0.25f else 0.5f
    val maxZoom = if (isInfiniteBoard) 5.0f else 4.0f
    val viewModelStoreOwner = LocalViewModelStoreOwner.current
    val attachedVm = remember(viewModelStoreOwner) {
        viewModelStoreOwner?.let {
            runCatching { ViewModelProvider(it)[RoomsViewModel::class.java] }.getOrNull()
        }
    }
    var showCreateNotebookDialog by remember { mutableStateOf(false) }
    var localNotebookSettingsDialog by remember { mutableStateOf(false) }
    val showNotebookSettingsDialog = localNotebookSettingsDialog || uiState.isNotebookSettingsOpen
    val setNotebookSettingsVisible: (Boolean) -> Unit = { open ->
        localNotebookSettingsDialog = open
        attachedVm?.setNotebookSettingsOpen(open)
    }
    var toolsMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var landscapeToolsMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var shapesMenuExpanded by remember { mutableStateOf(false) }
    var penStyleMenuExpanded by remember { mutableStateOf(false) }
    var eraserModeMenuExpanded by remember { mutableStateOf(false) }
    var showSizeSliderPopover by remember { mutableStateOf(false) }
    var showCustomColorDialog by remember { mutableStateOf(false) }
    var showPaperGridDialog by remember { mutableStateOf(false) }
    var showEditPinnedFormulaDialog by remember { mutableStateOf(false) }
    var annotationsDrawerCategory by remember { mutableStateOf<String?>(null) }
    var showRoughSheetDrawer by remember { mutableStateOf(false) }
    var formulaStripExpanded by remember { mutableStateOf(false) }
    val roughSheetStrokes = remember { mutableStateListOf<Pair<List<NormalizedPoint>, Long>>() }
    val roughSheetActivePts = remember { mutableStateListOf<NormalizedPoint>() }
    var roughSheetColor by remember { mutableLongStateOf(wbState.selectedColorArgb) }
    var equationSuggestion by remember(uiState.activeDeck?.id) { mutableStateOf<EquationAnswerSuggestion?>(null) }
    var lastEquationCandidateId by remember(uiState.activeDeck?.id) { mutableStateOf(wbState.personalStrokes.lastOrNull()?.id) }
    val latestEquationStrokeId by rememberUpdatedState(wbState.personalStrokes.lastOrNull()?.id)
    val latestAutoSolveEnabled by rememberUpdatedState(uiState.notebookPreferences.autoSolveMathEnabled)
    val zoomWindowEnabled = wbState.zoomWindowEnabled
    val zoomWindowMinimized = wbState.zoomWindowMinimized
    val zoomDockScale = wbState.zoomDockScale
    val zoomAutoAdvance = wbState.zoomAutoAdvance
    val zoomViewfinder = wbState.zoomViewfinder
    val recallViewEnabled = wbState.recallViewEnabled
    val palmGuardEnabled = wbState.palmGuardEnabled
    val paperBgColor = resolvePaperColor(wbState.paperBackgroundArgb, palette.bg)
    val isLightPaper = paperBgColor.luminance() > 0.5f
    val inkCrossFadeProgress = remember(uiState.inkCrossFade?.createdTextId) { Animatable(0f) }
    LaunchedEffect(uiState.inkCrossFade?.createdTextId) {
        if (uiState.inkCrossFade != null) {
            inkCrossFadeProgress.snapTo(0f)
            inkCrossFadeProgress.animateTo(1f, animationSpec = tween(durationMillis = 380))
        }
    }
    var eraserCursorNorm by remember { mutableStateOf<NormalizedPoint?>(null) }
    var zoomDockSize by remember { mutableStateOf(IntSize(1, 1)) }
    val dockPointsBuffer = remember { ArrayList<NormalizedPoint>(256) }
    val dockWidthsBuffer = remember { ArrayList<Float>(256) }
    var dockStrokeTick by remember { mutableIntStateOf(0) }
    var lassoSelectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showLassoMistakePicker by remember { mutableStateOf(false) }
    var gridSnapEnabled by rememberSaveable { mutableStateOf(false) }
    var showTabStrip by rememberSaveable { mutableStateOf(true) }
    var showTabPickerMenu by remember { mutableStateOf(false) }
    val openNotebookTabs = remember { mutableStateListOf<NoteDeck>() }
    var allSavedDecks by remember { mutableStateOf<List<NoteDeck>>(emptyList()) }
    var holdSnapPreview by remember { mutableStateOf<Pair<String, List<NormalizedPoint>>?>(null) }
    var holdSnapJob by remember { mutableStateOf<Job?>(null) }
    var viewportSettled by remember { mutableStateOf(true) }
    var viewportBakeGeneration by remember { mutableIntStateOf(0) }
    var gestureToastText by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(gestureToastText) {
        if (gestureToastText != null) {
            delay(1300L)
            gestureToastText = null
        }
    }
    var showPageGridDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var showTextDialog by remember { mutableStateOf(false) }
    var pendingTextInput by remember { mutableStateOf("") }
    var pendingTextNorm by remember { mutableStateOf(NormalizedPoint(0.15f, 0.2f)) }
    var showPlotterDialog by remember { mutableStateOf(false) }
    var showMindMapDialog by remember { mutableStateOf(false) }
    var mindMapHubInput by remember { mutableStateOf("") }
    var mindMapBranchesInput by remember { mutableStateOf("") }
    val revealedItemIds = remember { mutableStateMapOf<String, Boolean>() }
    var lectureCaptureRunning by remember { mutableStateOf(false) }
    var lectureElapsedSec by remember { mutableIntStateOf(0) }
    LaunchedEffect(lectureCaptureRunning) {
        while (lectureCaptureRunning) {
            delay(1000L)
            lectureElapsedSec++
        }
    }
    var pendingPdfUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var pendingPdfPageCount by remember { mutableIntStateOf(0) }
    var selectedPdfPageInput by remember { mutableStateOf("1") }
    var isExportingPdf by remember { mutableStateOf(false) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    LaunchedEffect(isInfiniteBoard, canvasSize, wbState.zoomScale, wbState.panOffsetX, wbState.panOffsetY, wbState.personalStrokes) {
        if (!isInfiniteBoard) {
            viewportSettled = true
            return@LaunchedEffect
        }
        viewportSettled = false
        delay(140L)
        viewportBakeGeneration++
        viewportSettled = true
    }
    val livePointsBuffer = remember { ArrayList<NormalizedPoint>(512) }
    val liveWidthsBuffer = remember { ArrayList<Float>(512) }
    val liveRawInkPointsBuffer = remember { ArrayList<InkPoint>(512) }
    var liveStrokeTick by remember { mutableIntStateOf(0) }
    var isCanvasDrawing by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    var rulerState by remember {
        mutableStateOf(
            WhiteboardModel.CanvasRulerState(
                halfThicknessPx = with(density) { 23.dp.toPx() }
            )
        )
    }
    var showFullscreenMinimap by rememberSaveable(uiState.activeDeck?.id, isInfiniteBoard) {
        mutableStateOf(isInfiniteBoard)
    }
    var selectedStrokeId by remember { mutableStateOf<String?>(null) }
    var activeSingleDragId by remember { mutableStateOf<String?>(null) }
    var activeHandlePreview by remember { mutableStateOf<SharedStroke?>(null) }
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapScreenPos by remember { mutableStateOf(Offset.Zero) }
    val context = LocalContext.current
    val ioScope = rememberCoroutineScope()
    val photoBitmaps = remember { mutableStateMapOf<String, ImageBitmap?>() }
    val paletteColors = if (isLightPaper) {
        WhiteboardModel.lightPaperInkPalette
    } else {
        WhiteboardModel.darkPaperInkPalette
    }
    LaunchedEffect(isLightPaper) {
        val calibrated = WhiteboardModel.calibrateInkColorForPaper(wbState.selectedColorArgb, isLightPaper)
        if (calibrated != wbState.selectedColorArgb) {
            onSelectColor(calibrated)
        }
    }
    LaunchedEffect(uiState.notesShelfLevel, uiState.activeDeck?.id, uiState.decks.size, uiState.folders) {
        val loaded = withContext(Dispatchers.IO) { loadSavedNotebooksIndex(context) }
        allSavedDecks = loaded
        if (openNotebookTabs.isEmpty() && loaded.isNotEmpty()) {
            val active = uiState.activeDeck
            if (active != null) openNotebookTabs.add(active)
            loaded.filter { it.id != active?.id }.take(3).forEach { deckItem ->
                openNotebookTabs.add(deckItem)
            }
        }
    }
    LaunchedEffect(uiState.activeDeck) {
        val cur = uiState.activeDeck ?: return@LaunchedEffect
        val existingIdx = openNotebookTabs.indexOfFirst { it.id == cur.id }
        if (existingIdx >= 0) {
            openNotebookTabs[existingIdx] = cur
        } else {
            openNotebookTabs.add(0, cur)
            if (openNotebookTabs.size > 8) {
                openNotebookTabs.removeAt(openNotebookTabs.lastIndex)
            }
        }
    }
    LaunchedEffect(uiState.activeDeck?.id, uiState.activeDeck?.safePageIndex) {
        lassoSelectedIds = emptySet()
        showLassoMistakePicker = false
        activeSingleDragId = null
        activeHandlePreview = null
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            ioScope.launch {
                val cachedPath = withContext(Dispatchers.IO) {
                    NotesStorage.cachePhotoAttachment(context, uri)
                } ?: uri.toString()
                onCommitPhoto(0.15f, 0.2f, cachedPath)
            }
        }
    }
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            ioScope.launch {
                val count = withContext(Dispatchers.IO) {
                    NotesStorage.getPdfPageCount(context, uri)
                }
                if (count <= 0) {
                    Toast.makeText(context, "Unable to read PDF pages", Toast.LENGTH_SHORT).show()
                } else if (count == 1) {
                    val imgPath = withContext(Dispatchers.IO) {
                        NotesStorage.importPdfPageAsMedia(context, uri, 0)
                    }
                    if (imgPath != null) {
                        onCommitPhoto(0.05f, 0.05f, imgPath)
                        Toast.makeText(context, "Imported DPP page 1", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Failed to render PDF page", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    pendingPdfUri = uri
                    pendingPdfPageCount = count
                    selectedPdfPageInput = "1"
                }
            }
        }
    }
    val exportAndSharePdf: () -> Unit = {
        if (!isExportingPdf) {
            isExportingPdf = true
            ioScope.launch {
                val baseDeck = uiState.activeDeck ?: NoteDeck(
                    folderName = uiState.selectedFolder,
                    title = "${uiState.selectedFolder} Notes",
                    pages = listOf(NotePage(strokes = wbState.personalStrokes))
                )
                val pdfFile = withContext(Dispatchers.IO) {
                    NotesStorage.exportDeckToPdf(context, baseDeck)
                }
                isExportingPdf = false
                if (pdfFile != null) {
                    NotesStorage.sharePdfFile(context, pdfFile, baseDeck.title)
                } else {
                    Toast.makeText(context, "Unable to export PDF", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    LaunchedEffect(wbState.personalStrokes) {
        val lastSelectable = wbState.personalStrokes.lastOrNull { WhiteboardModel.isSelectableShapeOrItem(it) }
        if (wbState.personalStrokes.none { it.id == selectedStrokeId }) {
            selectedStrokeId = lastSelectable?.id
        } else if (lastSelectable != null && wbState.personalStrokes.lastOrNull()?.id == lastSelectable.id) {
            selectedStrokeId = lastSelectable.id
        }
        val uris = wbState.personalStrokes.asSequence()
            .filter { it.shape == "photo" && it.imageUri.isNotBlank() }
            .map { it.imageUri }
            .distinct()
            .filter { !photoBitmaps.containsKey(it) }
            .toList()
        if (uris.isNotEmpty()) {
            uris.forEach { uriStr ->
                val bmp = withContext(Dispatchers.IO) {
                    NotesStorage.loadDownsampledImageBitmap(context, uriStr, maxDimensionPx = 720)
                }
                photoBitmaps[uriStr] = bmp
            }
        }
    }

    val latestPersonalStrokeCount by rememberUpdatedState(wbState.personalStrokes.size)
    LaunchedEffect(
        uiState.notebookPreferences.autoSolveMathEnabled,
        wbState.personalStrokes.lastOrNull()?.id,
        wbState.personalStrokes.size,
        canvasSize
    ) {
        if (!uiState.notebookPreferences.autoSolveMathEnabled) {
            equationSuggestion = null
            return@LaunchedEffect
        }
        val newest = wbState.personalStrokes.lastOrNull() ?: return@LaunchedEffect
        if (newest.id == lastEquationCandidateId) return@LaunchedEffect
        lastEquationCandidateId = newest.id
        equationSuggestion = null
        if (newest.shape != "freehand") return@LaunchedEffect
        val expectedStrokeId = newest.id
        val expectedStrokeCount = wbState.personalStrokes.size
        val newestBounds = WhiteboardModel.computeStrokeBounds(newest) ?: return@LaunchedEffect
        val newestWidth = newestBounds.maxX - newestBounds.minX
        val newestHeight = (newestBounds.maxY - newestBounds.minY).coerceAtLeast(0.003f)
        // Only inspect a new, horizontal terminal mark; this avoids running recognition for ordinary pen-ups.
        if (newestWidth < newestHeight * 1.15f) return@LaunchedEffect
        val centerY = (newestBounds.minY + newestBounds.maxY) * 0.5f
        val candidates = wbState.personalStrokes.takeLast(18).filter { stroke ->
            if (stroke.shape != "freehand" || stroke.isEraser) return@filter false
            val b = WhiteboardModel.computeStrokeBounds(stroke) ?: return@filter false
            kotlin.math.abs((b.minY + b.maxY) * 0.5f - centerY) <= 0.12f && b.maxX >= newestBounds.minX - 0.78f
        }
        if (candidates.size < 2) return@LaunchedEffect
        delay(180L)
        DigitalInkAndShapeHelper.recognizeInkWithMetadata(
            strokes = candidates,
            canvasWidthPx = canvasSize.width.toFloat(),
            canvasHeightPx = canvasSize.height.toFloat(),
            onStatus = {},
            onRecognized = { recognized, _, bounds ->
                val expression = recognized.trim()
                if (expression.endsWith("=") || expression.endsWith("=?")) {
                    val result = WhiteboardModel.solveMathExpression(expression)
                    if (result != null &&
                        latestAutoSolveEnabled &&
                        latestEquationStrokeId == expectedStrokeId &&
                        latestPersonalStrokeCount == expectedStrokeCount
                    ) {
                        val sourceColor = candidates.lastOrNull()?.colorArgb ?: wbState.selectedColorArgb
                        equationSuggestion = EquationAnswerSuggestion(
                            answer = result.answer,
                            anchor = NormalizedPoint((bounds.right + 0.018f).coerceAtMost(0.96f), ((bounds.top + bounds.bottom) * 0.5f).coerceIn(0.04f, 0.96f)),
                            colorArgb = sourceColor
                        )
                    }
                }
            }
        )
    }

    val latestZoom by rememberUpdatedState(wbState.zoomScale)
    val latestPanX by rememberUpdatedState(wbState.panOffsetX)
    val latestPanY by rememberUpdatedState(wbState.panOffsetY)
    val latestTool by rememberUpdatedState(wbState.tool)
    val latestStrokes by rememberUpdatedState(wbState.personalStrokes)
    val latestSelectedId by rememberUpdatedState(selectedStrokeId)
    val latestThickness by rememberUpdatedState(wbState.strokeThickness)
    val latestZoomWindowEnabled by rememberUpdatedState(zoomWindowEnabled)
    val latestViewfinder by rememberUpdatedState(zoomViewfinder)
    val latestLassoIds by rememberUpdatedState(lassoSelectedIds)
    val latestPalmGuard by rememberUpdatedState(palmGuardEnabled)
    val latestRecallView by rememberUpdatedState(recallViewEnabled)
    val latestPenStyle by rememberUpdatedState(wbState.penStyle)
    val latestEraserMode by rememberUpdatedState(wbState.eraserMode)
    val latestPrefs by rememberUpdatedState(uiState.notebookPreferences)
    val latestRulerState by rememberUpdatedState(rulerState)
    val latestGridMode by rememberUpdatedState(wbState.gridMode)
    val latestGridSnap by rememberUpdatedState(gridSnapEnabled)
    val latestIsInfiniteBoard by rememberUpdatedState(isInfiniteBoard)
    val latestSmartRefine by rememberUpdatedState(
        uiState.activeDeck?.smartInkRefinement ?: uiState.notebookPreferences.smartInkRefinement
    )
    val textMeasurer = rememberTextMeasurer()
    val spatialGrid = remember(wbState.personalStrokes) {
        WhiteboardModel.StrokeSpatialGrid(wbState.personalStrokes)
    }
    val reusablePath = remember { Path() }
    val liveNativePath = remember { android.graphics.Path() }
    val liveNativePaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeCap = android.graphics.Paint.Cap.ROUND
            strokeJoin = android.graphics.Paint.Join.ROUND
        }
    }
    val liveHaloPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeCap = android.graphics.Paint.Cap.ROUND
            strokeJoin = android.graphics.Paint.Join.ROUND
        }
    }
    val liveLassoDashEffect = remember { android.graphics.DashPathEffect(floatArrayOf(10f, 8f), 0f) }
    val liveStrokeDashEffect = remember { android.graphics.DashPathEffect(floatArrayOf(18f, 12f), 0f) }
    val defaultInkTextColor = if (isLightPaper) Color(0xFF111827) else palette.textPrimary
    val textPaint = remember(defaultInkTextColor) {
        Paint().apply {
            isAntiAlias = true
            color = defaultInkTextColor.toArgb()
            textSize = 36f
        }
    }
    val selectionDash = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }

    val lassoSelectedStrokes = remember(wbState.personalStrokes, lassoSelectedIds) {
        if (lassoSelectedIds.isEmpty()) emptyList()
        else wbState.personalStrokes.filter { it.id in lassoSelectedIds }
    }
    val lassoAnchorBounds = remember(lassoSelectedStrokes) {
        if (lassoSelectedStrokes.isEmpty()) null else WhiteboardModel.unionBounds(lassoSelectedStrokes)
    }
    var lassoLiveLeft by remember(lassoSelectedStrokes) { mutableFloatStateOf(lassoAnchorBounds?.left ?: 0f) }
    var lassoLiveTop by remember(lassoSelectedStrokes) { mutableFloatStateOf(lassoAnchorBounds?.top ?: 0f) }
    var lassoLiveRight by remember(lassoSelectedStrokes) { mutableFloatStateOf(lassoAnchorBounds?.right ?: 0f) }
    var lassoLiveBottom by remember(lassoSelectedStrokes) { mutableFloatStateOf(lassoAnchorBounds?.bottom ?: 0f) }
    var lassoHasPendingTransform by remember(lassoSelectedStrokes) { mutableStateOf(false) }
    var lassoPreviewColorArgb by remember(lassoSelectedIds) { mutableStateOf<Long?>(null) }
    var lassoOverlayTick by remember { mutableIntStateOf(0) }

    val latestLassoStrokes by rememberUpdatedState(lassoSelectedStrokes)
    val latestLassoAnchorBounds by rememberUpdatedState(lassoAnchorBounds)
    val latestLassoPreviewColor by rememberUpdatedState(lassoPreviewColorArgb)

    val commitLassoOverlayToModel: (Boolean) -> Unit = { commitColorAndTransform ->
        val strokes = latestLassoStrokes
        val anchor = latestLassoAnchorBounds
        val previewColor = latestLassoPreviewColor
        if (commitColorAndTransform && strokes.isNotEmpty() && (lassoHasPendingTransform || previewColor != null)) {
            val targetBounds = WhiteboardModel.NormalizedBounds(
                left = lassoLiveLeft,
                top = lassoLiveTop,
                right = lassoLiveRight,
                bottom = lassoLiveBottom
            )
            val committed = strokes.map { s ->
                val nextColor = previewColor ?: s.colorArgb
                if (lassoHasPendingTransform && anchor != null) {
                    val oldW = (anchor.right - anchor.left).coerceAtLeast(0.001f)
                    val oldH = (anchor.bottom - anchor.top).coerceAtLeast(0.001f)
                    val newW = targetBounds.right - targetBounds.left
                    val newH = targetBounds.bottom - targetBounds.top
                    s.copy(
                        colorArgb = nextColor,
                        points = s.points.map { p ->
                            val nx = targetBounds.left + ((p.x - anchor.left) / oldW) * newW
                            val ny = targetBounds.top + ((p.y - anchor.top) / oldH) * newH
                            if (latestIsInfiniteBoard) NormalizedPoint(nx, ny)
                            else NormalizedPoint(nx.coerceIn(0f, 1f), ny.coerceIn(0f, 1f))
                        },
                        rawPoints = s.rawPoints.map { p ->
                            val nx = targetBounds.left + ((p.x - anchor.left) / oldW) * newW
                            val ny = targetBounds.top + ((p.y - anchor.top) / oldH) * newH
                            p.copy(
                                x = if (latestIsInfiniteBoard) nx else nx.coerceIn(0f, 1f),
                                y = if (latestIsInfiniteBoard) ny else ny.coerceIn(0f, 1f)
                            )
                        }
                    )
                } else {
                    s.copy(colorArgb = nextColor)
                }
            }
            onUpdateStrokeGroup(committed)
            lassoHasPendingTransform = false
            lassoPreviewColorArgb = null
        }
    }

    val handleStudioUndo: () -> Unit = {
        if (lassoPreviewColorArgb != null) {
            lassoPreviewColorArgb = null
            lassoOverlayTick++
        } else {
            lassoSelectedIds = emptySet()
            showLassoMistakePicker = false
            onUndo()
        }
    }
    val handleStudioRedo: () -> Unit = {
        commitLassoOverlayToModel(true)
        lassoSelectedIds = emptySet()
        showLassoMistakePicker = false
        onRedo()
    }
    val switchToNotebookTab: (NoteDeck) -> Unit = { targetDeck ->
        commitLassoOverlayToModel(true)
        lassoSelectedIds = emptySet()
        showLassoMistakePicker = false
        selectedStrokeId = null
        activeSingleDragId = null
        activeHandlePreview = null
        val currentDeck = uiState.activeDeck
        if (currentDeck == null || currentDeck.id != targetDeck.id) {
            attachedVm?.flushAndOpenNotebookDeck(targetDeck) ?: onOpenNotebookDeck(targetDeck)
        }
    }

    val canvasComposable: @Composable (Modifier) -> Unit = { boxMod ->
        Box(
            modifier = boxMod
                .clip(RoundedCornerShape(16.dp))
                .background(paperBgColor)
                .border(1.dp, palette.border.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .ergonomicFocusAndHoverRing(RoundedCornerShape(16.dp))
                .onKeyEvent { keyEvent ->
                    if (keyEvent.type != KeyEventType.KeyDown) return@onKeyEvent false
                    when {
                        keyEvent.isCtrlPressed && keyEvent.key == Key.Z && keyEvent.isShiftPressed -> {
                            handleStudioRedo(); true
                        }
                        keyEvent.isCtrlPressed && keyEvent.key == Key.Z -> {
                            handleStudioUndo(); true
                        }
                        keyEvent.isCtrlPressed && keyEvent.key == Key.Y -> {
                            handleStudioRedo(); true
                        }
                        !keyEvent.isCtrlPressed && keyEvent.key == Key.B -> {
                            onSelectTool(WhiteboardTool.PEN); true
                        }
                        !keyEvent.isCtrlPressed && keyEvent.key == Key.H -> {
                            onSelectTool(WhiteboardTool.HIGHLIGHTER); true
                        }
                        !keyEvent.isCtrlPressed && keyEvent.key == Key.R -> {
                            onSelectTool(WhiteboardTool.RECTANGLE); true
                        }
                        !keyEvent.isCtrlPressed && keyEvent.key == Key.C -> {
                            onSelectTool(WhiteboardTool.CIRCLE); true
                        }
                        !keyEvent.isCtrlPressed && keyEvent.key == Key.E -> {
                            onSelectTool(WhiteboardTool.ERASER); true
                        }
                        keyEvent.key in setOf(Key.DirectionLeft, Key.DirectionRight, Key.DirectionUp, Key.DirectionDown) -> {
                            val selected = latestStrokes.firstOrNull { it.id == latestSelectedId }
                            if (selected != null) {
                                val step = 0.015f
                                val dx = when (keyEvent.key) {
                                    Key.DirectionLeft -> -step
                                    Key.DirectionRight -> step
                                    else -> 0f
                                }
                                val dy = when (keyEvent.key) {
                                    Key.DirectionUp -> -step
                                    Key.DirectionDown -> step
                                    else -> 0f
                                }
                                onUpdateStroke(
                                    WhiteboardModel.transformStrokeByHandle(
                                        selected,
                                        WhiteboardModel.SelectionHandle.CENTER,
                                        dx,
                                        dy
                                    )
                                )
                            } else {
                                val panStep = 28f
                                val px = when (keyEvent.key) {
                                    Key.DirectionLeft -> panStep
                                    Key.DirectionRight -> -panStep
                                    else -> 0f
                                }
                                val py = when (keyEvent.key) {
                                    Key.DirectionUp -> panStep
                                    Key.DirectionDown -> -panStep
                                    else -> 0f
                                }
                                onZoomPan(latestZoom, latestPanX + px, latestPanY + py)
                            }
                            true
                        }
                        else -> false
                    }
                }
                .onSizeChanged { canvasSize = it }
        ) {
            val pointerState = remember { StudioCanvasPointerState() }
            val disallowIntercept = remember { RequestDisallowInterceptTouchEvent() }
            val palmWithStylusPx = with(density) { 36.dp.toPx() }
            val palmFingerOnlyPx = with(density) { 78.dp.toPx() }
            val latestCanvasSize by rememberUpdatedState(canvasSize)
            val latestColorArgb by rememberUpdatedState(wbState.selectedColorArgb)
            val latestPaperColor by rememberUpdatedState(paperBgColor)

            fun mapScreenPoint(sx: Float, sy: Float): NormalizedPoint {
                val cw = latestCanvasSize.width.toFloat().coerceAtLeast(1f)
                val ch = latestCanvasSize.height.toFloat().coerceAtLeast(1f)
                return WhiteboardModel.mapScreenToNormalizedCanvas(
                    screenX = sx,
                    screenY = sy,
                    canvasWidth = cw,
                    canvasHeight = ch,
                    zoomScale = latestZoom,
                    panOffsetX = latestPanX,
                    panOffsetY = latestPanY,
                    unrestricted = latestIsInfiniteBoard
                )
            }

            fun mapWithOptionalRulerOrGrid(sx: Float, sy: Float, applyGridForShapes: Boolean): NormalizedPoint {
                val cw = latestCanvasSize.width.toFloat().coerceAtLeast(1f)
                val ch = latestCanvasSize.height.toFloat().coerceAtLeast(1f)
                val rulerSign = pointerState.activeRulerEdgeSign
                val rawPt = if (rulerSign != null) {
                    val (rx, ry) = WhiteboardModel.projectScreenPointOntoRulerEdge(
                        screenX = sx,
                        screenY = sy,
                        ruler = latestRulerState,
                        edgeSign = rulerSign,
                        canvasWidthPx = cw,
                        canvasHeightPx = ch
                    )
                    mapScreenPoint(rx, ry)
                } else {
                    mapScreenPoint(sx, sy)
                }
                if (applyGridForShapes && latestGridSnap && rulerSign == null) {
                    val (stepX, stepY) = gridNormalizedStep(latestGridMode, cw, ch, density.density)
                    return snapPointToGrid(rawPt, stepX, stepY, latestIsInfiniteBoard)
                }
                return rawPt
            }

            fun isPalmMotionPointer(ev: MotionEvent, pIdx: Int): Boolean {
                val toolType = ev.getToolType(pIdx)
                if (isStylusToolType(toolType) || toolType == MotionEvent.TOOL_TYPE_MOUSE) return false
                if (pointerState.stylusHoverActive || pointerState.stylusTouching) return true
                val touchMajor = ev.getTouchMajor(pIdx)
                if (touchMajor > palmFingerOnlyPx) return true
                if ((ev.eventTime - pointerState.lastStylusActivityMs) in 0L..450L && touchMajor > palmWithStylusPx) {
                    return true
                }
                return false
            }

            fun abortActiveCanvasGesture() {
                holdSnapJob?.cancel()
                holdSnapPreview = null
                if (pointerState.isErasingGesture) {
                    attachedVm?.endEraseGesture()
                    eraserCursorNorm = null
                }
                livePointsBuffer.clear()
                liveWidthsBuffer.clear()
                liveRawInkPointsBuffer.clear()
                liveStrokeTick++
                if (pointerState.mode == StudioGestureMode.LASSO_GROUP_DRAG) {
                    latestLassoAnchorBounds?.let { anchor ->
                        lassoLiveLeft = anchor.left
                        lassoLiveTop = anchor.top
                        lassoLiveRight = anchor.right
                        lassoLiveBottom = anchor.bottom
                    }
                    lassoHasPendingTransform = false
                    lassoOverlayTick++
                }
                if (pointerState.mode == StudioGestureMode.SINGLE_ITEM_DRAG) {
                    activeSingleDragId = null
                    activeHandlePreview = null
                }
                pointerState.activePointerId = -1
                pointerState.activePointerIsStylus = false
                pointerState.isErasingGesture = false
                pointerState.activeRulerEdgeSign = null
                pointerState.mode = StudioGestureMode.NONE
                isCanvasDrawing = false
                disallowIntercept.invoke(false)
            }

            fun scheduleHoldToSnapIfEligible() {
                holdSnapJob?.cancel()
                if (pointerState.activeRulerEdgeSign == null &&
                    pointerState.effectiveTool == WhiteboardTool.PEN &&
                    !pointerState.barrelLasso
                ) {
                    holdSnapJob = ioScope.launch {
                        delay(450L)
                        if (pointerState.mode == StudioGestureMode.INK_DRAW &&
                            pointerState.activePointerId != -1 &&
                            livePointsBuffer.size >= 8 &&
                            SystemClock.uptimeMillis() - pointerState.lastSignificantMoveMs >= 420L
                        ) {
                            holdSnapPreview = WhiteboardModel.classifyHoldToSnapShape(livePointsBuffer.toList(), unrestricted = latestIsInfiniteBoard)
                        }
                    }
                }
            }

            fun startInkDrawingFromPointer(ev: MotionEvent, pIdx: Int) {
                val pId = ev.getPointerId(pIdx)
                val toolType = ev.getToolType(pIdx)
                val isStylus = isStylusToolType(toolType)
                val sx = ev.getX(pIdx)
                val sy = ev.getY(pIdx)
                val startPt = mapScreenPoint(sx, sy)
                val cw = latestCanvasSize.width.toFloat().coerceAtLeast(1f)
                val ch = latestCanvasSize.height.toFloat().coerceAtLeast(1f)

                var resolvedTool = if (toolType == MotionEvent.TOOL_TYPE_ERASER) WhiteboardTool.ERASER else latestTool
                var barrelLasso = isStylus && ((ev.buttonState and (MotionEvent.BUTTON_PRIMARY or MotionEvent.BUTTON_SECONDARY or MotionEvent.BUTTON_STYLUS_PRIMARY)) != 0)
                if (isStylus && toolType != MotionEvent.TOOL_TYPE_ERASER) {
                    val mappedAction = when {
                        (ev.buttonState and (MotionEvent.BUTTON_BACK or MotionEvent.BUTTON_FORWARD)) != 0 -> latestPrefs.barrelExtraAction
                        (ev.buttonState and (MotionEvent.BUTTON_TERTIARY or MotionEvent.BUTTON_STYLUS_SECONDARY)) != 0 -> latestPrefs.barrelSecondaryAction
                        (ev.buttonState and (MotionEvent.BUTTON_SECONDARY or MotionEvent.BUTTON_STYLUS_PRIMARY)) != 0 -> latestPrefs.barrelPrimaryAction
                        else -> null
                    }
                    when (mappedAction) {
                        "Eraser" -> resolvedTool = WhiteboardTool.ERASER
                        "Lasso" -> {
                            resolvedTool = WhiteboardTool.LASSO
                            barrelLasso = true
                        }
                        "Laser" -> resolvedTool = WhiteboardTool.LASER
                    }
                }

                val palmBlocked = latestPalmGuard && !isStylus && resolvedTool !in setOf(WhiteboardTool.LASSO, WhiteboardTool.LASER)
                if (palmBlocked) {
                    pointerState.activePointerId = -1
                    pointerState.mode = StudioGestureMode.NONE
                    return
                }

                val isShape = resolvedTool in setOf(
                    WhiteboardTool.LINE,
                    WhiteboardTool.DASHED_LINE,
                    WhiteboardTool.ARROW,
                    WhiteboardTool.RECTANGLE,
                    WhiteboardTool.CIRCLE,
                    WhiteboardTool.CLOZE
                )
                val isErasing = resolvedTool == WhiteboardTool.ERASER && attachedVm != null
                pointerState.activePointerId = pId
                pointerState.activePointerIsStylus = isStylus
                pointerState.effectiveTool = resolvedTool
                pointerState.barrelLasso = barrelLasso
                pointerState.isErasingGesture = isErasing
                pointerState.mode = StudioGestureMode.INK_DRAW
                if (resolvedTool == WhiteboardTool.PEN) equationSuggestion = null
                pointerState.downPos = Offset(sx, sy)
                pointerState.downTimeMs = ev.eventTime
                pointerState.movedDistancePx = 0f
                pointerState.lastScreenPos = Offset(sx, sy)
                pointerState.lastScreenTimeMs = ev.eventTime
                pointerState.lastSignificantMoveMs = ev.eventTime
                pointerState.lastSignificantMovePos = Offset(sx, sy)

                livePointsBuffer.clear()
                liveWidthsBuffer.clear()
                holdSnapPreview = null
                holdSnapJob?.cancel()

                if (isErasing) {
                    attachedVm?.beginEraseGesture()
                    attachedVm?.eraseAtPoint(startPt)
                    eraserCursorNorm = startPt
                } else {
                    var snappedStart = mapWithOptionalRulerOrGrid(sx, sy, applyGridForShapes = isShape)
                    if (latestSmartRefine && pointerState.activeRulerEdgeSign == null &&
                        resolvedTool in setOf(WhiteboardTool.LINE, WhiteboardTool.DASHED_LINE, WhiteboardTool.ARROW)
                    ) {
                        snappedStart = WhiteboardModel.snapPointToExistingObjects(snappedStart, latestStrokes)
                    }
                    livePointsBuffer.add(snappedStart)
                    liveRawInkPointsBuffer.add(InkPoint(
                        snappedStart.x, snappedStart.y,
                        pressure = ev.getPressure(pIdx),
                        tilt = ev.getAxisValue(MotionEvent.AXIS_TILT, pIdx),
                        timeMs = 0L
                    ))
                    val initialPressureW = if (isStylus && ev.getPressure(pIdx) > 0.01f && latestPenStyle != PenStyle.BALLPOINT) {
                        (latestThickness * (0.70f + 0.60f * ev.getPressure(pIdx).coerceIn(0f, 1.2f))).coerceIn(0.8f, 32f)
                    } else latestThickness
                    liveWidthsBuffer.add(initialPressureW)
                    if (resolvedTool == WhiteboardTool.LASER) {
                        onEmitLaser(snappedStart.x, snappedStart.y)
                    }
                    scheduleHoldToSnapIfEligible()
                }
                liveStrokeTick++
                isCanvasDrawing = true
                disallowIntercept.invoke(true)
            }

            fun processInkSample(sx: Float, sy: Float, pressure: Float, tilt: Float, eventTimeMs: Long, isFinalSample: Boolean) {
                val moveDistFromDown = kotlin.math.hypot((sx - pointerState.downPos.x).toDouble(), (sy - pointerState.downPos.y).toDouble()).toFloat()
                if (moveDistFromDown > pointerState.movedDistancePx) pointerState.movedDistancePx = moveDistFromDown

                val sigDist = kotlin.math.hypot((sx - pointerState.lastSignificantMovePos.x).toDouble(), (sy - pointerState.lastSignificantMovePos.y).toDouble()).toFloat()
                if (sigDist > 6f) {
                    pointerState.lastSignificantMovePos = Offset(sx, sy)
                    pointerState.lastSignificantMoveMs = eventTimeMs
                    if (holdSnapPreview != null) holdSnapPreview = null
                    scheduleHoldToSnapIfEligible()
                }

                val isShape = pointerState.effectiveTool in setOf(
                    WhiteboardTool.LINE,
                    WhiteboardTool.DASHED_LINE,
                    WhiteboardTool.ARROW,
                    WhiteboardTool.RECTANGLE,
                    WhiteboardTool.CIRCLE,
                    WhiteboardTool.CLOZE
                )
                val pt = mapWithOptionalRulerOrGrid(sx, sy, applyGridForShapes = isShape)

                if (!pointerState.isErasingGesture && pointerState.effectiveTool == WhiteboardTool.PEN) {
                    liveRawInkPointsBuffer.add(InkPoint(
                        pt.x, pt.y, pressure, tilt,
                        (eventTimeMs - pointerState.downTimeMs).coerceAtLeast(0L)
                    ))
                }

                if (pointerState.isErasingGesture) {
                    val lastErase = eraserCursorNorm
                    if (isFinalSample || lastErase == null ||
                        kotlin.math.hypot((pt.x - lastErase.x).toDouble(), (pt.y - lastErase.y).toDouble()) >= 0.002
                    ) {
                        eraserCursorNorm = pt
                        attachedVm?.eraseAtPoint(pt)
                    }
                    return
                }
                if (pointerState.effectiveTool == WhiteboardTool.LASER) {
                    if (isFinalSample) onEmitLaser(pt.x, pt.y)
                    return
                }
                if (pointerState.activeRulerEdgeSign != null) {
                    if (livePointsBuffer.size == 1) livePointsBuffer.add(pt)
                    else if (livePointsBuffer.size >= 2) livePointsBuffer[1] = pt
                    liveStrokeTick++
                    return
                }
                if (isShape) {
                    val anchor = livePointsBuffer.firstOrNull()
                        if (anchor != null) {
                            val snappedEnd = if (latestSmartRefine && !latestGridSnap) {
                                val objSnapped = WhiteboardModel.snapPointToExistingObjects(pt, latestStrokes)
                                if (objSnapped != pt) objSnapped
                                else if (pointerState.effectiveTool in setOf(WhiteboardTool.LINE, WhiteboardTool.DASHED_LINE, WhiteboardTool.ARROW)) {
                                    WhiteboardModel.snapEndpointAngle(anchor, pt, unrestricted = latestIsInfiniteBoard)
                                } else pt
                            } else if (latestSmartRefine && latestGridSnap) {
                                val objSnapped = WhiteboardModel.snapPointToExistingObjects(mapScreenPoint(sx, sy), latestStrokes)
                                if (objSnapped != mapScreenPoint(sx, sy)) objSnapped else pt
                            } else pt
                            if (livePointsBuffer.size == 1) livePointsBuffer.add(snappedEnd)
                            else if (livePointsBuffer.size >= 2) livePointsBuffer[1] = snappedEnd
                            liveStrokeTick++
                        }
                    return
                }

                val prev = livePointsBuffer.lastOrNull()
                if (prev == null || kotlin.math.hypot((pt.x - prev.x).toDouble(), (pt.y - prev.y).toDouble()) >= 0.0009) {
                    val screenDist = kotlin.math.hypot(
                        (sx - pointerState.lastScreenPos.x).toDouble(),
                        (sy - pointerState.lastScreenPos.y).toDouble()
                    ).toFloat()
                    val deltaMs = (eventTimeMs - pointerState.lastScreenTimeMs).coerceAtLeast(1L)
                    var styledW = WhiteboardModel.computeStyledPointWidth(
                        baseThickness = latestThickness,
                        penStyle = latestPenStyle,
                        screenDistancePx = screenDist,
                        deltaTimeMs = deltaMs
                    )
                    if (pointerState.activePointerIsStylus && pressure > 0.01f && latestPenStyle != PenStyle.BALLPOINT) {
                        val pressureFactor = (0.68f + 0.64f * pressure.coerceIn(0f, 1.2f))
                        styledW = (styledW * 0.55f + (latestThickness * pressureFactor) * 0.45f).coerceIn(0.8f, 32f)
                    }
                    livePointsBuffer.add(pt)
                    liveWidthsBuffer.add(styledW)
                    pointerState.lastScreenPos = Offset(sx, sy)
                    pointerState.lastScreenTimeMs = eventTimeMs
                }
            }

            fun finishInkDrawingGesture(ev: MotionEvent) {
                holdSnapJob?.cancel()
                val isQuickTap = pointerState.movedDistancePx < 28f && (ev.eventTime - pointerState.downTimeMs) < 250L
                val tapPt = mapScreenPoint(pointerState.downPos.x, pointerState.downPos.y)
                if (pointerState.effectiveTool == WhiteboardTool.PEN && livePointsBuffer.size >= 8 &&
                    holdSnapPreview == null && (ev.eventTime - pointerState.lastSignificantMoveMs) >= 400L &&
                    pointerState.activeRulerEdgeSign == null
                ) {
                    holdSnapPreview = WhiteboardModel.classifyHoldToSnapShape(livePointsBuffer.toList(), unrestricted = latestIsInfiniteBoard)
                }
                eraserCursorNorm = null

                if (isQuickTap) {
                    val tappedRevealable = latestStrokes.lastOrNull { s ->
                        (s.shape == "cloze" || (latestRecallView && s.shape == "mindmap_branch")) &&
                            WhiteboardModel.strokeBounds(s)?.let { b ->
                                tapPt.x in b.left..b.right && tapPt.y in b.top..b.bottom
                            } == true
                    }
                    if (tappedRevealable != null) {
                        revealedItemIds[tappedRevealable.id] = !(revealedItemIds[tappedRevealable.id] ?: false)
                        livePointsBuffer.clear()
                        liveWidthsBuffer.clear()
                        liveRawInkPointsBuffer.clear()
                        holdSnapPreview = null
                        liveStrokeTick++
                        return
                    }
                    val sinceLastTap = ev.eventTime - lastTapTimeMs
                    val distFromLastTap = kotlin.math.hypot(
                        (pointerState.downPos.x - lastTapScreenPos.x).toDouble(),
                        (pointerState.downPos.y - lastTapScreenPos.y).toDouble()
                    )
                    if (sinceLastTap in 40L..320L && distFromLastTap < 64.0) {
                        if (latestZoom > 1.25f) onZoomPan(1.0f, 0f, 0f) else onZoomPan(2.0f, 0f, 0f)
                        lastTapTimeMs = 0L
                        livePointsBuffer.clear()
                        liveWidthsBuffer.clear()
                        liveRawInkPointsBuffer.clear()
                        holdSnapPreview = null
                        liveStrokeTick++
                        return
                    } else {
                        lastTapTimeMs = ev.eventTime
                        lastTapScreenPos = pointerState.downPos
                    }
                }

                if (pointerState.isErasingGesture) {
                    attachedVm?.endEraseGesture()
                } else if (livePointsBuffer.isNotEmpty() && pointerState.effectiveTool != WhiteboardTool.LASER) {
                    val snapped = holdSnapPreview
                    if (pointerState.effectiveTool == WhiteboardTool.LASSO || pointerState.barrelLasso) {
                        val hits = if (livePointsBuffer.size >= 3) {
                            WhiteboardModel.selectStrokesByLasso(latestStrokes, livePointsBuffer.toList())
                        } else emptyList()
                        lassoSelectedIds = hits.map { it.id }.toSet()
                        showLassoMistakePicker = false
                        if (lassoSelectedIds.isNotEmpty()) {
                            selectedStrokeId = null
                        }
                    } else if (snapped != null && pointerState.effectiveTool == WhiteboardTool.PEN) {
                        onCommitSnappedStroke(livePointsBuffer.toList(), liveWidthsBuffer.toList(), snapped.first, snapped.second)
                        gestureToastText = "Snapped: ${snapped.first}"
                    } else {
                        val isTapOnly = livePointsBuffer.size == 1 && isQuickTap
                        if (pointerState.activeRulerEdgeSign != null && livePointsBuffer.size >= 2) {
                            onCommitStroke(listOf(livePointsBuffer.first(), livePointsBuffer.last()))
                        } else if (!isTapOnly || pointerState.effectiveTool == WhiteboardTool.PEN || pointerState.effectiveTool == WhiteboardTool.ERASER) {
                            if (pointerState.effectiveTool == WhiteboardTool.PEN && liveWidthsBuffer.size == livePointsBuffer.size) {
                                onCommitStrokeWithWidths(livePointsBuffer.toList(), liveWidthsBuffer.toList(), liveRawInkPointsBuffer.toList())
                            } else {
                                onCommitStroke(livePointsBuffer.toList())
                            }
                        }
                    }
                }
                if (!pointerState.isErasingGesture &&
                    pointerState.effectiveTool in setOf(WhiteboardTool.PEN, WhiteboardTool.HIGHLIGHTER, WhiteboardTool.LINE, WhiteboardTool.DASHED_LINE, WhiteboardTool.ARROW, WhiteboardTool.RECTANGLE, WhiteboardTool.CIRCLE, WhiteboardTool.CLOZE) &&
                    livePointsBuffer.isNotEmpty() && zoomAutoAdvance
                ) {
                    val strokeRight = livePointsBuffer.maxOf { it.x }
                    val advanced = WhiteboardModel.carriageReturnAdvance(latestViewfinder, strokeRight, unrestricted = latestIsInfiniteBoard)
                    if (advanced != latestViewfinder) onUpdateZoomViewfinder(advanced)
                }
                holdSnapPreview = null
                livePointsBuffer.clear()
                liveWidthsBuffer.clear()
                liveRawInkPointsBuffer.clear()
                liveStrokeTick++
            }

            fun beginMultiTransform(ev: MotionEvent) {
                if (pointerState.mode in setOf(StudioGestureMode.INK_DRAW, StudioGestureMode.LASSO_GROUP_DRAG, StudioGestureMode.SINGLE_ITEM_DRAG)) {
                    pointerState.suppressMultiTapUndoRedo = true
                }
                if (pointerState.mode == StudioGestureMode.INK_DRAW) {
                    holdSnapJob?.cancel()
                    holdSnapPreview = null
                    if (pointerState.isErasingGesture) {
                        attachedVm?.endEraseGesture()
                        eraserCursorNorm = null
                    } else {
                        val decision = WhiteboardModel.resolveSecondPointerTransition(
                            activePointerIsStylus = pointerState.activePointerIsStylus,
                            incomingIsStylus = false,
                            isDrawingInk = pointerState.effectiveTool !in setOf(WhiteboardTool.LASSO, WhiteboardTool.LASER) && !pointerState.barrelLasso,
                            pointCount = livePointsBuffer.size,
                            movedDistancePx = pointerState.movedDistancePx
                        )
                        if (decision == WhiteboardModel.GestureTransitionDecision.COMMIT_AND_MULTI_TRANSFORM && livePointsBuffer.size >= 2) {
                            if (pointerState.effectiveTool == WhiteboardTool.PEN && liveWidthsBuffer.size == livePointsBuffer.size) {
                                onCommitStrokeWithWidths(livePointsBuffer.toList(), liveWidthsBuffer.toList(), liveRawInkPointsBuffer.toList())
                            } else {
                                onCommitStroke(livePointsBuffer.toList())
                            }
                        }
                    }
                    livePointsBuffer.clear()
                    liveWidthsBuffer.clear()
                    liveRawInkPointsBuffer.clear()
                    liveStrokeTick++
                    isCanvasDrawing = false
                } else if (pointerState.mode == StudioGestureMode.LASSO_GROUP_DRAG) {
                    commitLassoOverlayToModel(true)
                } else if (pointerState.mode == StudioGestureMode.SINGLE_ITEM_DRAG) {
                    pointerState.singleWorking?.let(onUpdateStroke)
                    activeSingleDragId = null
                    activeHandlePreview = null
                }
                if (pointerState.mode != StudioGestureMode.MULTI_TRANSFORM) {
                    pointerState.multiStartMs = ev.eventTime
                    pointerState.multiMovedPx = 0f
                    pointerState.multiMaxPointers = 2
                }
                pointerState.mode = StudioGestureMode.MULTI_TRANSFORM
                pointerState.activePointerId = -1

                // Compute centroid & span from first two non-palm pointers
                var idxA = -1
                var idxB = -1
                var nonPalmCount = 0
                for (i in 0 until ev.pointerCount) {
                    val pId = ev.getPointerId(i)
                    if (pId !in pointerState.palmRejectedIds) {
                        nonPalmCount++
                        if (idxA < 0) idxA = i else if (idxB < 0) idxB = i
                    }
                }
                pointerState.multiMaxPointers = maxOf(pointerState.multiMaxPointers, nonPalmCount)
                if (idxA >= 0 && idxB >= 0) {
                    val c = Offset(
                        (ev.getX(idxA) + ev.getX(idxB)) * 0.5f,
                        (ev.getY(idxA) + ev.getY(idxB)) * 0.5f
                    )
                    val span = kotlin.math.hypot(
                        (ev.getX(idxB) - ev.getX(idxA)).toDouble(),
                        (ev.getY(idxB) - ev.getY(idxA)).toDouble()
                    ).toFloat()
                    pointerState.multiPrevCentroid = c
                    pointerState.multiPrevSpan = span
                    if (pointerState.multiStartSpan <= 0f) pointerState.multiStartSpan = span
                }
            }

            val layoutDirection = LocalLayoutDirection.current
            val committedDrawScope = remember { CanvasDrawScope() }
            var committedLayerBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
            var bakedStrokeCount by remember { mutableIntStateOf(0) }
            var bakedLastStrokeId by remember { mutableStateOf<String?>(null) }
            var bakedViewportSignature by remember { mutableStateOf("") }
            var bakedZoom by remember { mutableFloatStateOf(wbState.zoomScale) }
            var bakedPanX by remember { mutableFloatStateOf(wbState.panOffsetX) }
            var bakedPanY by remember { mutableFloatStateOf(wbState.panOffsetY) }
            val revealSnapshot = revealedItemIds.toMap()
            val activeCrossFade = uiState.inkCrossFade
            val crossFadeFraction = inkCrossFadeProgress.value
            val loadedPhotoCount = photoBitmaps.size
            val bakeStrokeKey: Any = if (isInfiniteBoard) viewportBakeGeneration else wbState.personalStrokes

            // Layer 1 cache: NEVER re-baked during ACTION_MOVE or live Lasso color preview!
            val bakedCommittedBitmap = remember(
                canvasSize,
                bakeStrokeKey,
                wbState.gridMode,
                paperBgColor,
                lassoSelectedIds,
                activeSingleDragId,
                revealSnapshot,
                recallViewEnabled,
                activeCrossFade,
                crossFadeFraction,
                loadedPhotoCount,
                viewportBakeGeneration
            ) {
                val cwInt = canvasSize.width
                val chInt = canvasSize.height
                if (cwInt <= 1 || chInt <= 1) return@remember null
                val cacheWidth = if (isInfiniteBoard) cwInt * 3 / 2 else cwInt
                val cacheHeight = if (isInfiniteBoard) chInt * 3 / 2 else chInt
                val targetBmp = committedLayerBitmap?.takeIf { it.width == cacheWidth && it.height == cacheHeight }
                    ?: ImageBitmap(cacheWidth, cacheHeight).also { committedLayerBitmap = it }
                val viewportSignature = "$cwInt:$chInt:${wbState.zoomScale}:${wbState.panOffsetX}:${wbState.panOffsetY}:${wbState.gridMode}:${paperBgColor.toArgb()}:${lassoSelectedIds.size}:${lassoSelectedIds.hashCode()}:${activeSingleDragId.orEmpty()}"
                val lastStroke = wbState.personalStrokes.lastOrNull()
                val lastIsHighlighter = lastStroke != null && !lastStroke.isEraser && lastStroke.alpha < 0.6f
                val incrementalAppend = bakedViewportSignature == viewportSignature &&
                    !lastIsHighlighter &&
                    wbState.personalStrokes.size == bakedStrokeCount + 1 &&
                    (bakedStrokeCount == 0 || wbState.personalStrokes.getOrNull(bakedStrokeCount - 1)?.id == bakedLastStrokeId)
                if (!incrementalAppend) targetBmp.asAndroidBitmap().eraseColor(android.graphics.Color.TRANSPARENT)
                val w = cwInt.toFloat()
                val h = chInt.toFloat()
                val z = wbState.zoomScale.coerceAtLeast(0.25f)
                val cacheBounds = WhiteboardModel.overscannedWorldViewportBounds(
                    canvasWidthPx = w,
                    canvasHeightPx = h,
                    zoomScale = z,
                    panOffsetX = wbState.panOffsetX,
                    panOffsetY = wbState.panOffsetY,
                    screenOverscanFraction = if (isInfiniteBoard) 0.25f else 0f
                )
                val vpLeft = cacheBounds.left
                val vpTop = cacheBounds.top
                val vpRight = cacheBounds.right
                val vpBottom = cacheBounds.bottom

                committedDrawScope.draw(
                    density = density,
                    layoutDirection = layoutDirection,
                    canvas = androidx.compose.ui.graphics.Canvas(targetBmp),
                    size = Size(cacheWidth.toFloat(), cacheHeight.toFloat())
                ) {
                    withTransform({
                        if (isInfiniteBoard) translate(left = w * 0.25f, top = h * 0.25f)
                        translate(left = wbState.panOffsetX, top = wbState.panOffsetY)
                        scale(scaleX = wbState.zoomScale, scaleY = wbState.zoomScale, pivot = Offset(w * 0.5f, h * 0.5f))
                    }) {
                        val rawToBake = when {
                            incrementalAppend -> wbState.personalStrokes.takeLast(1)
                            isInfiniteBoard -> spatialGrid.queryBounds(vpLeft - 0.06f, vpTop - 0.06f, vpRight + 0.06f, vpBottom + 0.06f)
                            else -> wbState.personalStrokes
                        }
                        // Render translucent highlighters in a pass beneath normal ink so text & equations stay crisp.
                        val (highlighterStrokes, inkStrokes) = if (incrementalAppend) {
                            emptyList<SharedStroke>() to rawToBake
                        } else {
                            rawToBake.partition { !it.isEraser && it.alpha < 0.6f }
                        }
                        val orderedPasses = if (highlighterStrokes.isEmpty()) listOf(inkStrokes) else listOf(highlighterStrokes, inkStrokes)
                        for (passStrokes in orderedPasses) {
                        for (stroke in passStrokes) {
                            if (stroke.id in lassoSelectedIds || stroke.id == activeSingleDragId) continue
                            val base = if (stroke.isEraser) paperBgColor else Color(WhiteboardModel.calibrateInkColorForPaper(stroke.colorArgb, isLightPaper))
                            val fadeInMult = if (activeCrossFade?.createdTextId == stroke.id) crossFadeFraction else 1f
                            val inkAlpha = if (kotlin.math.abs(stroke.alpha - 0.35f) < 0.001f) 0.42f else stroke.alpha
                            val color = base.copy(alpha = (inkAlpha.coerceIn(0.1f, 1f) * fadeInMult).coerceIn(0.02f, 1f))
                            renderStudioStroke(
                                strokeId = stroke.id,
                                pts = stroke.points,
                                color = color,
                                width = stroke.thickness,
                                shape = stroke.shape,
                                isDashed = stroke.isDashed,
                                text = stroke.text,
                                imageUri = stroke.imageUri,
                                pointWidths = stroke.pointWidths,
                                penStyleId = stroke.penStyle,
                                w = w,
                                h = h,
                                textMeasurer = textMeasurer,
                                textPaint = textPaint,
                                reusablePath = reusablePath,
                                densityScale = density.density,
                                photoBitmaps = photoBitmaps,
                                revealedItemIds = revealSnapshot,
                                recallViewEnabled = recallViewEnabled
                            )
                        }
                        }
                        if (activeCrossFade != null && crossFadeFraction < 0.99f) {
                            val fadeOutAlpha = (1f - crossFadeFraction).coerceIn(0f, 1f)
                            for (ghost in activeCrossFade.fadedOutStrokes) {
                                renderStudioStroke(
                                    strokeId = ghost.id,
                                    pts = ghost.points,
                                    color = Color(ghost.colorArgb).copy(alpha = (ghost.alpha * fadeOutAlpha).coerceIn(0f, 1f)),
                                    width = ghost.thickness,
                                    shape = ghost.shape,
                                    isDashed = ghost.isDashed,
                                    text = ghost.text,
                                    imageUri = ghost.imageUri,
                                    pointWidths = ghost.pointWidths,
                                    penStyleId = ghost.penStyle,
                                    w = w,
                                    h = h,
                                    textMeasurer = textMeasurer,
                                    textPaint = textPaint,
                                    reusablePath = reusablePath,
                                    densityScale = density.density,
                                    photoBitmaps = photoBitmaps,
                                    revealedItemIds = revealSnapshot,
                                    recallViewEnabled = recallViewEnabled
                                )
                            }
                        }
                    }
                }
                bakedStrokeCount = wbState.personalStrokes.size
                bakedLastStrokeId = wbState.personalStrokes.lastOrNull()?.id
                bakedViewportSignature = viewportSignature
                bakedZoom = wbState.zoomScale
                bakedPanX = wbState.panOffsetX
                bakedPanY = wbState.panOffsetY
                targetBmp
            }

            @OptIn(ExperimentalComposeUiApi::class)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .motionEventSpy { ev ->
                        when (ev.actionMasked) {
                            MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> {
                                if ((0 until ev.pointerCount).any { isStylusToolType(ev.getToolType(it)) }) {
                                    pointerState.stylusHoverActive = true
                                    pointerState.lastStylusActivityMs = ev.eventTime
                                }
                            }
                            MotionEvent.ACTION_HOVER_EXIT -> {
                                pointerState.stylusHoverActive = false
                                pointerState.lastStylusActivityMs = ev.eventTime
                            }
                            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_MOVE -> {
                                if ((0 until ev.pointerCount).any { isStylusToolType(ev.getToolType(it)) }) {
                                    pointerState.stylusTouching = true
                                    pointerState.stylusHoverActive = false
                                    pointerState.lastStylusActivityMs = ev.eventTime
                                }
                            }
                            MotionEvent.ACTION_POINTER_UP -> {
                                val upIdx = ev.actionIndex
                                pointerState.stylusTouching = (0 until ev.pointerCount).any {
                                    it != upIdx && isStylusToolType(ev.getToolType(it))
                                }
                                pointerState.lastStylusActivityMs = ev.eventTime
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                pointerState.stylusTouching = false
                                pointerState.lastStylusActivityMs = ev.eventTime
                            }
                        }
                    }
                    .pointerInteropFilter(disallowIntercept) { event ->
                        val action = event.actionMasked
                        if (action == MotionEvent.ACTION_HOVER_ENTER ||
                            action == MotionEvent.ACTION_HOVER_MOVE ||
                            action == MotionEvent.ACTION_HOVER_EXIT
                        ) {
                            return@pointerInteropFilter false
                        }

                        val cw = latestCanvasSize.width.toFloat().coerceAtLeast(1f)
                        val ch = latestCanvasSize.height.toFloat().coerceAtLeast(1f)
                        val isFlagCanceled = (event.flags and MotionEvent.FLAG_CANCELED) != 0

                        when (action) {
                            MotionEvent.ACTION_CANCEL -> {
                                pointerState.palmRejectedIds.clear()
                                abortActiveCanvasGesture()
                                return@pointerInteropFilter true
                            }
                            MotionEvent.ACTION_DOWN -> {
                                pointerState.palmRejectedIds.clear()
                                pointerState.mode = StudioGestureMode.NONE
                                pointerState.activePointerId = -1
                                pointerState.activePointerIsStylus = false
                                pointerState.isErasingGesture = false
                                pointerState.activeRulerEdgeSign = null
                                pointerState.multiStartSpan = 0f

                                val downIdx = 0
                                val downId = event.getPointerId(downIdx)
                                val sx = event.getX(downIdx)
                                val sy = event.getY(downIdx)
                                val isStylus = isStylusToolType(event.getToolType(downIdx))

                                if (isPalmMotionPointer(event, downIdx)) {
                                    pointerState.palmRejectedIds.add(downId)
                                    return@pointerInteropFilter true
                                }

                                val startPt = mapScreenPoint(sx, sy)
                                disallowIntercept.invoke(true)

                                // 0. Straightedge Ruler (rotate handle, body drag, edge snap)
                                val rulerHit = WhiteboardModel.hitTestRuler(
                                    screenX = sx,
                                    screenY = sy,
                                    ruler = latestRulerState,
                                    canvasWidthPx = cw,
                                    canvasHeightPx = ch
                                )
                                if (rulerHit.zone == WhiteboardModel.RulerHitZone.ROTATE_HANDLE) {
                                    val rcx = latestRulerState.centerX * cw
                                    val rcy = latestRulerState.centerY * ch
                                    pointerState.mode = StudioGestureMode.RULER_ROTATE
                                    pointerState.activePointerId = downId
                                    pointerState.rulerStartPointerAngle = Math.toDegrees(
                                        kotlin.math.atan2((sy - rcy).toDouble(), (sx - rcx).toDouble())
                                    ).toFloat()
                                    pointerState.rulerBaseAngle = latestRulerState.angleDeg
                                    return@pointerInteropFilter true
                                }
                                if (rulerHit.zone == WhiteboardModel.RulerHitZone.BODY) {
                                    pointerState.mode = StudioGestureMode.RULER_DRAG
                                    pointerState.activePointerId = downId
                                    pointerState.prevRulerPos = Offset(sx, sy)
                                    return@pointerInteropFilter true
                                }
                                val edgeHitSign = if (rulerHit.zone == WhiteboardModel.RulerHitZone.EDGE_SNAP) rulerHit.edgeSign else null

                                // 0b. Hands = Scroll / Pan Only
                                if (latestPrefs.handsScrollPanOnly && !isStylus) {
                                    pointerState.mode = StudioGestureMode.HANDS_PAN
                                    pointerState.activePointerId = downId
                                    pointerState.prevPanPos = Offset(sx, sy)
                                    return@pointerInteropFilter true
                                }

                                // 0c. Stylus instant barrel actions
                                if (isStylus && event.getToolType(downIdx) != MotionEvent.TOOL_TYPE_ERASER) {
                                    val instantAction = when {
                                        (event.buttonState and (MotionEvent.BUTTON_BACK or MotionEvent.BUTTON_FORWARD)) != 0 -> latestPrefs.barrelExtraAction
                                        (event.buttonState and (MotionEvent.BUTTON_TERTIARY or MotionEvent.BUTTON_STYLUS_SECONDARY)) != 0 -> latestPrefs.barrelSecondaryAction
                                        (event.buttonState and (MotionEvent.BUTTON_SECONDARY or MotionEvent.BUTTON_STYLUS_PRIMARY)) != 0 -> latestPrefs.barrelPrimaryAction
                                        else -> null
                                    }
                                    val handledInstant = when (instantAction) {
                                        "Pen ↔ Eraser" -> {
                                            val next = if (latestTool == WhiteboardTool.ERASER) WhiteboardTool.PEN else WhiteboardTool.ERASER
                                            onSelectTool(next)
                                            gestureToastText = "Switched → ${if (next == WhiteboardTool.ERASER) "Eraser" else "Pen"}"
                                            true
                                        }
                                        "Undo" -> {
                                            handleStudioUndo()
                                            gestureToastText = "Stylus Undo ↶"
                                            true
                                        }
                                        "Redo" -> {
                                            handleStudioRedo()
                                            gestureToastText = "Stylus Redo ↷"
                                            true
                                        }
                                        "Snap Shape" -> {
                                            onSnapShape()
                                            gestureToastText = "Snap Shape"
                                            true
                                        }
                                        "Zoom Window" -> {
                                            onToggleZoomWindow()
                                            gestureToastText = "Zoom Box"
                                            true
                                        }
                                        "Ink → Text" -> {
                                            onRecognizeInk(cw, ch)
                                            true
                                        }
                                        else -> false
                                    }
                                    if (handledInstant) return@pointerInteropFilter true
                                }

                                // 1. Zoom Viewfinder resize/move
                                if (latestZoomWindowEnabled) {
                                    val vf = latestViewfinder
                                    val vfBounds = vf.toBounds()
                                    val vfHandle = WhiteboardModel.hitTestSelectionHandle(startPt, vfBounds, hitRadius = 0.06f, zoomScale = latestZoom)
                                        ?: if (startPt.x in vfBounds.left..vfBounds.right && startPt.y in vfBounds.top..vfBounds.bottom) {
                                            WhiteboardModel.SelectionHandle.CENTER
                                        } else null
                                    if (vfHandle != null) {
                                        pointerState.mode = StudioGestureMode.VIEWFINDER_DRAG
                                        pointerState.activePointerId = downId
                                        pointerState.vfHandle = vfHandle
                                        pointerState.vfPrevNorm = startPt
                                        pointerState.vfWorking = vf
                                        return@pointerInteropFilter true
                                    }
                                }

                                // 2. Lasso group handles OR tap-away deselection
                                if (latestLassoIds.isNotEmpty()) {
                                    val curGroupBounds = WhiteboardModel.NormalizedBounds(
                                        lassoLiveLeft,
                                        lassoLiveTop,
                                        lassoLiveRight,
                                        lassoLiveBottom
                                    )
                                    val groupHandle = WhiteboardModel.hitTestSelectionHandle(startPt, curGroupBounds, zoomScale = latestZoom)
                                        ?: if (startPt.x in curGroupBounds.left..curGroupBounds.right && startPt.y in curGroupBounds.top..curGroupBounds.bottom) {
                                            WhiteboardModel.SelectionHandle.CENTER
                                        } else null
                                    if (groupHandle != null) {
                                        pointerState.mode = StudioGestureMode.LASSO_GROUP_DRAG
                                        pointerState.activePointerId = downId
                                        pointerState.activePointerIsStylus = isStylus
                                        pointerState.lassoHandle = groupHandle
                                        pointerState.lassoPrevNorm = startPt
                                        pointerState.lassoWorkingBounds = curGroupBounds
                                        return@pointerInteropFilter true
                                    } else {
                                        // Tap-away outside Lasso box: commit pending transform/color back to cached layer once
                                        commitLassoOverlayToModel(true)
                                        lassoSelectedIds = emptySet()
                                        showLassoMistakePicker = false
                                        if (latestTool == WhiteboardTool.LASSO) {
                                            pointerState.downPos = Offset(sx, sy)
                                            pointerState.downTimeMs = event.eventTime
                                            // Allow starting a new lasso immediately if dragged
                                        }
                                    }
                                }

                                // 3. Single-item selection handles
                                val currentSelected = latestStrokes.firstOrNull { it.id == latestSelectedId }
                                val selectedBounds = currentSelected?.let { WhiteboardModel.strokeBounds(it) }
                                if (currentSelected != null && selectedBounds != null &&
                                    (startPt.x !in selectedBounds.left..selectedBounds.right ||
                                        startPt.y !in selectedBounds.top..selectedBounds.bottom)
                                ) {
                                    selectedStrokeId = null
                                }
                                val hitHandle = if (currentSelected != null && selectedBounds != null) {
                                    WhiteboardModel.hitTestSelectionHandle(startPt, selectedBounds, zoomScale = latestZoom)
                                } else null
                                if (hitHandle != null && currentSelected != null) {
                                    pointerState.mode = StudioGestureMode.SINGLE_ITEM_DRAG
                                    pointerState.activePointerId = downId
                                    pointerState.activePointerIsStylus = isStylus
                                    pointerState.singleHandle = hitHandle
                                    pointerState.singlePrevNorm = startPt
                                    pointerState.singleWorking = currentSelected
                                    activeSingleDragId = currentSelected.id
                                    activeHandlePreview = currentSelected
                                    return@pointerInteropFilter true
                                }

                                // 4. Start Ink / Eraser / Lasso / Laser stroke
                                pointerState.activeRulerEdgeSign = if (edgeHitSign != null &&
                                    latestTool in setOf(WhiteboardTool.PEN, WhiteboardTool.HIGHLIGHTER)
                                ) edgeHitSign else null
                                startInkDrawingFromPointer(event, downIdx)
                                return@pointerInteropFilter true
                            }

                            MotionEvent.ACTION_POINTER_DOWN -> {
                                val newIdx = event.actionIndex
                                val newId = event.getPointerId(newIdx)
                                val newIsStylus = isStylusToolType(event.getToolType(newIdx))

                                if (newIsStylus) {
                                    // Stylus landed after a resting palm/finger: discard any accidental finger start and draw with stylus
                                    if (!pointerState.activePointerIsStylus) {
                                        abortActiveCanvasGesture()
                                        disallowIntercept.invoke(true)
                                        startInkDrawingFromPointer(event, newIdx)
                                    }
                                    return@pointerInteropFilter true
                                }

                                if (pointerState.activePointerIsStylus || isPalmMotionPointer(event, newIdx)) {
                                    pointerState.palmRejectedIds.add(newId)
                                    return@pointerInteropFilter true
                                }

                                // Count remaining non-palm pointers
                                var nonPalmCount = 0
                                for (i in 0 until event.pointerCount) {
                                    if (event.getPointerId(i) !in pointerState.palmRejectedIds) nonPalmCount++
                                }
                                if (nonPalmCount >= 2 &&
                                    pointerState.mode !in setOf(StudioGestureMode.RULER_ROTATE, StudioGestureMode.RULER_DRAG)
                                ) {
                                    beginMultiTransform(event)
                                }
                                return@pointerInteropFilter true
                            }

                            MotionEvent.ACTION_MOVE -> {
                                if (isFlagCanceled) {
                                    abortActiveCanvasGesture()
                                    return@pointerInteropFilter true
                                }

                                when (pointerState.mode) {
                                    StudioGestureMode.MULTI_TRANSFORM -> {
                                        var idxA = -1
                                        var idxB = -1
                                        for (i in 0 until event.pointerCount) {
                                            if (event.getPointerId(i) !in pointerState.palmRejectedIds) {
                                                if (idxA < 0) idxA = i else if (idxB < 0) idxB = i
                                            }
                                        }
                                        if (idxA >= 0 && idxB >= 0) {
                                            val curCentroid = Offset(
                                                (event.getX(idxA) + event.getX(idxB)) * 0.5f,
                                                (event.getY(idxA) + event.getY(idxB)) * 0.5f
                                            )
                                            val curSpan = kotlin.math.hypot(
                                                (event.getX(idxB) - event.getX(idxA)).toDouble(),
                                                (event.getY(idxB) - event.getY(idxA)).toDouble()
                                            ).toFloat()
                                            val panDelta = curCentroid - pointerState.multiPrevCentroid
                                            pointerState.multiMovedPx += kotlin.math.hypot(panDelta.x.toDouble(), panDelta.y.toDouble()).toFloat()
                                            val zoomFactor = if (pointerState.multiPrevSpan > 12f && curSpan > 12f) {
                                                (curSpan / pointerState.multiPrevSpan).coerceIn(0.8f, 1.25f)
                                            } else 1f
                                            val nextZoom = (latestZoom * zoomFactor).coerceIn(minZoom, maxZoom)
                                            val actualRatio = nextZoom / latestZoom.coerceAtLeast(0.01f)
                                            val pivotX = cw * 0.5f
                                            val pivotY = ch * 0.5f
                                            val nextPanX = curCentroid.x - pivotX - actualRatio * (pointerState.multiPrevCentroid.x - pivotX - latestPanX)
                                            val nextPanY = curCentroid.y - pivotY - actualRatio * (pointerState.multiPrevCentroid.y - pivotY - latestPanY)
                                            onZoomPan(nextZoom, nextPanX, nextPanY)
                                            pointerState.multiPrevCentroid = curCentroid
                                            pointerState.multiPrevSpan = curSpan
                                        }
                                    }

                                    StudioGestureMode.RULER_ROTATE -> {
                                        val pIdx = event.findPointerIndex(pointerState.activePointerId)
                                        if (pIdx >= 0) {
                                            val rcx = latestRulerState.centerX * cw
                                            val rcy = latestRulerState.centerY * ch
                                            val curAngle = Math.toDegrees(
                                                kotlin.math.atan2((event.getY(pIdx) - rcy).toDouble(), (event.getX(pIdx) - rcx).toDouble())
                                            ).toFloat()
                                            rulerState = latestRulerState.copy(
                                                angleDeg = WhiteboardModel.snapRulerAngle(
                                                    pointerState.rulerBaseAngle + (curAngle - pointerState.rulerStartPointerAngle)
                                                )
                                            )
                                        }
                                    }

                                    StudioGestureMode.RULER_DRAG -> {
                                        val pIdx = event.findPointerIndex(pointerState.activePointerId)
                                        if (pIdx >= 0) {
                                            val sx = event.getX(pIdx)
                                            val sy = event.getY(pIdx)
                                            val dxNorm = (sx - pointerState.prevRulerPos.x) / cw
                                            val dyNorm = (sy - pointerState.prevRulerPos.y) / ch
                                            rulerState = latestRulerState.copy(
                                                centerX = (latestRulerState.centerX + dxNorm).coerceIn(0.06f, 0.94f),
                                                centerY = (latestRulerState.centerY + dyNorm).coerceIn(0.06f, 0.94f)
                                            )
                                            pointerState.prevRulerPos = Offset(sx, sy)
                                        }
                                    }

                                    StudioGestureMode.HANDS_PAN -> {
                                        val pIdx = event.findPointerIndex(pointerState.activePointerId)
                                        if (pIdx >= 0) {
                                            val sx = event.getX(pIdx)
                                            val sy = event.getY(pIdx)
                                            val dx = sx - pointerState.prevPanPos.x
                                            val dy = sy - pointerState.prevPanPos.y
                                            if (dx != 0f || dy != 0f) {
                                                onZoomPan(latestZoom, latestPanX + dx, latestPanY + dy)
                                            }
                                            pointerState.prevPanPos = Offset(sx, sy)
                                        }
                                    }

                                    StudioGestureMode.VIEWFINDER_DRAG -> {
                                        val pIdx = event.findPointerIndex(pointerState.activePointerId)
                                        val handle = pointerState.vfHandle
                                        if (pIdx >= 0 && handle != null) {
                                            val curNorm = mapScreenPoint(event.getX(pIdx), event.getY(pIdx))
                                            val nextVf = WhiteboardModel.transformZoomViewfinderByHandle(
                                                vf = pointerState.vfWorking,
                                                handle = handle,
                                                deltaX = curNorm.x - pointerState.vfPrevNorm.x,
                                                deltaY = curNorm.y - pointerState.vfPrevNorm.y
                                            )
                                            pointerState.vfWorking = nextVf
                                            pointerState.vfPrevNorm = curNorm
                                            onUpdateZoomViewfinder(nextVf)
                                        }
                                    }

                                    StudioGestureMode.LASSO_GROUP_DRAG -> {
                                        val pIdx = event.findPointerIndex(pointerState.activePointerId)
                                        val handle = pointerState.lassoHandle
                                        val wb = pointerState.lassoWorkingBounds
                                        if (pIdx >= 0 && handle != null && wb != null) {
                                            var curNorm = mapScreenPoint(event.getX(pIdx), event.getY(pIdx))
                                            if (latestGridSnap) {
                                                val (sx, sy) = gridNormalizedStep(latestGridMode, cw, ch, density.density)
                                                curNorm = snapPointToGrid(curNorm, sx, sy, latestIsInfiniteBoard)
                                            }
                                            val dx = curNorm.x - pointerState.lassoPrevNorm.x
                                            val dy = curNorm.y - pointerState.lassoPrevNorm.y
                                            val updatedBounds = if (handle == WhiteboardModel.SelectionHandle.CENTER) {
                                                val cdx = if (latestIsInfiniteBoard) dx else dx.coerceIn(-wb.left, 1f - wb.right)
                                                val cdy = if (latestIsInfiniteBoard) dy else dy.coerceIn(-wb.top, 1f - wb.bottom)
                                                WhiteboardModel.NormalizedBounds(
                                                    left = wb.left + cdx,
                                                    top = wb.top + cdy,
                                                    right = wb.right + cdx,
                                                    bottom = wb.bottom + cdy
                                                )
                                            } else {
                                                val minSpan = 0.04f
                                                val nLeft = when (handle) {
                                                    WhiteboardModel.SelectionHandle.TOP_LEFT, WhiteboardModel.SelectionHandle.BOTTOM_LEFT ->
                                                        if (latestIsInfiniteBoard) minOf(wb.left + dx, wb.right - minSpan)
                                                        else (wb.left + dx).coerceIn(0f, wb.right - minSpan)
                                                    else -> wb.left
                                                }
                                                val nRight = when (handle) {
                                                    WhiteboardModel.SelectionHandle.TOP_RIGHT, WhiteboardModel.SelectionHandle.BOTTOM_RIGHT ->
                                                        if (latestIsInfiniteBoard) maxOf(wb.right + dx, wb.left + minSpan)
                                                        else (wb.right + dx).coerceIn(wb.left + minSpan, 1f)
                                                    else -> wb.right
                                                }
                                                val nTop = when (handle) {
                                                    WhiteboardModel.SelectionHandle.TOP_LEFT, WhiteboardModel.SelectionHandle.TOP_RIGHT ->
                                                        if (latestIsInfiniteBoard) minOf(wb.top + dy, wb.bottom - minSpan)
                                                        else (wb.top + dy).coerceIn(0f, wb.bottom - minSpan)
                                                    else -> wb.top
                                                }
                                                val nBottom = when (handle) {
                                                    WhiteboardModel.SelectionHandle.BOTTOM_LEFT, WhiteboardModel.SelectionHandle.BOTTOM_RIGHT ->
                                                        if (latestIsInfiniteBoard) maxOf(wb.bottom + dy, wb.top + minSpan)
                                                        else (wb.bottom + dy).coerceIn(wb.top + minSpan, 1f)
                                                    else -> wb.bottom
                                                }
                                                WhiteboardModel.NormalizedBounds(nLeft, nTop, nRight, nBottom)
                                            }
                                            pointerState.lassoWorkingBounds = updatedBounds
                                            pointerState.lassoPrevNorm = curNorm
                                            lassoLiveLeft = updatedBounds.left
                                            lassoLiveTop = updatedBounds.top
                                            lassoLiveRight = updatedBounds.right
                                            lassoLiveBottom = updatedBounds.bottom
                                            lassoHasPendingTransform = true
                                            lassoOverlayTick++
                                        }
                                    }

                                    StudioGestureMode.SINGLE_ITEM_DRAG -> {
                                        val pIdx = event.findPointerIndex(pointerState.activePointerId)
                                        val handle = pointerState.singleHandle
                                        val curStroke = pointerState.singleWorking
                                        if (pIdx >= 0 && handle != null && curStroke != null) {
                                            var curNorm = mapScreenPoint(event.getX(pIdx), event.getY(pIdx))
                                            if (latestGridSnap) {
                                                val (sx, sy) = gridNormalizedStep(latestGridMode, cw, ch, density.density)
                                                curNorm = snapPointToGrid(curNorm, sx, sy, latestIsInfiniteBoard)
                                            }
                                            val updated = WhiteboardModel.transformStrokeByHandle(
                                                stroke = curStroke,
                                                handle = handle,
                                                deltaX = curNorm.x - pointerState.singlePrevNorm.x,
                                                deltaY = curNorm.y - pointerState.singlePrevNorm.y,
                                                unrestricted = latestIsInfiniteBoard
                                            )
                                            pointerState.singleWorking = updated
                                            pointerState.singlePrevNorm = curNorm
                                            activeHandlePreview = updated
                                            liveStrokeTick++
                                        }
                                    }

                                    StudioGestureMode.INK_DRAW -> {
                                        val pIdx = event.findPointerIndex(pointerState.activePointerId)
                                        if (pIdx >= 0) {
                                            // Extract ALL sub-frame batched MotionEvent samples before current sample
                                            val historySize = event.historySize
                                            for (h in 0 until historySize) {
                                                processInkSample(
                                                    sx = event.getHistoricalX(pIdx, h),
                                                    sy = event.getHistoricalY(pIdx, h),
                                                    pressure = event.getHistoricalPressure(pIdx, h),
                                                    tilt = event.getHistoricalAxisValue(MotionEvent.AXIS_TILT, pIdx, h),
                                                    eventTimeMs = event.getHistoricalEventTime(h),
                                                    isFinalSample = false
                                                )
                                            }
                                            processInkSample(
                                                sx = event.getX(pIdx),
                                                sy = event.getY(pIdx),
                                                pressure = event.getPressure(pIdx),
                                                tilt = event.getAxisValue(MotionEvent.AXIS_TILT, pIdx),
                                                eventTimeMs = event.eventTime,
                                                isFinalSample = true
                                            )
                                            liveStrokeTick++
                                        }
                                    }

                                    StudioGestureMode.NONE -> Unit
                                }
                                return@pointerInteropFilter true
                            }

                            MotionEvent.ACTION_POINTER_UP -> {
                                val upIdx = event.actionIndex
                                val upId = event.getPointerId(upIdx)
                                pointerState.palmRejectedIds.remove(upId)

                                if (upId == pointerState.activePointerId) {
                                    if (isFlagCanceled) {
                                        abortActiveCanvasGesture()
                                    } else {
                                        when (pointerState.mode) {
                                            StudioGestureMode.INK_DRAW -> {
                                                isCanvasDrawing = false
                                                finishInkDrawingGesture(event)
                                            }
                                            StudioGestureMode.LASSO_GROUP_DRAG -> commitLassoOverlayToModel(true)
                                            StudioGestureMode.SINGLE_ITEM_DRAG -> {
                                                pointerState.singleWorking?.let(onUpdateStroke)
                                                activeSingleDragId = null
                                                activeHandlePreview = null
                                            }
                                            else -> Unit
                                        }
                                        pointerState.activePointerId = -1
                                        pointerState.activePointerIsStylus = false
                                        pointerState.mode = StudioGestureMode.NONE
                                    }
                                    return@pointerInteropFilter true
                                }

                                if (pointerState.mode == StudioGestureMode.MULTI_TRANSFORM) {
                                    // Re-anchor centroid/span if 2+ non-palm pointers remain
                                    var idxA = -1
                                    var idxB = -1
                                    for (i in 0 until event.pointerCount) {
                                        if (i != upIdx && event.getPointerId(i) !in pointerState.palmRejectedIds) {
                                            if (idxA < 0) idxA = i else if (idxB < 0) idxB = i
                                        }
                                    }
                                    if (idxA >= 0 && idxB >= 0) {
                                        pointerState.multiPrevCentroid = Offset(
                                            (event.getX(idxA) + event.getX(idxB)) * 0.5f,
                                            (event.getY(idxA) + event.getY(idxB)) * 0.5f
                                        )
                                        pointerState.multiPrevSpan = kotlin.math.hypot(
                                            (event.getX(idxB) - event.getX(idxA)).toDouble(),
                                            (event.getY(idxB) - event.getY(idxA)).toDouble()
                                        ).toFloat()
                                    }
                                }
                                return@pointerInteropFilter true
                            }

                            MotionEvent.ACTION_UP -> {
                                pointerState.palmRejectedIds.clear()
                                disallowIntercept.invoke(false)
                                isCanvasDrawing = false
                                if (isFlagCanceled) {
                                    abortActiveCanvasGesture()
                                    return@pointerInteropFilter true
                                }
                                when (pointerState.mode) {
                                    StudioGestureMode.MULTI_TRANSFORM -> {
                                        val spanDrift = kotlin.math.abs(pointerState.multiPrevSpan - pointerState.multiStartSpan)
                                        if (!pointerState.suppressMultiTapUndoRedo &&
                                            pointerState.multiMovedPx < 28f &&
                                            spanDrift < 28f &&
                                            (event.eventTime - pointerState.multiStartMs) < 320L
                                        ) {
                                            if (pointerState.multiMaxPointers == 2) {
                                                handleStudioUndo()
                                                gestureToastText = "Undo ↶"
                                            } else if (pointerState.multiMaxPointers >= 3) {
                                                handleStudioRedo()
                                                gestureToastText = "Redo ↷"
                                            }
                                        }
                                        pointerState.suppressMultiTapUndoRedo = false
                                    }
                                    StudioGestureMode.LASSO_GROUP_DRAG -> {
                                        commitLassoOverlayToModel(true)
                                    }
                                    StudioGestureMode.SINGLE_ITEM_DRAG -> {
                                        pointerState.singleWorking?.let(onUpdateStroke)
                                        activeSingleDragId = null
                                        activeHandlePreview = null
                                    }
                                    StudioGestureMode.INK_DRAW -> {
                                        val upIdx = event.findPointerIndex(pointerState.activePointerId)
                                        if (upIdx >= 0) {
                                            processInkSample(
                                                sx = event.getX(upIdx),
                                                sy = event.getY(upIdx),
                                                pressure = event.getPressure(upIdx),
                                                tilt = event.getAxisValue(MotionEvent.AXIS_TILT, upIdx),
                                                eventTimeMs = event.eventTime,
                                                isFinalSample = true
                                            )
                                            liveStrokeTick++
                                        }
                                        finishInkDrawingGesture(event)
                                    }
                                    else -> Unit
                                }
                                pointerState.activePointerId = -1
                                pointerState.activePointerIsStylus = false
                                pointerState.isErasingGesture = false
                                pointerState.activeRulerEdgeSign = null
                                pointerState.mode = StudioGestureMode.NONE
                                return@pointerInteropFilter true
                            }

                            else -> return@pointerInteropFilter false
                        }
                    }
            ) {
                // Layer 1: Baked committed strokes + grid (1:1 screen pixel blit; zero re-execution during live draw/lasso move)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (isInfiniteBoard && !viewportSettled) {
                        val w = size.width
                        val h = size.height
                        val z = wbState.zoomScale.coerceAtLeast(0.25f)
                        val previewBounds = WhiteboardModel.overscannedWorldViewportBounds(
                            canvasWidthPx = w,
                            canvasHeightPx = h,
                            zoomScale = z,
                            panOffsetX = wbState.panOffsetX,
                            panOffsetY = wbState.panOffsetY,
                            screenOverscanFraction = 0f
                        )
                        withTransform({
                            translate(left = wbState.panOffsetX, top = wbState.panOffsetY)
                            scale(scaleX = z, scaleY = z, pivot = Offset(w * 0.5f, h * 0.5f))
                        }) {
                            for (stroke in wbState.personalStrokes) {
                                if (!WhiteboardModel.isStrokeVisibleInViewport(stroke, previewBounds.left, previewBounds.top, previewBounds.right, previewBounds.bottom)) continue
                                val base = if (stroke.isEraser) paperBgColor else Color(WhiteboardModel.calibrateInkColorForPaper(stroke.colorArgb, isLightPaper))
                                val previewColor = base.copy(alpha = (stroke.alpha * 0.72f).coerceIn(0.08f, 0.82f))
                                if (stroke.shape == "text" || stroke.shape == "photo") {
                                    val b = WhiteboardModel.computeStrokeBounds(stroke) ?: continue
                                    val left = b.minX * w
                                    val top = b.minY * h
                                    val right = b.maxX * w
                                    val bottom = b.maxY * h
                                    drawRect(previewColor, Offset(left, top), Size((right - left).coerceAtLeast(4f), (bottom - top).coerceAtLeast(4f)), style = Stroke(width = 1.5f))
                                } else if (stroke.shape != "freehand") {
                                    renderStudioStroke(
                                        strokeId = stroke.id, pts = stroke.points, color = previewColor,
                                        width = stroke.thickness, shape = stroke.shape, isDashed = stroke.isDashed,
                                        text = stroke.text, imageUri = stroke.imageUri, pointWidths = emptyList(),
                                        penStyleId = stroke.penStyle, w = w, h = h, textMeasurer = textMeasurer,
                                        textPaint = textPaint, reusablePath = reusablePath, densityScale = density.density,
                                        photoBitmaps = photoBitmaps, revealedItemIds = revealSnapshot,
                                        recallViewEnabled = recallViewEnabled
                                    )
                                } else {
                                    val pts = stroke.points
                                    if (pts.isEmpty()) continue
                                    val path = Path().apply { moveTo(pts.first().x * w, pts.first().y * h) }
                                    val stride = (pts.size / 32).coerceAtLeast(1)
                                    var index = stride
                                    while (index < pts.size) {
                                        path.lineTo(pts[index].x * w, pts[index].y * h)
                                        index += stride
                                    }
                                    if (pts.size > 1 && (pts.size - 1) % stride != 0) path.lineTo(pts.last().x * w, pts.last().y * h)
                                    drawPath(path, previewColor, style = Stroke(width = (stroke.thickness * 0.72f).coerceAtLeast(0.75f), cap = StrokeCap.Round, join = StrokeJoin.Round))
                                }
                            }
                        }
                    } else if (bakedCommittedBitmap != null) {
                        val ratio = wbState.zoomScale / bakedZoom.coerceAtLeast(0.25f)
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        withTransform({
                            translate(
                                left = cx * (1f - ratio) + wbState.panOffsetX - ratio * bakedPanX - if (isInfiniteBoard) ratio * size.width * 0.25f else 0f,
                                top = cy * (1f - ratio) + wbState.panOffsetY - ratio * bakedPanY - if (isInfiniteBoard) ratio * size.height * 0.25f else 0f
                            )
                            scale(ratio, ratio, pivot = Offset.Zero)
                        }) { drawImage(bakedCommittedBitmap) }
                    }
                }

                // Layer 2: Zero-alloc active ink overlay, live Lasso transform matrix, handles, viewfinder, lasers, ruler
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    @Suppress("UNUSED_VARIABLE")
                    val activeDrawTick = liveStrokeTick
                    @Suppress("UNUSED_VARIABLE")
                    val activeLassoTick = lassoOverlayTick

                    withTransform({
                        translate(left = wbState.panOffsetX, top = wbState.panOffsetY)
                        scale(scaleX = wbState.zoomScale, scaleY = wbState.zoomScale, pivot = Offset(w * 0.5f, h * 0.5f))
                    }) {
                        drawNotebookGrid(
                            gridMode = wbState.gridMode,
                            paperColor = paperBgColor,
                            zoomScale = wbState.zoomScale,
                            minZoom = minZoom,
                            maxZoom = maxZoom,
                            panOffsetX = wbState.panOffsetX,
                            panOffsetY = wbState.panOffsetY
                        )
                        eraserCursorNorm?.let { ep ->
                            val rPx = ((0.014f + wbState.strokeThickness * 0.0022f) * minOf(w, h)).coerceIn(10f, 48f)
                            val nc = drawContext.canvas.nativeCanvas
                            liveNativePaint.pathEffect = null
                            liveNativePaint.style = android.graphics.Paint.Style.FILL
                            liveNativePaint.color = paperBgColor.copy(alpha = 0.72f).toArgb()
                            nc.drawCircle(ep.x * w, ep.y * h, rPx, liveNativePaint)
                            liveNativePaint.style = android.graphics.Paint.Style.STROKE
                            liveNativePaint.strokeWidth = 1.8f
                            liveNativePaint.color = CrimsonAlert.copy(alpha = 0.85f).toArgb()
                            nc.drawCircle(ep.x * w, ep.y * h, rPx, liveNativePaint)
                        }

                        // Live Lasso Group Selection Overlay (live transform matrix + color preview, ZERO bitmap re-bake)
                        if (lassoSelectedStrokes.isNotEmpty() && lassoAnchorBounds != null) {
                            val anchor = lassoAnchorBounds
                            val oldW = (anchor.right - anchor.left).coerceAtLeast(0.001f)
                            val oldH = (anchor.bottom - anchor.top).coerceAtLeast(0.001f)
                            val newW = (lassoLiveRight - lassoLiveLeft).coerceAtLeast(0.001f)
                            val newH = (lassoLiveBottom - lassoLiveTop).coerceAtLeast(0.001f)
                            val sx = newW / oldW
                            val sy = newH / oldH
                            withTransform({
                                translate(left = lassoLiveLeft * w, top = lassoLiveTop * h)
                                scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero)
                                translate(left = -anchor.left * w, top = -anchor.top * h)
                            }) {
                                for (stroke in lassoSelectedStrokes) {
                                    val base = lassoPreviewColorArgb?.let { Color(it) }
                                        ?: if (stroke.isEraser) paperBgColor else Color(stroke.colorArgb)
                                    val color = base.copy(alpha = stroke.alpha.coerceIn(0.1f, 1f))
                                    renderStudioStroke(
                                        strokeId = stroke.id,
                                        pts = stroke.points,
                                        color = color,
                                        width = stroke.thickness,
                                        shape = stroke.shape,
                                        isDashed = stroke.isDashed,
                                        text = stroke.text,
                                        imageUri = stroke.imageUri,
                                        pointWidths = stroke.pointWidths,
                                        penStyleId = stroke.penStyle,
                                        w = w,
                                        h = h,
                                        textMeasurer = textMeasurer,
                                        textPaint = textPaint,
                                        reusablePath = reusablePath,
                                        densityScale = density.density,
                                        photoBitmaps = photoBitmaps,
                                        revealedItemIds = revealSnapshot,
                                        recallViewEnabled = recallViewEnabled
                                    )
                                }
                            }
                        }

                        // Single-item dragged item live vector preview
                        val draggedSingle = if (activeSingleDragId != null) activeHandlePreview else null
                        if (draggedSingle != null) {
                            val base = if (draggedSingle.isEraser) paperBgColor else Color(draggedSingle.colorArgb)
                            renderStudioStroke(
                                strokeId = draggedSingle.id,
                                pts = draggedSingle.points,
                                color = base.copy(alpha = draggedSingle.alpha.coerceIn(0.1f, 1f)),
                                width = draggedSingle.thickness,
                                shape = draggedSingle.shape,
                                isDashed = draggedSingle.isDashed,
                                text = draggedSingle.text,
                                imageUri = draggedSingle.imageUri,
                                pointWidths = draggedSingle.pointWidths,
                                penStyleId = draggedSingle.penStyle,
                                w = w,
                                h = h,
                                textMeasurer = textMeasurer,
                                textPaint = textPaint,
                                reusablePath = reusablePath,
                                densityScale = density.density,
                                photoBitmaps = photoBitmaps,
                                revealedItemIds = revealSnapshot,
                                recallViewEnabled = recallViewEnabled
                            )
                        }

                        // Live Active Stroke / Hold-to-Snap / Lasso (Zero-Allocation Native Path + Paint)
                        val activeHoldSnap = holdSnapPreview
                        if (activeHoldSnap != null && wbState.tool == WhiteboardTool.PEN) {
                            renderStudioStroke(
                                strokeId = "hold_snap_preview",
                                pts = activeHoldSnap.second,
                                color = Color(wbState.selectedColorArgb),
                                width = wbState.strokeThickness,
                                shape = activeHoldSnap.first,
                                isDashed = false,
                                text = "",
                                imageUri = "",
                                pointWidths = emptyList(),
                                penStyleId = wbState.penStyle.id,
                                w = w,
                                h = h,
                                textMeasurer = textMeasurer,
                                textPaint = textPaint,
                                reusablePath = reusablePath,
                                densityScale = density.density,
                                photoBitmaps = photoBitmaps,
                                revealedItemIds = revealSnapshot,
                                recallViewEnabled = recallViewEnabled
                            )
                        } else if (livePointsBuffer.isNotEmpty()) {
                            val isLasso = wbState.tool == WhiteboardTool.LASSO || pointerState.barrelLasso
                            val isHi = !isLasso && wbState.tool == WhiteboardTool.HIGHLIGHTER
                            val isEr = !isLasso && wbState.tool == WhiteboardTool.ERASER
                            val previewColor = when {
                                isLasso -> palette.primaryBright
                                isEr -> paperBgColor
                                else -> Color(wbState.selectedColorArgb)
                            }.copy(alpha = if (isHi) 0.42f else 1f)
                            val previewWidth = when {
                                isEr -> (wbState.strokeThickness * 3.0f).coerceIn(10f, 56f)
                                isHi -> (wbState.strokeThickness * 2.2f).coerceIn(6f, 48f)
                                else -> wbState.strokeThickness
                            }
                            val activeShape = when (wbState.tool) {
                                WhiteboardTool.LINE -> "line"
                                WhiteboardTool.DASHED_LINE -> "dashed_line"
                                WhiteboardTool.ARROW -> "arrow"
                                WhiteboardTool.RECTANGLE -> "rectangle"
                                WhiteboardTool.CIRCLE -> "circle"
                                WhiteboardTool.TRIANGLE -> "triangle"
                                WhiteboardTool.ELLIPSE -> "ellipse"
                                WhiteboardTool.CLOZE -> "cloze"
                                else -> "freehand"
                            }
                            drawLiveStrokeZeroAlloc(
                                pts = livePointsBuffer,
                                widths = if (!isLasso && wbState.tool == WhiteboardTool.PEN) liveWidthsBuffer else emptyList(),
                                color = previewColor,
                                width = previewWidth,
                                shape = activeShape,
                                isDashed = wbState.tool == WhiteboardTool.DASHED_LINE,
                                penStyleId = wbState.penStyle.id,
                                isLasso = isLasso,
                                canvasW = w,
                                canvasH = h,
                                nativePath = liveNativePath,
                                nativePaint = liveNativePaint,
                                haloPaint = liveHaloPaint,
                                lassoDashEffect = liveLassoDashEffect,
                                strokeDashEffect = liveStrokeDashEffect
                            )
                        }

                        // Unified Lasso Group Bounding Box OR Single-Item Bounding Box
                        val groupBounds = if (lassoSelectedStrokes.isNotEmpty() && lassoAnchorBounds != null) {
                            WhiteboardModel.NormalizedBounds(
                                lassoLiveLeft,
                                lassoLiveTop,
                                lassoLiveRight,
                                lassoLiveBottom
                            )
                        } else null
                        val selectedStroke = activeHandlePreview
                            ?: wbState.personalStrokes.firstOrNull { it.id == selectedStrokeId }
                        val selBounds = groupBounds ?: selectedStroke?.let { WhiteboardModel.strokeBounds(it) }
                        if (selBounds != null) {
                            val bx = selBounds.left * w
                            val by = selBounds.top * h
                            val bw = ((selBounds.right - selBounds.left) * w).coerceAtLeast(12f)
                            val bh = ((selBounds.bottom - selBounds.top) * h).coerceAtLeast(12f)
                            drawRect(
                                color = palette.primaryBright.copy(alpha = 0.85f),
                                topLeft = Offset(bx, by),
                                size = Size(bw, bh),
                                style = Stroke(width = 2f / wbState.zoomScale.coerceIn(0.5f, 4f), pathEffect = selectionDash)
                            )
                            val handleRadius = (12.dp.toPx() / wbState.zoomScale.coerceIn(0.5f, 4f)).coerceIn(12.dp.toPx(), 24.dp.toPx())
                            val handleInk = if (paperBgColor.luminance() > 0.5f) Color(0xFF172554) else Color.White
                            val corners = listOf(
                                Offset(bx, by),
                                Offset(bx + bw, by),
                                Offset(bx, by + bh),
                                Offset(bx + bw, by + bh)
                            )
                            corners.forEach { pt ->
                                drawCircle(handleInk, radius = handleRadius, center = pt)
                                drawCircle(palette.primaryBright, radius = handleRadius, center = pt, style = Stroke(2.2f))
                            }
                            val centerPt = Offset(bx + bw * 0.5f, by + bh * 0.5f)
                            drawCircle(palette.secondary.copy(alpha = 0.25f), radius = handleRadius * 1.4f, center = centerPt)
                            drawCircle(palette.secondary, radius = handleRadius * 0.85f, center = centerPt)
                        }

                        // Noteshelf / GoodNotes Close-Up Zoom Viewfinder Frame on Page
                        if (zoomWindowEnabled) {
                            val vx = zoomViewfinder.left * w
                            val vy = zoomViewfinder.top * h
                            val vw = zoomViewfinder.width * w
                            val vh = zoomViewfinder.height * h
                            val invZ = 1f / wbState.zoomScale.coerceIn(0.5f, 4f)
                            drawRect(
                                color = palette.primaryBright.copy(alpha = 0.08f),
                                topLeft = Offset(vx, vy),
                                size = Size(vw, vh)
                            )
                            if (zoomAutoAdvance) {
                                drawRect(
                                    color = palette.secondary.copy(alpha = 0.12f),
                                    topLeft = Offset(vx + vw * 0.75f, vy),
                                    size = Size(vw * 0.25f, vh)
                                )
                                drawLine(
                                    color = palette.secondary.copy(alpha = 0.65f),
                                    start = Offset(vx + vw * 0.75f, vy),
                                    end = Offset(vx + vw * 0.75f, vy + vh),
                                    strokeWidth = 1.6f * invZ,
                                    pathEffect = selectionDash
                                )
                            }
                            drawRect(
                                color = palette.primaryBright.copy(alpha = 0.94f),
                                topLeft = Offset(vx, vy),
                                size = Size(vw, vh),
                                style = Stroke(width = 2.4f * invZ)
                            )
                            val vfR = (6.5.dp.toPx() * invZ).coerceIn(4f, 13f)
                            listOf(
                                Offset(vx, vy),
                                Offset(vx + vw, vy),
                                Offset(vx, vy + vh)
                            ).forEach { pt ->
                                drawCircle(Color.White, radius = vfR * 0.72f, center = pt)
                                drawCircle(palette.primaryBright, radius = vfR, center = pt, style = Stroke(2.2f))
                            }
                            val br = Offset(vx + vw, vy + vh)
                            drawCircle(palette.secondary, radius = vfR * 1.25f, center = br)
                            drawCircle(Color.White, radius = vfR * 0.65f, center = br)
                        }

                        for (pulse in uiState.laserPulses) {
                            drawCircle(Color(pulse.colorArgb).copy(alpha = 0.25f), 22f, Offset(pulse.x * w, pulse.y * h))
                            drawCircle(Color(pulse.colorArgb), 8f, Offset(pulse.x * w, pulse.y * h))
                        }
                    }

                    if (rulerState.enabled) {
                        drawCanvasRulerOverlay(
                            ruler = rulerState,
                            textMeasurer = textMeasurer,
                            primaryBright = palette.primaryBright,
                            isLightPaper = isLightPaper
                        )
                    }
                }
            }

            equationSuggestion?.let { suggestion ->
                var chipSize by remember { mutableStateOf(IntSize(108, 48)) }
                val rawChipX = canvasSize.width * 0.5f + (suggestion.anchor.x - 0.5f) * canvasSize.width * wbState.zoomScale + wbState.panOffsetX
                val rawChipY = canvasSize.height * 0.5f + (suggestion.anchor.y - 0.5f) * canvasSize.height * wbState.zoomScale + wbState.panOffsetY
                val maxChipX = (canvasSize.width - chipSize.width - 8).coerceAtLeast(8)
                val maxChipY = (canvasSize.height - chipSize.height - 8).coerceAtLeast(8)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .onSizeChanged { chipSize = it }
                        .offset {
                            IntOffset(
                                rawChipX.roundToInt().coerceIn(8, maxChipX),
                                rawChipY.roundToInt().coerceIn(8, maxChipY)
                            )
                        }
                        .zIndex(12f)
                        .clip(RoundedCornerShape(50))
                        .background(palette.primaryDim.copy(alpha = 0.96f))
                        .border(1.5.dp, palette.primaryBright, RoundedCornerShape(50))
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .clickable {
                            onCommitText(suggestion.anchor.x, suggestion.anchor.y, "= ${suggestion.answer}")
                            equationSuggestion = null
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("= ${suggestion.answer}", color = palette.primaryBright, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }

            val showMinimapOverlay = if (isImmersiveFullscreen) showFullscreenMinimap else isInfiniteBoard
            if (showMinimapOverlay) {
                InfiniteCanvasMinimap(
                    strokes = wbState.personalStrokes,
                    zoomScale = wbState.zoomScale,
                    panOffsetX = wbState.panOffsetX,
                    panOffsetY = wbState.panOffsetY,
                    canvasSize = canvasSize,
                    onFitView = {
                        val (fitZ, fitPx, fitPy) = WhiteboardModel.fitViewToStrokes(
                            strokes = wbState.personalStrokes,
                            canvasWidth = canvasSize.width.toFloat(),
                            canvasHeight = canvasSize.height.toFloat(),
                            minZoom = minZoom,
                            maxZoom = maxZoom
                        )
                        onZoomPan(fitZ, fitPx, fitPy)
                    },
                    onResetView = onResetZoom,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 10.dp, bottom = if (isImmersiveFullscreen) 68.dp else 10.dp)
                )
            }

            if (isImmersiveFullscreen) {
                ImmersiveFloatingPenPill(
                    activeTool = wbState.tool,
                    penStyle = wbState.penStyle,
                    selectedColorArgb = wbState.selectedColorArgb,
                    strokeThickness = wbState.strokeThickness,
                    canUndo = wbState.canUndo || lassoPreviewColorArgb != null,
                    canRedo = wbState.canRedo,
                    paletteColors = (paletteColors + wbState.customColorSwatches).distinct(),
                    gridMode = wbState.gridMode,
                    gridSnapEnabled = gridSnapEnabled,
                    zoomWindowEnabled = zoomWindowEnabled,
                    showMinimap = showFullscreenMinimap,
                    rulerEnabled = rulerState.enabled,
                    isCanvasDrawing = isCanvasDrawing,
                    onSelectTool = onSelectTool,
                    onCyclePenStyle = {
                        val styles = PenStyle.entries
                        val currentIdx = styles.indexOf(wbState.penStyle).coerceAtLeast(0)
                        val nextStyle = styles[(currentIdx + 1) % styles.size]
                        if (attachedVm != null) {
                            attachedVm.setPenStyle(nextStyle)
                        } else {
                            onSelectTool(WhiteboardTool.PEN)
                        }
                        gestureToastText = "Pen: ${nextStyle.label}"
                    },
                    onSelectColor = onSelectColor,
                    onSelectThickness = { t ->
                        if (attachedVm != null) {
                            attachedVm.setStrokeThickness(t)
                        } else {
                            onCycleThickness()
                        }
                    },
                    onUndo = handleStudioUndo,
                    onRedo = handleStudioRedo,
                    onCycleGrid = onCycleGrid,
                    onSelectGridMode = { gm ->
                        if (attachedVm != null) attachedVm.setWhiteboardGridMode(gm) else onSetGridMode(gm)
                    },
                    onToggleGridSnap = {
                        gridSnapEnabled = !gridSnapEnabled
                        gestureToastText = if (gridSnapEnabled) "Grid Snap ON" else "Grid Snap OFF"
                    },
                    onToggleZoomWindow = onToggleZoomWindow,
                    onToggleMinimap = { showFullscreenMinimap = !showFullscreenMinimap },
                    onToggleRuler = {
                        rulerState = rulerState.copy(
                            enabled = !rulerState.enabled,
                            halfThicknessPx = with(density) { 23.dp.toPx() }
                        )
                    },
                    onExitFullscreen = {
                        commitLassoOverlayToModel(true)
                        rulerState = rulerState.copy(enabled = false)
                        onToggleImmersiveFullscreen(false)
                    }
                )
            }

            // 2x Lecture Companion Quick-Capture Pill (opens Formula / Questions / Key Ideas drawers)
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xDD111521))
                    .border(1.dp, SlateBorder, RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                val lecMin = lectureElapsedSec / 60
                val lecSec = lectureElapsedSec % 60
                Text(
                    text = if (lectureCaptureRunning) "● %02d:%02d".format(lecMin, lecSec) else "▶ %02d:%02d".format(lecMin, lecSec),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (lectureCaptureRunning) EmeraldFocus else TextSecondary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { lectureCaptureRunning = !lectureCaptureRunning }
                )
                listOf("Formula" to "∑", "Question" to "?", "Key Idea" to "★").forEach { (tag, glyph) ->
                    val drawerOpenForTag = annotationsDrawerCategory == tag
                    val tagCount = wbState.personalStrokes.count {
                        it.text.contains("$glyph $tag", ignoreCase = true) ||
                            (tag == "Formula" && (it.shape == "cloze" || it.text.contains("∑")))
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (drawerOpenForTag) IndigoPrimary else IndigoDim.copy(alpha = 0.55f))
                            .clickable {
                                annotationsDrawerCategory = if (drawerOpenForTag) null else tag
                            }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (tagCount > 0) "$glyph $tag ($tagCount)" else "$glyph $tag",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (drawerOpenForTag) TextPrimary else IndigoBright,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Upgraded Slide-Over Formula / Questions / Key Ideas Drawer
            AnimatedVisibility(
                visible = annotationsDrawerCategory != null,
                enter = slideInHorizontally(
                    initialOffsetX = { it },
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(),
                exit = slideOutHorizontally(
                    targetOffsetX = { it },
                    animationSpec = spring(stiffness = Spring.StiffnessMedium)
                ) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(top = 44.dp, end = 6.dp, bottom = 6.dp)
            ) {
                val activeCat = annotationsDrawerCategory ?: "Formula"
                val activeGlyph = when (activeCat) {
                    "Question" -> "?"
                    "Key Idea" -> "★"
                    else -> "∑"
                }
                val taggedItems = wbState.personalStrokes.filter { s ->
                    s.text.isNotBlank() && (
                        s.text.contains("$activeGlyph $activeCat", ignoreCase = true) ||
                            (activeCat == "Formula" && (s.shape == "cloze" || s.text.contains("\\") || s.text.contains("="))) ||
                            (activeCat == "Question" && s.text.contains("?")) ||
                            (activeCat == "Key Idea" && (s.shape == "mindmap_hub" || s.shape == "mindmap_branch" || s.text.contains("★")))
                        )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surface.copy(alpha = 0.97f))
                        .border(1.2.dp, IndigoBright.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("Formula" to "∑", "Question" to "?", "Key Idea" to "★").forEach { (cat, glyph) ->
                                val selected = activeCat == cat
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (selected) IndigoPrimary else SlateElevated)
                                        .clickable { annotationsDrawerCategory = cat }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "$glyph $cat",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) TextPrimary else palette.textSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                        IconButton(onClick = { annotationsDrawerCategory = null }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close Drawer", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(IndigoDim.copy(alpha = 0.65f))
                                .border(1.dp, IndigoBright.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .clickable {
                                    val lecMin = lectureElapsedSec / 60
                                    val lecSec = lectureElapsedSec % 60
                                    pendingTextInput = "[%02d:%02d] %s %s: ".format(lecMin, lecSec, activeGlyph, activeCat)
                                    pendingTextNorm = NormalizedPoint(0.10f, (0.18f + (wbState.personalStrokes.count { it.shape == "text" } % 6) * 0.11f).coerceAtMost(0.86f))
                                    showTextDialog = true
                                }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+ Add $activeCat", style = MaterialTheme.typography.labelSmall, color = IndigoBright, fontWeight = FontWeight.Bold)
                        }
                        if (taggedItems.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AmberDim.copy(alpha = 0.5f))
                                    .border(1.dp, AmberStreak.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                    .clickable {
                                        val deckBuilt = RevisionDeckStore.createFlashcardsFromNotebookElements(context, uiState.selectedFolder, taggedItems)
                                        onLaunchFlashcards(deckBuilt)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Flashcards", style = MaterialTheme.typography.labelSmall, color = AmberStreak, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (taggedItems.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No $activeCat items on this page yet.\nTap + Add $activeCat to capture with timestamp.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(taggedItems, key = { it.id }) { item ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.elevated)
                                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                                        .clickable {
                                            selectedStrokeId = item.id
                                            annotationsDrawerCategory = null
                                        }
                                        .padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = item.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "Pin to Strip",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = IndigoBright,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.clickable {
                                                onSetPinnedFormula(item.text)
                                                formulaStripExpanded = true
                                                gestureToastText = "Pinned to Strip"
                                            }
                                        )
                                        Text(
                                            text = "Select on Page",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldFocus,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.clickable {
                                                selectedStrokeId = item.id
                                                annotationsDrawerCategory = null
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Selected DPP / Photo OCR Action Pill
            val selectedPhotoStroke = wbState.personalStrokes.firstOrNull {
                it.id == selectedStrokeId && it.shape == "photo" && it.imageUri.isNotBlank()
            }
            AnimatedVisibility(
                visible = selectedPhotoStroke != null && lassoSelectedIds.isEmpty(),
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
            ) {
                selectedPhotoStroke?.let { photo ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.surface.copy(alpha = 0.94f))
                            .border(1.dp, EmeraldFocus.copy(alpha = 0.7f), RoundedCornerShape(50))
                            .clickable { attachedVm?.recognizeDppImageOcr(photo.imageUri) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "OCR Extract Text",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldFocus,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Minimized Floating Zoom Window Pill
            AnimatedVisibility(
                visible = showTabletOnlyTools && zoomWindowEnabled && zoomWindowMinimized,
                enter = fadeIn() + scaleIn(initialScale = 0.9f),
                exit = fadeOut() + scaleOut(targetScale = 0.9f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.surface.copy(alpha = 0.96f))
                        .border(1.2.dp, palette.primaryBright.copy(alpha = 0.75f), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Zoom ${String.format(Locale.US, "%.1f×", zoomDockScale)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primaryBright,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Next ↵",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable {
                            onUpdateZoomViewfinder(WhiteboardModel.advanceZoomViewfinderNextLine(zoomViewfinder, unrestricted = isInfiniteBoard))
                        }
                    )
                    Text(
                        text = "Expand ▴",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldFocus,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { attachedVm?.toggleZoomWindowMinimized() }
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Zoom Window",
                        tint = palette.textSecondary,
                        modifier = Modifier
                            .size(15.dp)
                            .clickable { onToggleZoomWindow() }
                    )
                }
            }

            // Subtle Multi-Finger Undo/Redo & Hold-to-Snap Gesture Pill
            AnimatedVisibility(
                visible = gestureToastText != null,
                enter = fadeIn() + scaleIn(initialScale = 0.9f),
                exit = fadeOut() + scaleOut(targetScale = 0.9f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xE6111521))
                        .border(1.dp, palette.primaryBright.copy(alpha = 0.65f), RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = gestureToastText.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primaryBright,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Contextual Lasso Group Recolor, Ink → Text & Flag-Mistake Bar
            AnimatedVisibility(
                visible = lassoSelectedIds.isNotEmpty(),
                enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)) + slideInVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) { it / 2 },
                exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(8.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (showLassoMistakePicker) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.surface.copy(alpha = 0.96f))
                                .border(1.dp, AmberStreak.copy(alpha = 0.7f), RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                MistakeErrorClass.CONCEPT,
                                MistakeErrorClass.ALGEBRA,
                                MistakeErrorClass.UNITS,
                                MistakeErrorClass.MISREAD
                            ).forEach { errClass ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(AmberDim.copy(alpha = 0.55f))
                                        .clickable {
                                            commitLassoOverlayToModel(true)
                                            val targets = wbState.personalStrokes.filter { it.id in lassoSelectedIds }
                                            onFlagLassoMistake(errClass, targets)
                                            showLassoMistakePicker = false
                                            lassoSelectedIds = emptySet()
                                            gestureToastText = "Flagged ${errClass.label} → Flashcard"
                                        }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = errClass.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberStreak,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.surface.copy(alpha = 0.94f))
                            .border(1.dp, palette.primaryBright.copy(alpha = 0.6f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${lassoSelectedIds.size} sel",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        paletteColors.forEach { argb ->
                            val swatchSelected = lassoPreviewColorArgb == argb
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(if (swatchSelected) 2.dp else 1.dp, if (swatchSelected) IndigoBright else palette.border, CircleShape)
                                    .clickable {
                                        lassoPreviewColorArgb = argb
                                        lassoOverlayTick++
                                    }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(IndigoDim.copy(alpha = 0.7f))
                                .border(1.dp, IndigoBright.copy(alpha = 0.65f), RoundedCornerShape(50))
                                .clickable {
                                    commitLassoOverlayToModel(true)
                                    val ids = lassoSelectedIds
                                    if (attachedVm != null) {
                                        attachedVm.recognizeInkToText(canvasSize.width.toFloat(), canvasSize.height.toFloat(), ids)
                                    } else {
                                        onRecognizeInk(canvasSize.width.toFloat(), canvasSize.height.toFloat())
                                    }
                                    lassoSelectedIds = emptySet()
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Ink → Text",
                                style = MaterialTheme.typography.labelSmall,
                                color = IndigoBright,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (showLassoMistakePicker) AmberDim else SlateElevated)
                                .border(1.dp, AmberStreak.copy(alpha = 0.65f), RoundedCornerShape(50))
                                .clickable { showLassoMistakePicker = !showLassoMistakePicker }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Flag Mistake",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberStreak,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primaryBright,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clickable {
                                    commitLassoOverlayToModel(true)
                                    lassoSelectedIds = emptySet()
                                    showLassoMistakePicker = false
                                }
                                .padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }

    val dockPointerState = remember { StudioCanvasPointerState() }
    val dockDisallowIntercept = remember { RequestDisallowInterceptTouchEvent() }
    val dockPalmWithStylusPx = with(density) { 36.dp.toPx() }
    val dockPalmFingerOnlyPx = with(density) { 78.dp.toPx() }
    val latestZoomDockSize by rememberUpdatedState(zoomDockSize)
    val latestDockTool by rememberUpdatedState(wbState.tool)
    val latestDockPenStyle by rememberUpdatedState(wbState.penStyle)
    val latestDockThickness by rememberUpdatedState(wbState.strokeThickness)
    val latestDockViewfinder by rememberUpdatedState(zoomViewfinder)
    val latestDockAutoAdvance by rememberUpdatedState(zoomAutoAdvance)
    val latestDockPalmGuard by rememberUpdatedState(palmGuardEnabled)

    val zoomDockComposable: @Composable (Modifier) -> Unit = { dockMod ->
        Column(
            modifier = dockMod
                .clip(RoundedCornerShape(14.dp))
                .background(palette.surface)
                .border(1.dp, palette.primaryBright.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (zoomDockScale == 2.5f) "Zoom Box 2.5×" else "Zoom Box ${String.format(Locale.US, "%.1f×", zoomDockScale)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primaryBright,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.primaryDim.copy(alpha = 0.6f))
                            .clickable {
                                val nextScale = when {
                                    zoomDockScale < 2.2f -> 2.5f
                                    zoomDockScale < 3.1f -> 3.5f
                                    else -> 2.0f
                                }
                                attachedVm?.setZoomDockScale(nextScale)
                                val nextW = (0.90f / nextScale).coerceIn(0.18f, 0.55f)
                                val nextH = (0.40f / nextScale).coerceIn(0.10f, 0.25f)
                                onUpdateZoomViewfinder(zoomViewfinder.copy(width = nextW, height = nextH))
                            }
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = "Nudge viewfinder left",
                        tint = palette.textSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable {
                                onUpdateZoomViewfinder(
                                    WhiteboardModel.transformZoomViewfinderByHandle(
                                        zoomViewfinder, WhiteboardModel.SelectionHandle.CENTER, -0.08f, 0f
                                    )
                                )
                            }
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Nudge viewfinder right",
                        tint = palette.textSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable {
                                onUpdateZoomViewfinder(
                                    WhiteboardModel.transformZoomViewfinderByHandle(
                                        zoomViewfinder, WhiteboardModel.SelectionHandle.CENTER, 0.08f, 0f
                                    )
                                )
                            }
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (zoomAutoAdvance) palette.secondaryDim else palette.elevated)
                            .border(1.dp, if (zoomAutoAdvance) palette.secondary else palette.border, RoundedCornerShape(50))
                            .clickable { onToggleZoomAutoAdvance() }
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (zoomAutoAdvance) "Auto → ON" else "Auto →",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (zoomAutoAdvance) palette.secondary else palette.textSecondary,
                            fontSize = 10.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.primaryDim)
                            .border(1.dp, palette.primaryBright.copy(alpha = 0.5f), RoundedCornerShape(50))
                            .clickable {
                                onUpdateZoomViewfinder(WhiteboardModel.advanceZoomViewfinderNextLine(zoomViewfinder, unrestricted = isInfiniteBoard))
                            }
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Next Line ↵",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primaryBright,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = "Minimize Zoom Window",
                        tint = palette.textSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { attachedVm?.toggleZoomWindowMinimized() }
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Zoom Window",
                        tint = palette.textSecondary,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { onToggleZoomWindow() }
                    )
                }
            }
            @OptIn(ExperimentalComposeUiApi::class)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clipToBounds()
                    .background(paperBgColor)
                    .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                    .onSizeChanged { zoomDockSize = it }
                    .motionEventSpy { ev ->
                        when (ev.actionMasked) {
                            MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> {
                                if ((0 until ev.pointerCount).any { isStylusToolType(ev.getToolType(it)) }) {
                                    dockPointerState.stylusHoverActive = true
                                    dockPointerState.lastStylusActivityMs = ev.eventTime
                                }
                            }
                            MotionEvent.ACTION_HOVER_EXIT -> {
                                dockPointerState.stylusHoverActive = false
                                dockPointerState.lastStylusActivityMs = ev.eventTime
                            }
                            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_MOVE -> {
                                if ((0 until ev.pointerCount).any { isStylusToolType(ev.getToolType(it)) }) {
                                    dockPointerState.stylusTouching = true
                                    dockPointerState.stylusHoverActive = false
                                    dockPointerState.lastStylusActivityMs = ev.eventTime
                                }
                            }
                            MotionEvent.ACTION_POINTER_UP -> {
                                val upIdx = ev.actionIndex
                                dockPointerState.stylusTouching = (0 until ev.pointerCount).any {
                                    it != upIdx && isStylusToolType(ev.getToolType(it))
                                }
                                dockPointerState.lastStylusActivityMs = ev.eventTime
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                dockPointerState.stylusTouching = false
                                dockPointerState.lastStylusActivityMs = ev.eventTime
                            }
                        }
                    }
                    .pointerInteropFilter(dockDisallowIntercept) { event ->
                        val action = event.actionMasked
                        if (action == MotionEvent.ACTION_HOVER_ENTER ||
                            action == MotionEvent.ACTION_HOVER_MOVE ||
                            action == MotionEvent.ACTION_HOVER_EXIT
                        ) {
                            return@pointerInteropFilter false
                        }
                        val dw = latestZoomDockSize.width.toFloat().coerceAtLeast(1f)
                        val dh = latestZoomDockSize.height.toFloat().coerceAtLeast(1f)
                        val isFlagCanceled = (event.flags and MotionEvent.FLAG_CANCELED) != 0

                        fun isDockPalm(ev: MotionEvent, pIdx: Int): Boolean {
                            val tt = ev.getToolType(pIdx)
                            if (isStylusToolType(tt) || tt == MotionEvent.TOOL_TYPE_MOUSE) return false
                            if (dockPointerState.stylusHoverActive || dockPointerState.stylusTouching) return true
                            val tm = ev.getTouchMajor(pIdx)
                            if (tm > dockPalmFingerOnlyPx) return true
                            if ((ev.eventTime - dockPointerState.lastStylusActivityMs) in 0L..450L && tm > dockPalmWithStylusPx) {
                                return true
                            }
                            return false
                        }

                        fun abortDockStroke() {
                            if (dockPointerState.isErasingGesture) {
                                attachedVm?.endEraseGesture()
                            }
                            dockPointsBuffer.clear()
                            dockWidthsBuffer.clear()
                            dockStrokeTick++
                            dockPointerState.activePointerId = -1
                            dockPointerState.activePointerIsStylus = false
                            dockPointerState.isErasingGesture = false
                            isCanvasDrawing = false
                            dockDisallowIntercept.invoke(false)
                        }

                        fun startDockPointer(ev: MotionEvent, pIdx: Int) {
                            val pId = ev.getPointerId(pIdx)
                            val tt = ev.getToolType(pIdx)
                            val isStylus = isStylusToolType(tt)
                            val resolvedTool = if (tt == MotionEvent.TOOL_TYPE_ERASER) WhiteboardTool.ERASER else latestDockTool
                            if (latestDockPalmGuard && !isStylus) {
                                dockPointerState.activePointerId = -1
                                return
                            }
                            val sx = ev.getX(pIdx)
                            val sy = ev.getY(pIdx)
                            val pt = WhiteboardModel.mapZoomDockToNormalizedCanvas(
                                dockX = sx,
                                dockY = sy,
                                dockWidth = dw,
                                dockHeight = dh,
                                viewfinder = latestDockViewfinder
                            )
                            dockPointerState.activePointerId = pId
                            dockPointerState.activePointerIsStylus = isStylus
                            dockPointerState.effectiveTool = resolvedTool
                            dockPointerState.isErasingGesture = resolvedTool == WhiteboardTool.ERASER && attachedVm != null
                            dockPointerState.lastScreenPos = Offset(sx, sy)
                            dockPointerState.lastScreenTimeMs = ev.eventTime
                            dockPointsBuffer.clear()
                            dockWidthsBuffer.clear()
                            if (dockPointerState.isErasingGesture) {
                                attachedVm?.beginEraseGesture()
                                attachedVm?.eraseAtPoint(pt)
                            } else {
                                dockPointsBuffer.add(pt)
                                dockWidthsBuffer.add(latestDockThickness)
                            }
                            dockStrokeTick++
                            isCanvasDrawing = true
                            dockDisallowIntercept.invoke(true)
                        }

                        fun pushDockSample(sx: Float, sy: Float, pressure: Float, eventTimeMs: Long) {
                            val pt = WhiteboardModel.mapZoomDockToNormalizedCanvas(
                                dockX = sx,
                                dockY = sy,
                                dockWidth = dw,
                                dockHeight = dh,
                                viewfinder = latestDockViewfinder
                            )
                            if (dockPointerState.isErasingGesture) {
                                attachedVm?.eraseAtPoint(pt)
                                return
                            }
                            val prev = dockPointsBuffer.lastOrNull()
                            if (prev == null || kotlin.math.hypot((pt.x - prev.x).toDouble(), (pt.y - prev.y).toDouble()) >= 0.0008) {
                                val distPx = kotlin.math.hypot(
                                    (sx - dockPointerState.lastScreenPos.x).toDouble(),
                                    (sy - dockPointerState.lastScreenPos.y).toDouble()
                                ).toFloat()
                                var w = WhiteboardModel.computeStyledPointWidth(
                                    baseThickness = latestDockThickness,
                                    penStyle = latestDockPenStyle,
                                    screenDistancePx = distPx,
                                    deltaTimeMs = (eventTimeMs - dockPointerState.lastScreenTimeMs).coerceAtLeast(1L)
                                )
                                if (dockPointerState.activePointerIsStylus && pressure > 0.01f && latestDockPenStyle != PenStyle.BALLPOINT) {
                                    val pf = 0.68f + 0.64f * pressure.coerceIn(0f, 1.2f)
                                    w = (w * 0.55f + (latestDockThickness * pf) * 0.45f).coerceIn(0.8f, 32f)
                                }
                                dockPointsBuffer.add(pt)
                                dockWidthsBuffer.add(w)
                                dockPointerState.lastScreenPos = Offset(sx, sy)
                                dockPointerState.lastScreenTimeMs = eventTimeMs
                            }
                        }

                        fun finishDockStroke() {
                            isCanvasDrawing = false
                            dockDisallowIntercept.invoke(false)
                            if (dockPointerState.isErasingGesture) {
                                attachedVm?.endEraseGesture()
                            } else if (dockPointsBuffer.isNotEmpty()) {
                                val committed = dockPointsBuffer.toList()
                                val vfAtCommit = latestDockViewfinder
                                if (dockPointerState.effectiveTool == WhiteboardTool.ERASER) {
                                    onCommitStroke(committed)
                                } else {
                                    onCommitStrokeWithWidths(committed, dockWidthsBuffer.toList(), emptyList())
                                }
                                if (latestDockAutoAdvance) {
                                    val strokeRight = committed.maxOf { it.x }
                                    val nextVf = WhiteboardModel.carriageReturnAdvance(vfAtCommit, strokeRight, unrestricted = latestIsInfiniteBoard)
                                    if (nextVf != vfAtCommit) {
                                        onUpdateZoomViewfinder(nextVf)
                                    }
                                }
                            }
                            dockPointsBuffer.clear()
                            dockWidthsBuffer.clear()
                            dockStrokeTick++
                            dockPointerState.activePointerId = -1
                            dockPointerState.activePointerIsStylus = false
                            dockPointerState.isErasingGesture = false
                        }

                        when (action) {
                            MotionEvent.ACTION_CANCEL -> {
                                abortDockStroke()
                                return@pointerInteropFilter true
                            }
                            MotionEvent.ACTION_DOWN -> {
                                if (isDockPalm(event, 0)) {
                                    dockPointerState.activePointerId = -1
                                    return@pointerInteropFilter true
                                }
                                startDockPointer(event, 0)
                                return@pointerInteropFilter true
                            }
                            MotionEvent.ACTION_POINTER_DOWN -> {
                                val newIdx = event.actionIndex
                                if (isStylusToolType(event.getToolType(newIdx)) && !dockPointerState.activePointerIsStylus) {
                                    abortDockStroke()
                                    startDockPointer(event, newIdx)
                                }
                                return@pointerInteropFilter true
                            }
                            MotionEvent.ACTION_MOVE -> {
                                if (isFlagCanceled) {
                                    abortDockStroke()
                                    return@pointerInteropFilter true
                                }
                                val pIdx = event.findPointerIndex(dockPointerState.activePointerId)
                                if (pIdx >= 0) {
                                    for (h in 0 until event.historySize) {
                                        pushDockSample(
                                            event.getHistoricalX(pIdx, h),
                                            event.getHistoricalY(pIdx, h),
                                            event.getHistoricalPressure(pIdx, h),
                                            event.getHistoricalEventTime(h)
                                        )
                                    }
                                    pushDockSample(
                                        event.getX(pIdx),
                                        event.getY(pIdx),
                                        event.getPressure(pIdx),
                                        event.eventTime
                                    )
                                    dockStrokeTick++
                                }
                                return@pointerInteropFilter true
                            }
                            MotionEvent.ACTION_POINTER_UP -> {
                                val upId = event.getPointerId(event.actionIndex)
                                if (upId == dockPointerState.activePointerId) {
                                    if (isFlagCanceled) abortDockStroke() else finishDockStroke()
                                }
                                return@pointerInteropFilter true
                            }
                            MotionEvent.ACTION_UP -> {
                                if (dockPointerState.activePointerId != -1) {
                                    if (isFlagCanceled) abortDockStroke() else finishDockStroke()
                                } else {
                                    isCanvasDrawing = false
                                    dockDisallowIntercept.invoke(false)
                                }
                                return@pointerInteropFilter true
                            }
                            else -> return@pointerInteropFilter false
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val dw = size.width
                    val dh = size.height
                    val vf = zoomViewfinder
                    @Suppress("UNUSED_VARIABLE")
                    val activeDockTick = dockStrokeTick
                    val scaleBoost = (1f / vf.width.coerceAtLeast(0.14f)).coerceIn(1.5f, 3.2f)

                    drawZoomBoxGrid(
                        gridMode = wbState.gridMode,
                        paperColor = paperBgColor,
                        viewfinder = vf,
                        pageWidthPx = canvasSize.width.toFloat(),
                        pageHeightPx = canvasSize.height.toFloat()
                    )

                    // Subtle baseline writing guide + right-25% auto-advance zone indicator
                    val guideColor = if (isLightPaper) Color(0xFF334155).copy(alpha = 0.24f) else Color.White.copy(alpha = 0.12f)
                    drawLine(guideColor, Offset(0f, dh * 0.72f), Offset(dw, dh * 0.72f), strokeWidth = 1.2f)
                    if (zoomAutoAdvance) {
                        drawRect(
                            color = palette.secondary.copy(alpha = 0.08f),
                            topLeft = Offset(dw * 0.75f, 0f),
                            size = Size(dw * 0.25f, dh)
                        )
                        drawLine(
                            color = palette.secondary.copy(alpha = 0.45f),
                            start = Offset(dw * 0.75f, 0f),
                            end = Offset(dw * 0.75f, dh),
                            strokeWidth = 1.4f,
                            pathEffect = selectionDash
                        )
                    }

                    val dockStrokes = spatialGrid.queryBounds(vf.left, vf.top, vf.right, vf.bottom)
                    val (dockHighlighters, dockInk) = dockStrokes.partition { !it.isEraser && it.alpha < 0.6f }
                    for (pass in listOf(dockHighlighters, dockInk)) {
                        for (s in pass) {
                            if (s.points.isEmpty()) continue
                            val c = (if (s.isEraser) paperBgColor else Color(s.colorArgb)).copy(alpha = s.alpha.coerceIn(0.1f, 1f))
                            drawLiveStrokeZeroAlloc(
                                pts = s.points,
                                widths = s.pointWidths,
                                color = c,
                                width = s.thickness,
                                shape = s.shape,
                                isDashed = s.isDashed,
                                penStyleId = s.penStyle,
                                isLasso = false,
                                canvasW = dw,
                                canvasH = dh,
                                nativePath = liveNativePath,
                                nativePaint = liveNativePaint,
                                haloPaint = liveHaloPaint,
                                lassoDashEffect = liveLassoDashEffect,
                                strokeDashEffect = liveStrokeDashEffect,
                                originX = vf.left,
                                originY = vf.top,
                                spanX = vf.width,
                                spanY = vf.height,
                                widthMultiplier = scaleBoost
                            )
                        }
                    }
                    if (dockPointsBuffer.isNotEmpty()) {
                        val isHi = wbState.tool == WhiteboardTool.HIGHLIGHTER
                        val isEr = wbState.tool == WhiteboardTool.ERASER
                        val c = (if (isEr) paperBgColor else Color(wbState.selectedColorArgb))
                            .copy(alpha = if (isHi) 0.42f else 1f)
                        val w = when {
                            isEr -> (wbState.strokeThickness * 3.0f).coerceIn(10f, 56f)
                            isHi -> (wbState.strokeThickness * 2.2f).coerceIn(6f, 48f)
                            else -> wbState.strokeThickness
                        }
                        drawLiveStrokeZeroAlloc(
                            pts = dockPointsBuffer,
                            widths = if (!isHi && !isEr && wbState.tool == WhiteboardTool.PEN) dockWidthsBuffer else emptyList(),
                            color = c,
                            width = w,
                            shape = "freehand",
                            isDashed = false,
                            penStyleId = wbState.penStyle.id,
                            isLasso = false,
                            canvasW = dw,
                            canvasH = dh,
                            nativePath = liveNativePath,
                            nativePaint = liveNativePaint,
                            haloPaint = liveHaloPaint,
                            lassoDashEffect = liveLassoDashEffect,
                            strokeDashEffect = liveStrokeDashEffect,
                            originX = vf.left,
                            originY = vf.top,
                            spanX = vf.width,
                            spanY = vf.height,
                            widthMultiplier = scaleBoost
                        )
                    }
                }
                if (zoomAutoAdvance) {
                    Text(
                        text = "Auto →",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondary.copy(alpha = 0.85f),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }

    val notebookTabStripComposable: @Composable () -> Unit = {
        val currentActive = uiState.activeDeck
        val tabItems = remember(openNotebookTabs.toList(), currentActive) {
            if (currentActive == null) openNotebookTabs.toList()
            else if (openNotebookTabs.any { it.id == currentActive.id }) openNotebookTabs.toList()
            else listOf(currentActive) + openNotebookTabs.toList()
        }
        AnimatedVisibility(
            visible = showTabStrip && tabItems.isNotEmpty(),
            enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)) + expandVertically(),
            exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) + shrinkVertically()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surface.copy(alpha = 0.92f))
                    .border(1.dp, palette.border.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    tabItems.forEach { tabDeck ->
                        val isActive = tabDeck.id == currentActive?.id
                        val accent = Color(tabDeck.coverAccentArgb)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (isActive) accent.copy(alpha = 0.18f) else SlateElevated.copy(alpha = 0.75f))
                                .border(
                                    width = if (isActive) 1.2.dp else 1.dp,
                                    color = if (isActive) accent else palette.border.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(50)
                                )
                                .clickable {
                                    if (!isActive) switchToNotebookTab(tabDeck)
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                            Text(
                                text = tabDeck.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isActive) palette.textPrimary else palette.textSecondary,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (tabDeck.isInfiniteCanvas) "∞" else "P${tabDeck.safePageIndex + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isActive) accent else TextMuted,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            if (tabItems.size > 1) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close tab ${tabDeck.title}",
                                    tint = if (isActive) palette.textPrimary.copy(alpha = 0.75f) else TextMuted,
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clickable {
                                            openNotebookTabs.removeAll { it.id == tabDeck.id }
                                            if (isActive) {
                                                openNotebookTabs.firstOrNull()?.let { next ->
                                                    switchToNotebookTab(next)
                                                }
                                            }
                                        }
                                )
                            }
                        }
                    }
                }
                Box {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(IndigoDim.copy(alpha = 0.65f))
                            .border(1.dp, IndigoBright.copy(alpha = 0.55f), CircleShape)
                            .clickable { showTabPickerMenu = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Open notebook tab",
                            tint = IndigoBright,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    androidx.compose.material3.DropdownMenu(
                        expanded = showTabPickerMenu,
                        onDismissRequest = { showTabPickerMenu = false },
                        containerColor = palette.surface,
                        properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
                    ) {
                        val pickable = allSavedDecks.ifEmpty { uiState.decks }
                        if (pickable.isEmpty()) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("No notebooks found", color = palette.textSecondary) },
                                onClick = { showTabPickerMenu = false }
                            )
                        } else {
                            pickable.forEach { d ->
                                val alreadyOpen = openNotebookTabs.any { it.id == d.id }
                                androidx.compose.material3.DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(d.coverAccentArgb))
                                            )
                                            Column {
                                                Text(
                                                    text = d.title,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.textPrimary,
                                                    fontWeight = if (d.id == currentActive?.id) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${d.folderName} • ${if (d.isInfiniteCanvas) "∞ Board" else "Page ${d.safePageIndex + 1}/${d.pages.size}"}${if (alreadyOpen) " • Open" else ""}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.textSecondary,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                    },
                                    onClick = {
                                        showTabPickerMenu = false
                                        if (openNotebookTabs.none { it.id == d.id }) {
                                            openNotebookTabs.add(0, d)
                                        }
                                        switchToNotebookTab(d)
                                    }
                                )
                            }
                        }
                    }
                }
                IconButton(
                    onClick = { showTabStrip = false },
                    modifier = Modifier.size(22.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ExpandLess,
                        contentDescription = "Hide notebook tabs",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }

    val deck = uiState.activeDeck
    val pageNum = (deck?.safePageIndex ?: 0) + 1
    val pageCount = deck?.pages?.size ?: 1
    val toolPairs = listOf(
        WhiteboardTool.PEN to "Pen",
        WhiteboardTool.HIGHLIGHTER to "Hi-Lite",
        WhiteboardTool.LINE to "Line",
        WhiteboardTool.DASHED_LINE to "Dashed",
        WhiteboardTool.ARROW to "Arrow",
        WhiteboardTool.RECTANGLE to "Rect",
        WhiteboardTool.CIRCLE to "Circle",
        WhiteboardTool.CLOZE to "Cloze",
        WhiteboardTool.LASSO to "Lasso",
        WhiteboardTool.LASER to "Laser",
        WhiteboardTool.ERASER to "Eraser"
    )

    val formatTimestamp: (Long) -> String = remember {
        { ms ->
            if (ms <= 0L) "New"
            else SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(ms))
        }
    }

    AnimatedContent(
        targetState = uiState.notesShelfLevel,
        transitionSpec = {
            (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMedium)) +
                scaleIn(initialScale = 0.96f, animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)))
                .togetherWith(
                    fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium)) +
                        scaleOut(targetScale = 0.96f, animationSpec = spring(stiffness = Spring.StiffnessMedium))
                )
        },
        modifier = modifier.fillMaxSize(),
        label = "goodnotes_shelf_transition"
    ) { shelfLevel ->
        when (shelfLevel) {
            NotesShelfLevel.FOLDERS -> {
                val resumeDeck = remember(allSavedDecks, uiState.activeDeck, uiState.decks) {
                    val diskLatest = allSavedDecks.firstOrNull()
                    val memDeck = uiState.activeDeck
                    when {
                        memDeck != null && diskLatest != null ->
                            if (memDeck.id == diskLatest.id || memDeck.updatedAtMs >= diskLatest.updatedAtMs) memDeck else diskLatest
                        diskLatest != null -> diskLatest
                        memDeck != null -> memDeck
                        else -> uiState.decks.maxByOrNull { it.updatedAtMs }
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.bg)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (isLandscape) Modifier.statusBarsPadding() else Modifier),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Document Shelf",
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Subject Folders • Offline GoodNotes Library",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { setNotebookSettingsVisible(true) },
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(palette.surface)
                                    .border(1.dp, palette.border, CircleShape)
                            ) {
                                Icon(Icons.Rounded.Settings, contentDescription = "Notebook Settings", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(EmeraldDim.copy(alpha = 0.55f))
                                    .border(1.dp, EmeraldFocus.copy(alpha = 0.65f), RoundedCornerShape(50))
                                    .clickable { showNewFolderDialog = true }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text("+ New Folder", style = MaterialTheme.typography.labelSmall, color = EmeraldFocus, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    val summaries = uiState.folderSummaries.ifEmpty {
                        uiState.folders.map { SubjectFolderSummary(it, 1, 0L) }
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(if (isLandscape) 3 else 2),
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (resumeDeck != null) {
                            item(key = "continue_last_page_hero", span = { GridItemSpan(maxLineSpan) }) {
                                val accent = Color(resumeDeck.coverAccentArgb)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .tactilePressResistance()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    accent.copy(alpha = 0.22f),
                                                    palette.surface
                                                )
                                            )
                                        )
                                        .border(1.2.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                                        .clickable {
                                            val target = if (uiState.activeDeck?.id == resumeDeck.id) {
                                                uiState.activeDeck
                                            } else {
                                                resumeDeck
                                            }
                                            onOpenNotebookDeck(target)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f).padding(end = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(accent.copy(alpha = 0.18f))
                                                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                                contentDescription = null,
                                                tint = accent,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = "Continue Last Page",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = accent,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = resumeDeck.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = palette.textPrimary,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = resumeDeck.folderName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = accent,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 10.sp,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(50))
                                                        .background(accent.copy(alpha = 0.14f))
                                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                                Text(
                                                    text = if (resumeDeck.isInfiniteCanvas) {
                                                        "∞ Board"
                                                    } else {
                                                        "Page ${resumeDeck.safePageIndex + 1} / ${resumeDeck.pages.size}"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.textSecondary,
                                                    fontWeight = FontWeight.Medium,
                                                    fontSize = 10.5.sp
                                                )
                                                if (resumeDeck.updatedAtMs > 0L) {
                                                    Text(
                                                        text = "• ${formatTimestamp(resumeDeck.updatedAtMs)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = palette.textSecondary.copy(alpha = 0.8f),
                                                        fontSize = 10.sp,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(accent.copy(alpha = 0.22f))
                                            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(50))
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Resume",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                        gridItemsIndexed(summaries, key = { _, s -> s.name }) { idx, summary ->
                            val folderAccent = when (summary.name) {
                                "Physics" -> Color(0xFF38BDF8)
                                "Chemistry" -> Color(0xFFA855F7)
                                "Maths" -> Color(0xFFFACC15)
                                "Informatics Practices" -> Color(0xFF34D399)
                                else -> Color(paletteColors[idx % paletteColors.size])
                            }
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(palette.surface)
                                    .border(1.dp, folderAccent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                                    .clickable { onOpenFolderInShelf(summary.name) }
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(folderAccent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = folderAccent, modifier = Modifier.size(24.dp))
                                    }
                                    Text(
                                        text = "${summary.notebookCount} ${if (summary.notebookCount == 1) "Book" else "Books"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = folderAccent,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(folderAccent.copy(alpha = 0.12f))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = summary.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Edited ${formatTimestamp(summary.lastEditedMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            NotesShelfLevel.NOTEBOOKS -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.bg)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (isLandscape) Modifier.statusBarsPadding() else Modifier),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = onNavigateBackInShelf,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(palette.surface)
                                    .border(1.dp, palette.border, CircleShape)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Folders", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                            }
                            Column {
                                Text(
                                    text = uiState.selectedFolder,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${uiState.decks.size} Chapter Notebooks",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                        IconButton(
                            onClick = { setNotebookSettingsVisible(true) },
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(palette.surface)
                                .border(1.dp, palette.border, CircleShape)
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Notebook Settings", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(IndigoDim.copy(alpha = 0.65f))
                                .border(1.dp, IndigoBright.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                                .clickable { showCreateNotebookDialog = true }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = IndigoBright, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("+ New Notebook", style = MaterialTheme.typography.labelMedium, color = IndigoBright, fontWeight = FontWeight.Bold)
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(AmberDim.copy(alpha = 0.45f))
                                .border(1.dp, AmberStreak.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                                .clickable {
                                    uiState.decks.firstOrNull()?.let { onOpenNotebookDeck(it) }
                                    pdfPicker.launch(arrayOf("application/pdf"))
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = AmberStreak, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import DPP / PDF", style = MaterialTheme.typography.labelMedium, color = AmberStreak, fontWeight = FontWeight.Bold)
                        }
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(if (isLandscape) 3 else 2),
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        gridItemsIndexed(uiState.decks, key = { _, d -> d.id }) { _, itemDeck ->
                            val accent = Color(itemDeck.coverAccentArgb)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.surface)
                                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                                    .clickable { onOpenNotebookDeck(itemDeck) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(10.dp)
                                        .height(128.dp)
                                        .background(accent)
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            if (itemDeck.isInfiniteCanvas) Icons.Rounded.AllInclusive else Icons.Rounded.Book,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = if (itemDeck.isInfiniteCanvas) "∞ Board" else "${itemDeck.pages.size} pg",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = itemDeck.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = itemDeck.canvasFormat.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = formatTimestamp(itemDeck.updatedAtMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary.copy(alpha = 0.75f),
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            NotesShelfLevel.CANVAS -> {
                if (isImmersiveFullscreen) {
                    Column(modifier = Modifier.fillMaxSize().background(paperBgColor)) {
                        canvasComposable(Modifier.fillMaxWidth().weight(1f))
                        AnimatedVisibility(
                            visible = showTabletOnlyTools && zoomWindowEnabled && !zoomWindowMinimized,
                            enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)) + expandVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)),
                            exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) + shrinkVertically(spring(stiffness = Spring.StiffnessMedium))
                        ) {
                            zoomDockComposable(
                                Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(0.28f)
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                } else if (isLandscape) {
                    // Landscape Studio Mode: Slim single-row top bar + Notebook Tabs + Left-edge Ink Rail + Full-height Canvas
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.bg)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.surface)
                                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TextButton(
                                    onClick = onNavigateBackInShelf,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = palette.primaryBright, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Back to Shelf", style = MaterialTheme.typography.labelSmall, color = palette.primaryBright, fontWeight = FontWeight.Bold)
                                }
                                if (isInfiniteBoard) {
                                    Text(
                                        text = "∞ Board • ${(wbState.zoomScale * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldFocus,
                                        fontWeight = FontWeight.Bold
                                    )
                                } else {
                                    Text(
                                        text = "Page $pageNum/$pageCount",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { showPageGridDialog = true }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                    IconButton(onClick = onPrevPage, enabled = pageNum > 1, modifier = Modifier.size(26.dp)) {
                                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Prev", tint = if (pageNum > 1) palette.textPrimary else TextMuted, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(onClick = onNextPage, enabled = pageNum < pageCount, modifier = Modifier.size(26.dp)) {
                                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next", tint = if (pageNum < pageCount) palette.textPrimary else TextMuted, modifier = Modifier.size(16.dp))
                                    }
                                    TextButton(onClick = onAddPage, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                                        Text("+Page", style = MaterialTheme.typography.labelSmall, color = EmeraldFocus, fontWeight = FontWeight.Bold)
                                    }
                                }
                                if (showTabletOnlyTools && !isInfiniteBoard && zoomWindowEnabled) {
                                    Text("Zoom ${String.format(Locale.US, "%.1f×", zoomDockScale)}", style = MaterialTheme.typography.labelSmall, color = palette.secondary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(onClick = handleStudioUndo, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", tint = palette.textPrimary, modifier = Modifier.size(17.dp))
                                }
                                IconButton(onClick = handleStudioRedo, enabled = wbState.canRedo, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo", tint = if (wbState.canRedo) palette.textPrimary else TextMuted, modifier = Modifier.size(17.dp))
                                }
                                if (showTabletOnlyTools) Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (zoomWindowEnabled) palette.secondaryDim else SlateElevated)
                                        .clickable(onClick = onToggleZoomWindow)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text("Zoom ${String.format(Locale.US, "%.1f×", zoomDockScale)}", style = MaterialTheme.typography.labelSmall, color = if (zoomWindowEnabled) palette.secondary else palette.primaryBright)
                                }
                                IconButton(
                                    onClick = { onToggleImmersiveFullscreen(true) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Rounded.Fullscreen, contentDescription = "Immersive Fullscreen", tint = palette.primaryBright, modifier = Modifier.size(18.dp))
                                }
                                Box {
                                    IconButton(onClick = { landscapeToolsMenuExpanded = true }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Rounded.MoreVert, contentDescription = "Tools", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                                    }
                                    androidx.compose.material3.DropdownMenu(
                                        expanded = landscapeToolsMenuExpanded,
                                        onDismissRequest = { landscapeToolsMenuExpanded = false },
                                        properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
                                    ) {
                                        androidx.compose.material3.DropdownMenuItem(
                                            text = { Text("Notebook Settings ⚙") },
                                            onClick = { landscapeToolsMenuExpanded = false; setNotebookSettingsVisible(true) }
                                        )
                                        androidx.compose.material3.DropdownMenuItem(
                                            text = { Text("Import PDF", color = AmberStreak) },
                                            onClick = { landscapeToolsMenuExpanded = false; pdfPicker.launch(arrayOf("application/pdf")) }
                                        )
                                        androidx.compose.material3.DropdownMenuItem(
                                            text = { Text("OCR Extract (DPP/Photo)", color = EmeraldFocus) },
                                            onClick = {
                                                landscapeToolsMenuExpanded = false
                                                val photoUri = wbState.personalStrokes.lastOrNull { it.shape == "photo" && it.imageUri.isNotBlank() }?.imageUri
                                                if (photoUri != null) attachedVm?.recognizeDppImageOcr(photoUri)
                                                else Toast.makeText(context, "Import a DPP PDF or photo first", Toast.LENGTH_SHORT).show()
                                            }
                                        )
                                        androidx.compose.material3.DropdownMenuItem(
                                            text = { Text("Share PDF", color = EmeraldFocus) },
                                            onClick = { landscapeToolsMenuExpanded = false; exportAndSharePdf() }
                                        )
                                        androidx.compose.material3.DropdownMenuItem(
                                            text = { Text("Paper & Grid (${wbState.gridMode.label})") },
                                            onClick = { landscapeToolsMenuExpanded = false; showPaperGridDialog = true }
                                        )
                                        if (!showTabStrip) {
                                            androidx.compose.material3.DropdownMenuItem(
                                                text = { Text("Show Notebook Tabs", color = IndigoBright) },
                                                onClick = { landscapeToolsMenuExpanded = false; showTabStrip = true }
                                            )
                                        }
                                        androidx.compose.material3.DropdownMenuItem(
                                            text = { Text("Ink → Text") },
                                            onClick = { landscapeToolsMenuExpanded = false; onRecognizeInk(canvasSize.width.toFloat(), canvasSize.height.toFloat()) }
                                        )
                                        androidx.compose.material3.DropdownMenuItem(
                                            text = { Text("Clear Page", color = CrimsonAlert) },
                                            onClick = {
                                                landscapeToolsMenuExpanded = false
                                                selectedStrokeId = null
                                                lassoSelectedIds = emptySet()
                                                lassoPreviewColorArgb = null
                                                showLassoMistakePicker = false
                                                onClear()
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        notebookTabStripComposable()

                        ContinuousStrokeWidthPopover(
                            visible = showSizeSliderPopover,
                            thickness = wbState.strokeThickness,
                            colorArgb = wbState.selectedColorArgb,
                            penStyle = wbState.penStyle,
                            onThicknessChange = { attachedVm?.setStrokeThickness(it) },
                            onDismiss = { showSizeSliderPopover = false }
                        )

                        Row(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Left-edge vertical Primary Ink & Color Rail (thumb-reachable)
                            Column(
                                modifier = Modifier
                                    .width(74.dp)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.surface)
                                    .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 8.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                (paletteColors + wbState.customColorSwatches).distinct().forEach { argb ->
                                    val selected = wbState.selectedColorArgb == argb
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb))
                                            .border(if (selected) 2.5.dp else 1.dp, if (selected) IndigoBright else Color.White.copy(alpha = 0.25f), CircleShape)
                                            .clickable { onSelectColor(argb) }
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(SlateElevated)
                                        .border(1.dp, IndigoBright.copy(alpha = 0.7f), CircleShape)
                                        .clickable { showCustomColorDialog = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Palette, contentDescription = "Custom Color", tint = IndigoBright, modifier = Modifier.size(13.dp))
                                }
                                toolPairs.forEach { (tool, label) ->
                                    val active = wbState.tool == tool
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (active) IndigoDim else SlateElevated)
                                            .border(1.dp, if (active) IndigoBright else SlateBorder, RoundedCornerShape(8.dp))
                                            .clickable { onSelectTool(tool) }
                                            .padding(vertical = 5.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(label, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = if (active) IndigoBright else palette.textPrimary, maxLines = 1)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (showSizeSliderPopover) IndigoDim else SlateElevated)
                                        .border(1.dp, if (showSizeSliderPopover) IndigoBright else SlateBorder, RoundedCornerShape(8.dp))
                                        .clickable {
                                            if (attachedVm != null) showSizeSliderPopover = !showSizeSliderPopover else onCycleThickness()
                                        }
                                        .padding(vertical = 5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("${wbState.strokeThickness.roundToInt()}px", style = MaterialTheme.typography.labelSmall, color = AmberStreak, fontWeight = FontWeight.Bold)
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                canvasComposable(Modifier.weight(1f).fillMaxWidth())
                                AnimatedVisibility(
                                    visible = showTabletOnlyTools && zoomWindowEnabled && !zoomWindowMinimized,
                                    enter = fadeIn() + expandVertically(),
                                    exit = fadeOut() + shrinkVertically()
                                ) {
                                    zoomDockComposable(Modifier.fillMaxWidth().fillMaxHeight(0.28f))
                                }
                            }
                        }
                    }
                } else {
        val isShapeTool = wbState.tool in setOf(
            WhiteboardTool.LINE,
            WhiteboardTool.DASHED_LINE,
            WhiteboardTool.ARROW,
            WhiteboardTool.RECTANGLE,
            WhiteboardTool.CIRCLE,
            WhiteboardTool.CLOZE,
            WhiteboardTool.LASER
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bg)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Row 1: Top Navigation Bar (Back to Shelf + Page/Infinite + Undo/Redo + Rough Sheet + Zoom 2.5x + Tools ⋮)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onNavigateBackInShelf, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Shelf", tint = palette.primaryBright, modifier = Modifier.size(16.dp))
                    }
                    if (isInfiniteBoard) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(EmeraldDim.copy(alpha = 0.45f))
                                .border(1.dp, EmeraldFocus.copy(alpha = 0.55f), RoundedCornerShape(50))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "∞ ${(wbState.zoomScale * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldFocus,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(SlateElevated)
                                .border(1.dp, palette.primaryBright.copy(alpha = 0.45f), RoundedCornerShape(50))
                                .clickable { showPageGridDialog = true }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "P$pageNum/$pageCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(SlateElevated)
                                .clickable(enabled = pageNum > 1, onClick = onPrevPage)
                                .padding(horizontal = 5.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous page", tint = if (pageNum > 1) palette.textPrimary else TextMuted, modifier = Modifier.size(15.dp))
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(SlateElevated)
                                .clickable(enabled = pageNum < pageCount, onClick = onNextPage)
                                .padding(horizontal = 5.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Next page", tint = if (pageNum < pageCount) palette.textPrimary else TextMuted, modifier = Modifier.size(15.dp))
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(EmeraldDim.copy(alpha = 0.45f))
                                .border(1.dp, EmeraldFocus.copy(alpha = 0.5f), RoundedCornerShape(50))
                                .clickable(onClick = onAddPage)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "+Pg",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldFocus,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Center: Pinned Undo & Redo
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(onClick = handleStudioUndo, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", tint = TextPrimary, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = handleStudioRedo, enabled = wbState.canRedo, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo", tint = if (wbState.canRedo) TextPrimary else TextMuted, modifier = Modifier.size(16.dp))
                    }
                }

                // Right: Reset 100% + Rough Sheet + Zoom 2.5x + Tools (⋮)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (wbState.zoomScale != 1f || wbState.panOffsetX != 0f || wbState.panOffsetY != 0f) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(IndigoDim)
                                .clickable(onClick = onResetZoom)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text("100%", style = MaterialTheme.typography.labelSmall, color = IndigoBright, maxLines = 1, softWrap = false)
                        }
                    }
                    IconButton(
                        onClick = { showRoughSheetDrawer = !showRoughSheetDrawer },
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (showRoughSheetDrawer) IndigoDim else SlateElevated)
                    ) {
                        Icon(Icons.Rounded.EditNote, contentDescription = "Rough Sheet", tint = if (showRoughSheetDrawer) IndigoBright else TextPrimary, modifier = Modifier.size(16.dp))
                    }
                    if (showTabletOnlyTools) Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (zoomWindowEnabled) palette.secondaryDim else SlateElevated)
                            .border(1.dp, if (zoomWindowEnabled) palette.secondary else SlateBorder, RoundedCornerShape(50))
                            .clickable { onToggleZoomWindow() }
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (zoomWindowEnabled) "Zoom ON" else "Zoom 2.5×",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (zoomWindowEnabled) palette.secondary else palette.primaryBright,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    IconButton(
                        onClick = { onToggleImmersiveFullscreen(true) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Rounded.Fullscreen, contentDescription = "Immersive Fullscreen", tint = palette.primaryBright, modifier = Modifier.size(18.dp))
                    }
                    Box {
                        IconButton(onClick = { toolsMenuExpanded = true }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Tools", tint = TextPrimary, modifier = Modifier.size(17.dp))
                        }
                        androidx.compose.material3.DropdownMenu(
                            expanded = toolsMenuExpanded,
                            onDismissRequest = { toolsMenuExpanded = false },
                            properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
                        ) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Notebook Settings ⚙") },
                                onClick = {
                                    toolsMenuExpanded = false
                                    setNotebookSettingsVisible(true)
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Import PDF", color = AmberStreak) },
                                onClick = {
                                    toolsMenuExpanded = false
                                    pdfPicker.launch(arrayOf("application/pdf"))
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("OCR Extract (DPP / Photo)", color = EmeraldFocus) },
                                onClick = {
                                    toolsMenuExpanded = false
                                    val photoUri = wbState.personalStrokes.lastOrNull { it.shape == "photo" && it.imageUri.isNotBlank() }?.imageUri
                                    if (photoUri != null) {
                                        attachedVm?.recognizeDppImageOcr(photoUri)
                                    } else {
                                        Toast.makeText(context, "Import a DPP PDF or photo first", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(if (isExportingPdf) "Exporting PDF…" else "Share PDF", color = EmeraldFocus) },
                                enabled = !isExportingPdf,
                                onClick = {
                                    toolsMenuExpanded = false
                                    exportAndSharePdf()
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Plot Function", color = Color(0xFF00F5D4)) },
                                onClick = {
                                    toolsMenuExpanded = false
                                    showPlotterDialog = true
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Mind-Map", color = IndigoBright) },
                                onClick = {
                                    toolsMenuExpanded = false
                                    val existingTexts = wbState.personalStrokes.filter { it.shape == "text" && it.text.isNotBlank() }.map { it.text }
                                    if (mindMapHubInput.isBlank()) mindMapHubInput = uiState.selectedFolder
                                    if (mindMapBranchesInput.isBlank() && existingTexts.isNotEmpty()) {
                                        mindMapBranchesInput = existingTexts.take(6).joinToString("\n")
                                    }
                                    showMindMapDialog = true
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("Active Recall (Hide Blanks)", color = if (recallViewEnabled) EmeraldFocus else TextPrimary)
                                        Text("Tap a hidden cloze to reveal its answer", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, fontSize = 10.sp)
                                    }
                                },
                                onClick = {
                                    toolsMenuExpanded = false
                                    onToggleRecallView()
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Flashcards", color = AmberStreak) },
                                onClick = {
                                    toolsMenuExpanded = false
                                    val items = wbState.personalStrokes.filter {
                                        it.shape in setOf("text", "cloze", "mindmap_hub", "mindmap_branch") && it.text.isNotBlank()
                                    }
                                    val cardDeck = RevisionDeckStore.createFlashcardsFromNotebookElements(context, uiState.selectedFolder, items)
                                    onLaunchFlashcards(cardDeck)
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Add Text Box") },
                                onClick = {
                                    toolsMenuExpanded = false
                                    showTextDialog = true
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Attach Photo") },
                                onClick = {
                                    toolsMenuExpanded = false
                                    photoPicker.launch("image/*")
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Snap Shape") },
                                onClick = {
                                    toolsMenuExpanded = false
                                    onSnapShape()
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Ink → Text") },
                                onClick = {
                                    toolsMenuExpanded = false
                                    onRecognizeInk(canvasSize.width.toFloat(), canvasSize.height.toFloat())
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Paper & Grid (${wbState.gridMode.label})") },
                                onClick = {
                                    toolsMenuExpanded = false
                                    showPaperGridDialog = true
                                }
                            )
                            if (!showTabStrip) {
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text("Show Notebook Tabs", color = IndigoBright) },
                                    onClick = {
                                        toolsMenuExpanded = false
                                        showTabStrip = true
                                    }
                                )
                            }
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Clear Page", color = CrimsonAlert) },
                                onClick = {
                                    toolsMenuExpanded = false
                                    selectedStrokeId = null
                                    lassoSelectedIds = emptySet()
                                    lassoPreviewColorArgb = null
                                    showLassoMistakePicker = false
                                    onClear()
                                }
                            )
                        }
                    }
                }
            }

            notebookTabStripComposable()

            // Row 2: Primary Ink Dock (Single-line, zero-wrapping row)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                (paletteColors + wbState.customColorSwatches).distinct().forEach { argb ->
                    val selected = wbState.selectedColorArgb == argb
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(if (selected) 2.5.dp else 1.dp, if (selected) IndigoBright else Color.White.copy(alpha = 0.25f), CircleShape)
                            .clickable { onSelectColor(argb) }
                    )
                }
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(SlateElevated)
                        .border(1.dp, IndigoBright.copy(alpha = 0.7f), CircleShape)
                        .clickable { showCustomColorDialog = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Palette, contentDescription = "Custom Color", tint = IndigoBright, modifier = Modifier.size(12.dp))
                }
                Box {
                    val active = wbState.tool == WhiteboardTool.PEN
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (active) IndigoDim else SlateElevated)
                            .border(1.dp, if (active) IndigoBright else SlateBorder, RoundedCornerShape(50))
                            .clickable {
                                if (active && attachedVm != null) penStyleMenuExpanded = true else onSelectTool(WhiteboardTool.PEN)
                            }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (active) "${wbState.penStyle.label} ▾" else "Pen",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) IndigoBright else TextPrimary,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    androidx.compose.material3.DropdownMenu(
                        expanded = penStyleMenuExpanded,
                        onDismissRequest = { penStyleMenuExpanded = false },
                        properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
                    ) {
                        PenStyle.entries.forEach { style ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (wbState.penStyle == style) "✓ ${style.label}" else style.label,
                                        fontWeight = if (wbState.penStyle == style) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    attachedVm?.setPenStyle(style)
                                    penStyleMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                listOf(
                    WhiteboardTool.HIGHLIGHTER to "Highlighter",
                    WhiteboardTool.LASSO to "Lasso"
                ).forEach { (tool, label) ->
                    val active = wbState.tool == tool
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (active) IndigoDim else SlateElevated)
                            .border(1.dp, if (active) IndigoBright else SlateBorder, RoundedCornerShape(50))
                            .clickable { onSelectTool(tool) }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) IndigoBright else TextPrimary,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Box {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (isShapeTool) IndigoDim else SlateElevated)
                            .border(1.dp, if (isShapeTool) IndigoBright else SlateBorder, RoundedCornerShape(50))
                            .clickable { shapesMenuExpanded = true }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Shapes",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isShapeTool) IndigoBright else TextPrimary,
                            fontWeight = if (isShapeTool) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    androidx.compose.material3.DropdownMenu(
                        expanded = shapesMenuExpanded,
                        onDismissRequest = { shapesMenuExpanded = false },
                        properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
                    ) {
                        listOf(
                            WhiteboardTool.LINE to "Line",
                            WhiteboardTool.DASHED_LINE to "Dashed Line",
                            WhiteboardTool.ARROW to "Arrow",
                            WhiteboardTool.RECTANGLE to "Rectangle",
                            WhiteboardTool.CIRCLE to "Circle",
                            WhiteboardTool.CLOZE to "Formula Cloze",
                            WhiteboardTool.LASER to "Laser Pointer"
                        ).forEach { (shapeTool, shapeLabel) ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (wbState.tool == shapeTool) "✓ $shapeLabel" else shapeLabel,
                                        fontWeight = if (wbState.tool == shapeTool) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    onSelectTool(shapeTool)
                                    shapesMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                Box {
                    val eraserActive = wbState.tool == WhiteboardTool.ERASER
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (eraserActive) CrimsonAlert.copy(alpha = 0.25f) else SlateElevated)
                            .border(1.dp, if (eraserActive) CrimsonAlert else SlateBorder, RoundedCornerShape(50))
                            .clickable {
                                if (eraserActive && attachedVm != null) eraserModeMenuExpanded = true else onSelectTool(WhiteboardTool.ERASER)
                            }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (eraserActive) "Eraser (${if (wbState.eraserMode == EraserMode.PARTIAL_PIXEL) "Partial" else "Whole"}) ▾" else "Eraser",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (eraserActive) CrimsonAlert else TextPrimary,
                            fontWeight = if (eraserActive) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    androidx.compose.material3.DropdownMenu(
                        expanded = eraserModeMenuExpanded,
                        onDismissRequest = { eraserModeMenuExpanded = false },
                        properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
                    ) {
                        EraserMode.entries.forEach { mode ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (wbState.eraserMode == mode) "✓ ${mode.label}" else mode.label,
                                        fontWeight = if (wbState.eraserMode == mode) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    attachedVm?.setEraserMode(mode)
                                    eraserModeMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                val strokeSizeLabel = "${wbState.strokeThickness.roundToInt()}px ▾"
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (showSizeSliderPopover) IndigoDim else SlateElevated)
                        .border(1.dp, if (showSizeSliderPopover) IndigoBright else SlateBorder, RoundedCornerShape(50))
                        .clickable {
                            if (attachedVm != null) showSizeSliderPopover = !showSizeSliderPopover else onCycleThickness()
                        }
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = strokeSizeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberStreak,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(SlateElevated)
                        .border(1.dp, SlateBorder, RoundedCornerShape(50))
                        .clickable { showPaperGridDialog = true }
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(paperBgColor)
                                .border(1.dp, palette.border, CircleShape)
                        )
                        Text(
                            text = wbState.gridMode.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (palmGuardEnabled) palette.secondaryDim else SlateElevated)
                        .border(1.dp, if (palmGuardEnabled) palette.secondary else SlateBorder, RoundedCornerShape(50))
                        .clickable(onClick = onTogglePalmGuard)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (palmGuardEnabled) "Palm Guard ON" else "Palm Guard",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (palmGuardEnabled) palette.secondary else TextSecondary,
                        fontWeight = if (palmGuardEnabled) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            ContinuousStrokeWidthPopover(
                visible = showSizeSliderPopover,
                thickness = wbState.strokeThickness,
                colorArgb = wbState.selectedColorArgb,
                penStyle = wbState.penStyle,
                onThicknessChange = { attachedVm?.setStrokeThickness(it) },
                onDismiss = { showSizeSliderPopover = false }
            )

            // Upgraded Collapsible & Editable Pin Reference / Formula Strip
            val defaultFormula = when (uiState.selectedFolder) {
                "Physics" -> "τ = Iα  •  L = Iω  •  KE_rot = ½Iω²  •  g = 9.8 m/s²"
                "Chemistry" -> "pH = pKa + log([A⁻]/[HA])  •  ΔG° = -RT ln K"
                "Maths" -> "∫u dv = uv - ∫v du  •  sin²θ + cos²θ = 1"
                else -> "SELECT * FROM table WHERE cond ORDER BY col DESC;"
            }
            val stripText = uiState.pinnedFormulaText ?: defaultFormula
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surface.copy(alpha = 0.88f))
                    .border(1.dp, IndigoBright.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                    .animateContentSize(animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow))
                    .clickable { formulaStripExpanded = !formulaStripExpanded }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.PushPin, contentDescription = null, tint = IndigoBright, modifier = Modifier.size(13.dp))
                        Text(
                            text = if (formulaStripExpanded) "Pinned Formula Strip" else stripText,
                            style = MaterialTheme.typography.labelSmall,
                            color = IndigoBright,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Edit",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { showEditPinnedFormulaDialog = true }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        Icon(
                            if (formulaStripExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (formulaStripExpanded) {
                    Text(
                        text = stripText,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            if (!uiState.inkStatusMessage.isNullOrBlank()) {
                Text(
                    text = uiState.inkStatusMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldFocus,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                canvasComposable(Modifier.fillMaxSize())

                // 1-tap "Rough Sheet" Slide-Over Drawer (ephemeral scratchpad overlay)
                androidx.compose.animation.AnimatedVisibility(
                    visible = showRoughSheetDrawer,
                    enter = slideInHorizontally(
                        initialOffsetX = { it },
                        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                    ) + fadeIn(),
                    exit = slideOutHorizontally(
                        targetOffsetX = { it },
                        animationSpec = spring(stiffness = Spring.StiffnessMedium)
                    ) + fadeOut(),
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.78f)
                            .fillMaxHeight()
                            .padding(6.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.surface.copy(alpha = 0.96f))
                            .border(1.5.dp, AmberStreak.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Rough Sheet (Scratchpad)",
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberStreak,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CrimsonAlert,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            roughSheetStrokes.clear()
                                            roughSheetActivePts.clear()
                                        }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                                IconButton(onClick = { showRoughSheetDrawer = false }, modifier = Modifier.size(24.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close Rough Sheet", tint = palette.textSecondary, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                        val scratchpadColors = (paletteColors + listOf(0xFF38BDF8L, 0xFFFF6B6BL, 0xFFFFD166L, 0xFF34D399L)).distinct().take(4)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Ink", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            scratchpadColors.forEach { argb ->
                                val selected = roughSheetColor == argb
                                Box(
                                    modifier = Modifier
                                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .clickable { roughSheetColor = argb },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb))
                                            .border(if (selected) 2.dp else 1.dp, if (selected) palette.primaryBright else palette.border, CircleShape)
                                    )
                                }
                            }
                        }
                        var roughSize by remember { mutableStateOf(IntSize(1, 1)) }
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.bg)
                                .onSizeChanged { roughSize = it }
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { off ->
                                            roughSheetActivePts.clear()
                                            roughSheetActivePts.add(
                                                NormalizedPoint(
                                                    (off.x / roughSize.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                                    (off.y / roughSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                )
                                            )
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            roughSheetActivePts.add(
                                                NormalizedPoint(
                                                    (change.position.x / roughSize.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                                    (change.position.y / roughSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                )
                                            )
                                        },
                                        onDragEnd = {
                                            if (roughSheetActivePts.isNotEmpty()) {
                                                roughSheetStrokes.add(roughSheetActivePts.toList() to roughSheetColor)
                                                roughSheetActivePts.clear()
                                            }
                                        },
                                        onDragCancel = { roughSheetActivePts.clear() }
                                    )
                                }
                        ) {
                            val rw = size.width
                            val rh = size.height
                            val drawRoughList: (List<NormalizedPoint>, Color) -> Unit = { pts, inkColor ->
                                if (pts.size >= 2) {
                                    val p = androidx.compose.ui.graphics.Path()
                                    p.moveTo(pts.first().x * rw, pts.first().y * rh)
                                    for (i in 1 until pts.size) {
                                        p.lineTo(pts[i].x * rw, pts[i].y * rh)
                                    }
                                    drawPath(p, inkColor, style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                }
                            }
                            roughSheetStrokes.forEach { (pts, argb) -> drawRoughList(pts, Color(argb)) }
                            drawRoughList(roughSheetActivePts, Color(roughSheetColor))
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = showTabletOnlyTools && zoomWindowEnabled && !zoomWindowMinimized,
                enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)) + expandVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)),
                exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) + shrinkVertically(spring(stiffness = Spring.StiffnessMedium))
            ) {
                zoomDockComposable(Modifier.fillMaxWidth().fillMaxHeight(0.28f))
            }
        }
    }
            }
        }
    }

    if (showCreateNotebookDialog) {
        var nbTitle by remember { mutableStateOf("") }
        var nbAccent by remember { mutableLongStateOf(0xFF6366F1L) }
        var nbFormat by remember { mutableStateOf(NotebookCanvasFormat.A4_PORTRAIT) }
        var nbGrid by remember { mutableStateOf(uiState.notebookPreferences.defaultGridMode) }
        var nbSmartInk by remember { mutableStateOf(uiState.notebookPreferences.smartInkRefinement) }
        val accentChoices = listOf(0xFF6366F1L, 0xFF00F5D4L, 0xFFFACC15L, 0xFFFF5C72L, 0xFF34D399L, 0xFFA855F7L)
        AlertDialog(
            onDismissRequest = { showCreateNotebookDialog = false },
            containerColor = palette.surface,
            title = { Text("New Chapter Notebook", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = nbTitle,
                        onValueChange = { nbTitle = it.take(48) },
                        label = { Text("Notebook Title (e.g. Rotational Motion)") },
                        singleLine = true,
                        colors = roomFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Cover Accent", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        accentChoices.forEach { argb ->
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(if (nbAccent == argb) 2.5.dp else 1.dp, if (nbAccent == argb) Color.White else palette.border, CircleShape)
                                    .clickable { nbAccent = argb }
                            )
                        }
                    }
                    Text("Canvas Format", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        NotebookCanvasFormat.entries.forEach { fmt ->
                            val active = nbFormat == fmt
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) IndigoDim else SlateElevated)
                                    .border(1.dp, if (active) IndigoBright else SlateBorder, RoundedCornerShape(8.dp))
                                    .clickable { nbFormat = fmt }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(fmt.label, style = MaterialTheme.typography.labelSmall, color = if (active) IndigoBright else palette.textPrimary)
                            }
                        }
                    }
                    Text("Paper Template", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        WhiteboardGridMode.entries.forEach { gm ->
                            val active = nbGrid == gm
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) EmeraldDim else SlateElevated)
                                    .border(1.dp, if (active) EmeraldFocus else SlateBorder, RoundedCornerShape(8.dp))
                                    .clickable { nbGrid = gm }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(gm.label, style = MaterialTheme.typography.labelSmall, color = if (active) EmeraldFocus else palette.textPrimary)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Smart Ink Refinement", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                        Switch(checked = nbSmartInk, onCheckedChange = { nbSmartInk = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val title = nbTitle.trim().ifBlank { "${uiState.selectedFolder} Chapter" }
                    onCreateCustomNotebook(uiState.selectedFolder, title, nbAccent, nbFormat, nbGrid, nbSmartInk)
                    showCreateNotebookDialog = false
                }) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateNotebookDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showNotebookSettingsDialog) {
        var prefSmartInk by remember(uiState.notebookPreferences) { mutableStateOf(uiState.notebookPreferences.smartInkRefinement) }
        var prefAutoSolveMath by remember(uiState.notebookPreferences) { mutableStateOf(uiState.notebookPreferences.autoSolveMathEnabled) }
        var prefBarrelPrimary by remember(uiState.notebookPreferences) { mutableStateOf(uiState.notebookPreferences.barrelPrimaryAction) }
        var prefBarrelHold by remember(uiState.notebookPreferences) { mutableStateOf(uiState.notebookPreferences.barrelHoldAction) }
        var prefBarrelSecondary by remember(uiState.notebookPreferences) { mutableStateOf(uiState.notebookPreferences.barrelSecondaryAction) }
        var prefBarrelDoubleTap by remember(uiState.notebookPreferences) { mutableStateOf(uiState.notebookPreferences.barrelDoubleTapAction) }
        var prefBarrelExtra by remember(uiState.notebookPreferences) { mutableStateOf(uiState.notebookPreferences.barrelExtraAction) }
        var prefHandsScrollPanOnly by remember(uiState.notebookPreferences) { mutableStateOf(uiState.notebookPreferences.handsScrollPanOnly) }
        var prefGrid by remember(uiState.notebookPreferences) { mutableStateOf(uiState.notebookPreferences.defaultGridMode) }
        var prefPaperBg by remember(uiState.notebookPreferences) { mutableLongStateOf(uiState.notebookPreferences.defaultPaperBackgroundArgb) }
        var prefPalmGuard by remember(uiState.notebookPreferences) { mutableStateOf(uiState.notebookPreferences.defaultPalmGuard) }
        var prefThickness by remember(uiState.notebookPreferences) { mutableFloatStateOf(uiState.notebookPreferences.defaultStrokeThickness.coerceIn(1f, 24f)) }
        var settingsSection by rememberSaveable { mutableStateOf("Paper & Templates") }

        AlertDialog(
            onDismissRequest = { setNotebookSettingsVisible(false) },
            containerColor = palette.surface,
            title = { Text("Notebook Settings ⚙", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("Paper & Templates", "Pen & Smart Tools", "Export & Backup").forEach { section ->
                            TextButton(
                                modifier = Modifier.weight(1f),
                                onClick = { settingsSection = section },
                                contentPadding = PaddingValues(horizontal = 3.dp, vertical = 4.dp)
                            ) {
                                Text(section, color = if (settingsSection == section) palette.primaryBright else palette.textSecondary, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                    if (settingsSection == "Pen & Smart Tools") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Smart Ink Refinement", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                        Switch(checked = prefSmartInk, onCheckedChange = { prefSmartInk = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Auto-Solve Math (=)", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                            Text("Show a tappable answer when a handwritten equation ends with =", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, fontSize = 10.sp)
                        }
                        Switch(checked = prefAutoSolveMath, onCheckedChange = { prefAutoSolveMath = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Default Palm Guard", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                        Switch(checked = prefPalmGuard, onCheckedChange = { prefPalmGuard = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Hands = Scroll / Pan Only", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                            Text("Finger touches pan/zoom while stylus draws ink", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, fontSize = 10.sp)
                        }
                        Switch(checked = prefHandsScrollPanOnly, onCheckedChange = { prefHandsScrollPanOnly = it })
                    }
                    Text("Stylus Barrel Primary Button", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Eraser", "Lasso", "Laser", "Pen ↔ Eraser", "Undo").forEach { opt ->
                            val active = prefBarrelPrimary == opt
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) IndigoDim else SlateElevated)
                                    .clickable { prefBarrelPrimary = opt }
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                            ) {
                                Text(opt, style = MaterialTheme.typography.labelSmall, color = if (active) IndigoBright else palette.textPrimary)
                            }
                        }
                    }
                    Text("Stylus Hold Action", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Lasso", "Eraser", "Laser", "Snap Shape", "None").forEach { opt ->
                            val active = prefBarrelHold == opt
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) IndigoDim else SlateElevated)
                                    .clickable { prefBarrelHold = opt }
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                            ) {
                                Text(opt, style = MaterialTheme.typography.labelSmall, color = if (active) IndigoBright else palette.textPrimary)
                            }
                        }
                    }
                    Text("Stylus Secondary Button", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Pen ↔ Eraser", "Undo", "Redo", "Eraser", "Lasso").forEach { opt ->
                            val active = prefBarrelSecondary == opt
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) IndigoDim else SlateElevated)
                                    .clickable { prefBarrelSecondary = opt }
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                            ) {
                                Text(opt, style = MaterialTheme.typography.labelSmall, color = if (active) IndigoBright else palette.textPrimary)
                            }
                        }
                    }
                    Text("Stylus Double-Tap Action", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Pen ↔ Eraser", "Undo", "Redo", "Eraser", "Lasso").forEach { opt ->
                            val active = prefBarrelDoubleTap == opt
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) IndigoDim else SlateElevated)
                                    .clickable { prefBarrelDoubleTap = opt }
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                            ) {
                                Text(opt, style = MaterialTheme.typography.labelSmall, color = if (active) IndigoBright else palette.textPrimary)
                            }
                        }
                    }
                    Text("Stylus Extra Button", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Undo", "Redo", "Zoom Window", "Ink → Text", "Pen ↔ Eraser").forEach { opt ->
                            val active = prefBarrelExtra == opt
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) IndigoDim else SlateElevated)
                                    .clickable { prefBarrelExtra = opt }
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                            ) {
                                Text(opt, style = MaterialTheme.typography.labelSmall, color = if (active) IndigoBright else palette.textPrimary)
                            }
                        }
                    }
                    Text("Default Stroke Thickness: ${prefThickness.roundToInt()}px", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Slider(value = prefThickness, onValueChange = { prefThickness = it.coerceIn(1f, 24f) }, valueRange = 1f..24f)
                    }
                    if (settingsSection == "Paper & Templates") {
                    Text("Curated Templates", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            Triple("Dot Dark", WhiteboardGridMode.DOTS, 0xFF0B0E17L),
                            Triple("Cornell Ivory", WhiteboardGridMode.CORNELL, 0xFFFDF8ECL),
                            Triple("Ruled White", WhiteboardGridMode.RULED, 0xFFFFFFFFL),
                            Triple("Graph Blueprint", WhiteboardGridMode.SQUARE, 0xFF0B192CL),
                            Triple("Isometric Slate", WhiteboardGridMode.ISOMETRIC, 0xFF111827L)
                        ).forEach { (lbl, tmplGrid, tmplColor) ->
                            val active = prefGrid == tmplGrid && prefPaperBg == tmplColor
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) IndigoDim else SlateElevated)
                                    .clickable {
                                        prefGrid = tmplGrid
                                        prefPaperBg = tmplColor
                                    }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(lbl, style = MaterialTheme.typography.labelSmall, color = if (active) IndigoBright else palette.textPrimary)
                            }
                        }
                    }
                    Text("Default Grid Mode", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        WhiteboardGridMode.entries.forEach { gm ->
                            val active = prefGrid == gm
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) EmeraldDim else SlateElevated)
                                    .clickable { prefGrid = gm }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(gm.label, style = MaterialTheme.typography.labelSmall, color = if (active) EmeraldFocus else palette.textPrimary)
                            }
                        }
                    }
                    Text("Default Paper Color", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            0L to "Theme",
                            0xFF0B0E17L to "Obsidian",
                            0xFFFDF8ECL to "Ivory",
                            0xFFFFFFFFL to "White",
                            0xFF0B192CL to "Blueprint"
                        ).forEach { (argb, lbl) ->
                            val active = prefPaperBg == argb
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) IndigoDim else SlateElevated)
                                    .clickable { prefPaperBg = argb }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(lbl, style = MaterialTheme.typography.labelSmall, color = if (active) IndigoBright else palette.textPrimary)
                            }
                        }
                    }
                    var customPaperHex by remember(prefPaperBg) {
                        mutableStateOf(
                            if (prefPaperBg == 0L) "" else String.format("#%06X", (prefPaperBg and 0xFFFFFFL).toInt())
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(resolvePaperColor(prefPaperBg, palette.surface))
                                .border(1.dp, palette.border, CircleShape)
                        )
                        OutlinedTextField(
                            value = customPaperHex,
                            onValueChange = { raw ->
                                customPaperHex = raw.take(7)
                                val clean = raw.trim().removePrefix("#")
                                if (clean.length == 6) {
                                    clean.toLongOrNull(16)?.let { rgb ->
                                        prefPaperBg = 0xFF000000L or rgb
                                    }
                                }
                            },
                            label = { Text("Custom Paper Hex (#RRGGBB)", fontSize = 10.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    }
                    if (settingsSection == "Export & Backup") {
                        Text("Keep notebook export actions in one place. Imports and exports stay on-device until you share them.", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(modifier = Modifier.weight(1f), onClick = { pdfPicker.launch(arrayOf("application/pdf")) }) { Text("Import PDF") }
                            Button(modifier = Modifier.weight(1f), enabled = !isExportingPdf, onClick = exportAndSharePdf) { Text(if (isExportingPdf) "Exporting…" else "Export PDF") }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateNotebookPreferences(
                        NotebookUserPreferences(
                            smartInkRefinement = prefSmartInk,
                            autoSolveMathEnabled = prefAutoSolveMath,
                            barrelPrimaryAction = prefBarrelPrimary,
                            barrelHoldAction = prefBarrelHold,
                            barrelSecondaryAction = prefBarrelSecondary,
                            barrelExtraAction = prefBarrelExtra,
                            barrelDoubleTapAction = prefBarrelDoubleTap,
                            handsScrollPanOnly = prefHandsScrollPanOnly,
                            defaultGridMode = prefGrid,
                            defaultPaperBackgroundArgb = prefPaperBg,
                            defaultStrokeThickness = prefThickness,
                            defaultPalmGuard = prefPalmGuard,
                            customColorSwatches = uiState.notebookPreferences.customColorSwatches
                        )
                    )
                    setNotebookSettingsVisible(false)
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { setNotebookSettingsVisible(false) }) { Text("Cancel") }
            }
        )
    }

    if (showCustomColorDialog) {
        CustomColorPickerDialog(
            initialColorArgb = wbState.selectedColorArgb,
            savedSwatches = wbState.customColorSwatches,
            onSelectColor = { chosen ->
                if (attachedVm != null) attachedVm.addCustomColorSwatch(chosen) else onSelectColor(chosen)
            },
            onDismiss = { showCustomColorDialog = false }
        )
    }

    if (showPaperGridDialog) {
        PaperAndGridDialog(
            currentGridMode = wbState.gridMode,
            currentPaperArgb = wbState.paperBackgroundArgb,
            onSelectGrid = { gm ->
                if (attachedVm != null) attachedVm.setWhiteboardGridMode(gm) else onSetGridMode(gm)
            },
            onSelectPaperArgb = { argb ->
                attachedVm?.setPaperBackgroundColor(argb)
            },
            onDismiss = { showPaperGridDialog = false }
        )
    }

    if (showEditPinnedFormulaDialog) {
        var formulaInput by remember(uiState.pinnedFormulaText) {
            mutableStateOf(uiState.pinnedFormulaText ?: "")
        }
        val subjectPresets = when (uiState.selectedFolder) {
            "Physics" -> listOf(
                "τ = Iα  •  L = Iω  •  KE_rot = ½Iω²",
                "v² = u² + 2as  •  F = dp/dt  •  W = ∫F·dr",
                "E = hν = hc/λ  •  λ = h/mv  •  PV = nRT"
            )
            "Chemistry" -> listOf(
                "pH = pKa + log([A⁻]/[HA])  •  ΔG° = -RT ln K",
                "E_cell = E°_cell - (0.0591/n) log Q",
                "k = A e^(-Ea/RT)  •  t½ = 0.693/k"
            )
            "Maths" -> listOf(
                "∫u dv = uv - ∫v du  •  sin²θ + cos²θ = 1",
                "x = (-b ± √(b²-4ac))/2a  •  e^(iθ) = cosθ + i sinθ",
                "d/dx(u/v) = (v u' - u v')/v²"
            )
            else -> listOf(
                "SELECT * FROM table WHERE cond ORDER BY col DESC;"
            )
        }
        AlertDialog(
            onDismissRequest = { showEditPinnedFormulaDialog = false },
            containerColor = palette.surface,
            title = { Text("Pin Formula / Reference", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = formulaInput,
                        onValueChange = { formulaInput = it },
                        label = { Text("Formula or reminder to pin above canvas") },
                        minLines = 2,
                        colors = roomFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Quick Presets (${uiState.selectedFolder})", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    subjectPresets.forEach { preset ->
                        Text(
                            text = preset,
                            style = MaterialTheme.typography.labelSmall,
                            color = IndigoBright,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(SlateElevated)
                                .clickable { formulaInput = preset }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSetPinnedFormula(formulaInput)
                    formulaStripExpanded = true
                    showEditPinnedFormulaDialog = false
                }) {
                    Text("Pin")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    onSetPinnedFormula(null)
                    showEditPinnedFormulaDialog = false
                }) { Text("Reset Default") }
            }
        )
    }

    val ocrText = uiState.ocrExtractedText
    if (ocrText != null) {
        var editableOcr by remember(ocrText) { mutableStateOf(ocrText) }
        AlertDialog(
            onDismissRequest = { attachedVm?.clearOcrExtractedText() },
            containerColor = palette.surface,
            title = { Text("ML Kit OCR Extracted Text", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editableOcr,
                        onValueChange = { editableOcr = it },
                        minLines = 4,
                        maxLines = 8,
                        colors = roomFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("OCR Text", editableOcr))
                            Toast.makeText(context, "Copied OCR text", Toast.LENGTH_SHORT).show()
                        }) { Text("Copy") }
                        TextButton(onClick = {
                            onSetPinnedFormula(editableOcr.replace('\n', ' ').take(140))
                            formulaStripExpanded = true
                            attachedVm?.clearOcrExtractedText()
                        }) { Text("Pin to Strip") }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCommitText(0.08f, 0.16f, editableOcr)
                    attachedVm?.clearOcrExtractedText()
                }) {
                    Text("Place on Page")
                }
            },
            dismissButton = {
                TextButton(onClick = { attachedVm?.clearOcrExtractedText() }) { Text("Close") }
            }
        )
    }


    if (showPageGridDialog && deck != null) {
        Dialog(
            onDismissRequest = { showPageGridDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .fillMaxHeight(0.84f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.border, RoundedCornerShape(20.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${uiState.selectedFolder} • ${deck.pages.size} Pages",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { showPageGridDialog = false }, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Page Grid", tint = palette.textSecondary)
                    }
                }
                // Subject Folder Switcher Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    uiState.folders.forEach { folder ->
                        val active = folder == uiState.selectedFolder
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (active) IndigoDim else SlateElevated)
                                .border(1.dp, if (active) IndigoBright else SlateBorder, RoundedCornerShape(50))
                                .clickable { onSelectFolder(folder) }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = folder,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) IndigoBright else palette.textSecondary,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(EmeraldDim.copy(alpha = 0.45f))
                            .border(1.dp, EmeraldFocus.copy(alpha = 0.6f), RoundedCornerShape(50))
                            .clickable {
                                showPageGridDialog = false
                                showNewFolderDialog = true
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("+ Folder", style = MaterialTheme.typography.labelSmall, color = EmeraldFocus, fontWeight = FontWeight.Bold)
                    }
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(if (isLandscape) 3 else 2),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    gridItemsIndexed(deck.pages, key = { _, p -> p.pageId }) { idx, page ->
                        val isCurrent = idx == deck.safePageIndex
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.bg)
                                .border(
                                    width = if (isCurrent) 2.dp else 1.dp,
                                    color = if (isCurrent) palette.primaryBright else palette.border,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    onJumpToPage(idx)
                                    showPageGridDialog = false
                                }
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(108.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(paperBgColor)
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val pw = size.width
                                    val ph = size.height
                                    val thumbPath = androidx.compose.ui.graphics.Path()
                                    for (s in page.strokes) {
                                        if (s.points.isEmpty()) continue
                                        val c = (if (s.isEraser) paperBgColor else Color(s.colorArgb)).copy(alpha = s.alpha.coerceIn(0.1f, 1f))
                                        val sw = (s.thickness * 0.35f).coerceIn(1f, 3.5f)
                                        if (s.points.size == 1) {
                                            drawCircle(c, 2.5f, Offset(s.points[0].x * pw, s.points[0].y * ph))
                                        } else {
                                            when (s.shape) {
                                                "rectangle" -> {
                                                    val x0 = kotlin.math.min(s.points.first().x, s.points.last().x) * pw
                                                    val y0 = kotlin.math.min(s.points.first().y, s.points.last().y) * ph
                                                    val rw = kotlin.math.abs(s.points.last().x - s.points.first().x) * pw
                                                    val rh = kotlin.math.abs(s.points.last().y - s.points.first().y) * ph
                                                    drawRect(c, Offset(x0, y0), Size(rw, rh), style = Stroke(sw))
                                                }
                                                "circle" -> {
                                                    val x0 = kotlin.math.min(s.points.first().x, s.points.last().x) * pw
                                                    val y0 = kotlin.math.min(s.points.first().y, s.points.last().y) * ph
                                                    val rw = kotlin.math.abs(s.points.last().x - s.points.first().x) * pw
                                                    val rh = kotlin.math.abs(s.points.last().y - s.points.first().y) * ph
                                                    drawOval(c, Offset(x0, y0), Size(rw, rh), style = Stroke(sw))
                                                }
                                                "triangle" -> {
                                                    if (s.points.size >= 3) {
                                                        thumbPath.reset()
                                                        thumbPath.moveTo(s.points[0].x * pw, s.points[0].y * ph)
                                                        thumbPath.lineTo(s.points[1].x * pw, s.points[1].y * ph)
                                                        thumbPath.lineTo(s.points[2].x * pw, s.points[2].y * ph)
                                                        thumbPath.close()
                                                        drawPath(thumbPath, c, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                                    }
                                                }
                                                "line", "dashed_line", "arrow" -> {
                                                    val p0 = Offset(s.points.first().x * pw, s.points.first().y * ph)
                                                    val p1 = Offset(s.points.last().x * pw, s.points.last().y * ph)
                                                    drawLine(c, p0, p1, strokeWidth = sw, cap = StrokeCap.Round)
                                                    if (s.shape == "arrow") {
                                                        val angle = kotlin.math.atan2((p1.y - p0.y).toDouble(), (p1.x - p0.x).toDouble())
                                                        val head = 6f
                                                        val wing = Math.toRadians(28.0)
                                                        drawLine(c, p1, Offset(p1.x - (head * kotlin.math.cos(angle - wing)).toFloat(), p1.y - (head * kotlin.math.sin(angle - wing)).toFloat()), strokeWidth = sw)
                                                        drawLine(c, p1, Offset(p1.x - (head * kotlin.math.cos(angle + wing)).toFloat(), p1.y - (head * kotlin.math.sin(angle + wing)).toFloat()), strokeWidth = sw)
                                                    }
                                                }
                                                else -> {
                                                    thumbPath.reset()
                                                    thumbPath.moveTo(s.points[0].x * pw, s.points[0].y * ph)
                                                    if (s.points.size == 2) {
                                                        thumbPath.lineTo(s.points[1].x * pw, s.points[1].y * ph)
                                                    } else {
                                                        for (i in 1 until s.points.lastIndex) {
                                                            val cx = s.points[i].x * pw
                                                            val cy = s.points[i].y * ph
                                                            val mx = (cx + s.points[i + 1].x * pw) * 0.5f
                                                            val my = (cy + s.points[i + 1].y * ph) * 0.5f
                                                            thumbPath.quadraticTo(cx, cy, mx, my)
                                                        }
                                                        thumbPath.lineTo(s.points.last().x * pw, s.points.last().y * ph)
                                                    }
                                                    drawPath(thumbPath, c, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                                }
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = "P${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isCurrent) palette.primaryBright else palette.textSecondary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(4.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(palette.surface.copy(alpha = 0.88f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Dup",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = IndigoBright,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onDuplicatePage(idx) }
                                        .padding(horizontal = 5.dp, vertical = 3.dp)
                                )
                                Text(
                                    text = "+After",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldFocus,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onInsertPageAfter(idx) }
                                        .padding(horizontal = 5.dp, vertical = 3.dp)
                                )
                                Text(
                                    text = "Del",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (deck.pages.size > 1) CrimsonAlert else TextMuted,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable(enabled = deck.pages.size > 1) { onDeletePage(idx) }
                                        .padding(horizontal = 5.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("New Subject Folder") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Folder name (e.g. Organic Chem)") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onCreateFolder(newFolderName)
                    newFolderName = ""
                    showNewFolderDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showTextDialog) {
        AlertDialog(
            onDismissRequest = { showTextDialog = false },
            title = { Text("Add Text Box") },
            text = {
                OutlinedTextField(
                    value = pendingTextInput,
                    onValueChange = { pendingTextInput = it },
                    label = { Text("Note / formula text") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onCommitText(pendingTextNorm.x, pendingTextNorm.y, pendingTextInput)
                    pendingTextInput = ""
                    showTextDialog = false
                }) { Text("Place") }
            },
            dismissButton = {
                TextButton(onClick = { showTextDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showPlotterDialog) {
        InteractiveFunctionPlotterDialog(
            onInsertPlot = { expr ->
                onCommitCustomItem(
                    "plot",
                    listOf(NormalizedPoint(0.18f, 0.22f), NormalizedPoint(0.78f, 0.62f)),
                    expr,
                    0xFF00F5D4L
                )
                showPlotterDialog = false
            },
            onDismiss = { showPlotterDialog = false }
        )
    }

    if (showMindMapDialog) {
        AlertDialog(
            onDismissRequest = { showMindMapDialog = false },
            title = { Text("Spider-Node Mind-Map") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = mindMapHubInput,
                        onValueChange = { mindMapHubInput = it },
                        label = { Text("Central Topic") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = mindMapBranchesInput,
                        onValueChange = { mindMapBranchesInput = it },
                        label = { Text("Branches (one per line or comma-separated)") },
                        minLines = 3
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val branches = mindMapBranchesInput
                        .split("\n", ",")
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                    onCommitMindMap(mindMapHubInput.ifBlank { uiState.selectedFolder }, branches)
                    showMindMapDialog = false
                }) { Text("Generate") }
            },
            dismissButton = {
                TextButton(onClick = { showMindMapDialog = false }) { Text("Cancel") }
            }
        )
    }

    val pdfTargetUri = pendingPdfUri
    if (pdfTargetUri != null && pendingPdfPageCount > 1) {
        val currentPick = (selectedPdfPageInput.toIntOrNull() ?: 1).coerceIn(1, pendingPdfPageCount)
        AlertDialog(
            onDismissRequest = { pendingPdfUri = null },
            title = { Text("Import DPP / PDF Page") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Select page (1 – $pendingPdfPageCount) to attach onto the current dot-grid slide:",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(
                            onClick = { selectedPdfPageInput = (currentPick - 1).coerceAtLeast(1).toString() },
                            enabled = currentPick > 1
                        ) { Text("Prev") }
                        OutlinedTextField(
                            value = selectedPdfPageInput,
                            onValueChange = { v -> selectedPdfPageInput = v.filter { it.isDigit() }.take(4) },
                            label = { Text("Page") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { selectedPdfPageInput = (currentPick + 1).coerceAtMost(pendingPdfPageCount).toString() },
                            enabled = currentPick < pendingPdfPageCount
                        ) { Text("Next") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val pageIdx = (currentPick - 1).coerceIn(0, pendingPdfPageCount - 1)
                    val targetUri = pdfTargetUri
                    pendingPdfUri = null
                    ioScope.launch {
                        val imgPath = withContext(Dispatchers.IO) {
                            NotesStorage.importPdfPageAsMedia(context, targetUri, pageIdx)
                        }
                        if (imgPath != null) {
                            onCommitPhoto(0.05f, 0.05f, imgPath)
                            Toast.makeText(context, "Imported page ${pageIdx + 1}", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Failed to render PDF page", Toast.LENGTH_SHORT).show()
                        }
                    }
                }) { Text("Import Page") }
            },
            dismissButton = {
                TextButton(onClick = { pendingPdfUri = null }) { Text("Cancel") }
            }
        )
    }
}
