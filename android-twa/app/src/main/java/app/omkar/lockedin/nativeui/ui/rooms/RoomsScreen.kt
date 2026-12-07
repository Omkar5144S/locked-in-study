package app.omkar.lockedin.nativeui.ui.rooms

import android.content.ClipData
import android.content.ContentValues
import android.content.Intent
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Paint
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.isBackPressed
import androidx.compose.ui.input.pointer.isForwardPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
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
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Palette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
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
import androidx.compose.ui.input.pointer.PointerType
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
                onOpenNotebook = onOpenNotebook,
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
    maxZoom: Float
) {
    val w = size.width
    val h = size.height
    val isLightPaper = paperColor.luminance() > 0.5f
    val gridInk = if (isLightPaper) Color(0xFF1E293B) else Color.White
    val z = zoomScale.coerceIn(minZoom, maxZoom)
    when (gridMode) {
        WhiteboardGridMode.NONE -> Unit
        WhiteboardGridMode.DOTS -> {
            val step = 24.dp.toPx()
            val dotRadius = 1.35.dp.toPx() / kotlin.math.sqrt(z)
            val alpha = if (isLightPaper) 0.28f else 0.16f
            var gx = step
            while (gx < w) {
                var gy = step
                while (gy < h) {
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
            var gy = step
            while (gy < h) {
                drawLine(gridInk.copy(alpha = alpha), Offset(0f, gy), Offset(w, gy), strokeWidth = lineW)
                gy += step
            }
        }
        WhiteboardGridMode.CORNELL -> {
            val lineW = 1.1f / z
            val headerY = h * 0.10f
            val summaryY = h * 0.84f
            val cueX = w * 0.27f
            val ruleColor = CrimsonAlert.copy(alpha = if (isLightPaper) 0.45f else 0.35f)
            drawLine(ruleColor, Offset(0f, headerY), Offset(w, headerY), strokeWidth = lineW * 1.4f)
            drawLine(ruleColor, Offset(cueX, headerY), Offset(cueX, summaryY), strokeWidth = lineW * 1.4f)
            drawLine(ruleColor, Offset(0f, summaryY), Offset(w, summaryY), strokeWidth = lineW * 1.4f)
            val step = 26.dp.toPx()
            val alpha = if (isLightPaper) 0.22f else 0.12f
            var gy = headerY + step
            while (gy < summaryY) {
                drawLine(gridInk.copy(alpha = alpha), Offset(cueX + 6.dp.toPx(), gy), Offset(w - 8.dp.toPx(), gy), strokeWidth = lineW)
                gy += step
            }
        }
        WhiteboardGridMode.SQUARE -> {
            val step = 24.dp.toPx()
            val lineW = 1f / z
            var ix = 1
            var gx = step
            while (gx < w) {
                val alpha = if (ix % 4 == 0) (if (isLightPaper) 0.24f else 0.18f) else (if (isLightPaper) 0.12f else 0.08f)
                drawLine(gridInk.copy(alpha = alpha), Offset(gx, 0f), Offset(gx, h), strokeWidth = lineW)
                gx += step
                ix++
            }
            var iy = 1
            var gy = step
            while (gy < h) {
                val alpha = if (iy % 4 == 0) (if (isLightPaper) 0.24f else 0.18f) else (if (isLightPaper) 0.12f else 0.08f)
                drawLine(gridInk.copy(alpha = alpha), Offset(0f, gy), Offset(w, gy), strokeWidth = lineW)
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
            var gy = -h
            while (gy < h * 2f) {
                drawLine(gridInk.copy(alpha = alpha), Offset(0f, gy), Offset(w, gy + w * tan30), strokeWidth = lineW)
                drawLine(gridInk.copy(alpha = alpha), Offset(0f, gy), Offset(w, gy - w * tan30), strokeWidth = lineW)
                gy += dy * 2f
            }
            var gx = step
            while (gx < w) {
                drawLine(gridInk.copy(alpha = alpha * 0.85f), Offset(gx, 0f), Offset(gx, h), strokeWidth = lineW)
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
                    listOf(2f, 6f, 12f, 18f).forEach { preset ->
                        val active = kotlin.math.abs(thickness - preset) < 0.8f
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (active) palette.primaryDim else palette.elevated)
                                .border(1.dp, if (active) palette.primaryBright else palette.border, RoundedCornerShape(50))
                                .clickable { onThicknessChange(preset) }
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text("${preset.toInt()}px", style = MaterialTheme.typography.labelSmall, color = if (active) palette.primaryBright else palette.textSecondary, fontSize = 10.sp)
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close size slider",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(16.dp).clickable(onClick = onDismiss)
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
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) IndigoDim else SlateElevated)
                                .border(1.dp, if (active) IndigoBright else SlateBorder, RoundedCornerShape(8.dp))
                                .clickable { onSelectGrid(gm) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(gm.label, style = MaterialTheme.typography.labelSmall, color = if (active) IndigoBright else TextPrimary)
                        }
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
    onCommitStrokeWithWidths: (List<NormalizedPoint>, List<Float>) -> Unit = { pts, _ -> onCommitStroke(pts) },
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
                .background(Color(0xFF0E1420))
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
                    IconButton(onClick = onToggleCollapsed, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = if (wbState.isCollapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                            contentDescription = if (wbState.isCollapsed) "Expand whiteboard" else "Collapse whiteboard",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(onClick = onToggleFullscreen, modifier = Modifier.size(32.dp)) {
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
                                .size(22.dp)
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
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (wbState.gridMode != WhiteboardGridMode.NONE) IndigoDim else SlateElevated)
                            .clickable(onClick = onCycleGrid)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(wbState.gridMode.label, style = MaterialTheme.typography.labelSmall, color = if (wbState.gridMode != WhiteboardGridMode.NONE) IndigoBright else TextSecondary, maxLines = 1, softWrap = false)
                    }
                    Box(
                        modifier = Modifier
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
                    IconButton(onClick = onSnapShape, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = "Snap shape", tint = EmeraldFocus, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onUndo, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", tint = TextSecondary, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onRedo, enabled = wbState.canRedo, modifier = Modifier.size(30.dp)) {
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
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Export PNG", tint = IndigoBright, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onClear, modifier = Modifier.size(30.dp)) {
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
                        .background(Color(0xFF101722))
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
                                    WhiteboardModel.hitTestSelectionHandle(startPt, selectedBounds)
                                } else null

                                if (hitHandle != null && currentSelected != null) {
                                    var prevNorm = startPt
                                    var workingStroke: SharedStroke = currentSelected
                                    activeHandlePreview = workingStroke
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val pressed = event.changes.filter { it.pressed }
                                        if (pressed.isEmpty()) break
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
                                    if (!inTransformGesture) {
                                        onUpdateStroke(workingStroke)
                                    }
                                    activeHandlePreview = null
                                    return@awaitEachGesture
                                }

                                activePoints.clear()
                                activePoints.add(startPt)
                                isDrawing = true

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) break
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

                                if (!inTransformGesture && isDrawing && activePoints.isNotEmpty()) {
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
                        maxZoom = 4.0f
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
                        val color = baseColor.copy(alpha = stroke.alpha.coerceIn(0.1f, 1f))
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
                        val handleRadius = 7.dp.toPx()
                        listOf(
                            Offset(left, top),
                            Offset(left + bw, top),
                            Offset(left, top + bh),
                            Offset(left + bw, top + bh)
                        ).forEach { corner ->
                            drawCircle(Color.White, radius = handleRadius, center = corner)
                            drawCircle(IndigoBright, radius = handleRadius, center = corner, style = Stroke(2.2f))
                        }
                        val centerPt = Offset(left + bw * 0.5f, top + bh * 0.5f)
                        drawCircle(IndigoBright, radius = handleRadius * 0.9f, center = centerPt)
                        drawCircle(Color.White, radius = handleRadius * 0.45f, center = centerPt)
                    }
                    if (activePoints.isNotEmpty()) {
                        val isHi = wbState.tool == WhiteboardTool.HIGHLIGHTER
                        val previewColor = (if (wbState.tool == WhiteboardTool.ERASER) Color(0xFF101722) else Color(wbState.selectedColorArgb))
                            .copy(alpha = if (isHi) 0.35f else 1f)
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
            Box(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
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
private fun RoomsLobbyContent(
    uiState: RoomsUiState,
    onRefreshDirectory: () -> Unit,
    onJoinCodeChange: (String) -> Unit,
    onJoinByCode: () -> Unit,
    onJoinPublicRoom: (StudyRoom) -> Unit,
    onCreateRoom: (name: String, subject: String, isPrivate: Boolean) -> Unit,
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
                            imageVector = Icons.Rounded.MenuBook,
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
                visible = uiState.isEnteringRoom,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(IndigoDim.copy(alpha = 0.45f))
                        .border(1.dp, IndigoBright.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.2.dp,
                        color = IndigoBright
                    )
                    Text(
                        text = uiState.enteringStatusText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
        } else if (!uiState.statusBanner.isNullOrBlank() && !uiState.isOfflineMode) {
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
                        onClick = onJoinByCode,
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

        if (visibleRooms.isEmpty() && !uiState.isLoadingDirectory) {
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
                        text = "No public rooms active right now",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "Tap Create to start a 6-character room and invite peers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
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
                    onJoin = { onJoinPublicRoom(room) },
                    modifier = Modifier.tactileStaggeredEntrance(index)
                )
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }

    if (showCreateDialog) {
        CreateRoomDialog(
            defaultSubject = uiState.studentSubject,
            streams = uiState.availableStreams,
            initialStreamId = uiState.selectedStreamId,
            onCreate = { name, subject, isPrivate ->
                showCreateDialog = false
                onCreateRoom(name, subject, isPrivate)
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
                        color = TextPrimary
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
                        label = if (mediaState.batterySaver) "Saver On" else "Data Saver",
                        active = mediaState.batterySaver,
                        icon = Icons.Rounded.Hearing,
                        onClick = { onSetBatterySaver(!mediaState.batterySaver) },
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
                    Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = EmeraldFocus, modifier = Modifier.size(16.dp))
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
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.messages.takeLast(8).forEach { msg ->
                            ChatMessageBubble(msg)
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
            .clip(RoundedCornerShape(14.dp))
            .background(SlateSurface)
            .border(
                1.dp,
                if (speakerLevel > 0.12f) EmeraldFocus.copy(alpha = speakerLevel.coerceIn(0f, 1f)) else if (peer.isSelf) IndigoPrimary.copy(alpha = 0.6f) else SlateBorder,
                RoundedCornerShape(14.dp)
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
                if (!peer.isSelf) Text(mediaState.peerConnectionStates[peer.peerId] ?: "Joining…", style = MaterialTheme.typography.labelSmall,
                    color = if (mediaState.peerConnectionStates[peer.peerId] == "Connected") EmeraldFocus else AmberStreak, maxLines = 1)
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
private fun ChatMessageBubble(msg: RoomMessage) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (msg.isSelf) IndigoDim.copy(alpha = 0.35f) else SlateElevated)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = if (msg.isSelf) "${msg.senderName} (You)" else msg.senderName,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (msg.isSelf) IndigoBright else EmeraldFocus
        )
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
    onCommitStrokeWithWidths: (List<NormalizedPoint>, List<Float>) -> Unit = { pts, _ -> onCommitStroke(pts) },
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
            onLaunchFlashcards = onLaunchFlashcards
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
        if (looksLikeFormula) {
            val cleanLatex = text.trim().removePrefix("$$").removeSuffix("$$").removePrefix("$").removeSuffix("$")
            val node = FormulaParser.parse(cleanLatex)
            val fontSizePx = 15.sp.toPx()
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
            "circle" -> {
                val x0 = kotlin.math.min(pts.first().x, pts.last().x) * w
                val y0 = kotlin.math.min(pts.first().y, pts.last().y) * h
                val rw = kotlin.math.abs(pts.last().x - pts.first().x) * w
                val rh = kotlin.math.abs(pts.last().y - pts.first().y) * h
                drawOval(color, Offset(x0, y0), Size(rw, rh), style = Stroke(width))
            }
            "triangle" -> {
                if (pts.size >= 3) {
                    reusablePath.reset()
                    reusablePath.moveTo(pts[0].x * w, pts[0].y * h)
                    reusablePath.lineTo(pts[1].x * w, pts[1].y * h)
                    reusablePath.lineTo(pts[2].x * w, pts[2].y * h)
                    reusablePath.close()
                    drawPath(reusablePath, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
            else -> {
                val isBrushStyle = penStyleId == PenStyle.BRUSH.id && dash == null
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
                        color.copy(alpha = (color.alpha * 0.24f).coerceIn(0.05f, 0.3f)),
                        style = Stroke(width * 1.45f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                if (pointWidths.size == pts.size && pts.size >= 2 && dash == null && penStyleId != PenStyle.BALLPOINT.id) {
                    if (pts.size == 2) {
                        val segW = ((pointWidths[0] + pointWidths[1]) * 0.5f).coerceAtLeast(0.8f)
                        drawLine(
                            color = color,
                            start = Offset(pts[0].x * w, pts[0].y * h),
                            end = Offset(pts[1].x * w, pts[1].y * h),
                            strokeWidth = segW,
                            cap = StrokeCap.Round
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
                                color,
                                style = Stroke(segW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                            prevMidX = midX
                            prevMidY = midY
                        }
                        val lastW = pointWidths.last().coerceAtLeast(0.8f)
                        drawLine(
                            color = color,
                            start = Offset(prevMidX, prevMidY),
                            end = Offset(pts.last().x * w, pts.last().y * h),
                            strokeWidth = lastW,
                            cap = StrokeCap.Round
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
                    drawPath(reusablePath, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dash))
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
        Canvas(
            modifier = Modifier
                .size(width = 96.dp, height = 62.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF070A12))
        ) {
            var worldMinX = minOf(0f, vpLeft)
            var worldMinY = minOf(0f, vpTop)
            var worldMaxX = maxOf(1f, vpRight)
            var worldMaxY = maxOf(1f, vpBottom)
            for (s in strokes) {
                val b = WhiteboardModel.computeStrokeBounds(s) ?: continue
                if (b.minX < worldMinX) worldMinX = b.minX
                if (b.minY < worldMinY) worldMinY = b.minY
                if (b.maxX > worldMaxX) worldMaxX = b.maxX
                if (b.maxY > worldMaxY) worldMaxY = b.maxY
            }
            val spanX = (worldMaxX - worldMinX).coerceAtLeast(0.5f)
            val spanY = (worldMaxY - worldMinY).coerceAtLeast(0.5f)
            fun mapX(nx: Float): Float = ((nx - worldMinX) / spanX) * size.width
            fun mapY(ny: Float): Float = ((ny - worldMinY) / spanY) * size.height

            for (s in strokes) {
                val b = WhiteboardModel.computeStrokeBounds(s) ?: continue
                val sx = mapX(b.minX)
                val sy = mapY(b.minY)
                val sw = (mapX(b.maxX) - sx).coerceAtLeast(2f)
                val sh = (mapY(b.maxY) - sy).coerceAtLeast(2f)
                drawRect(
                    color = Color(s.colorArgb).copy(alpha = 0.72f),
                    topLeft = Offset(sx, sy),
                    size = Size(sw, sh)
                )
            }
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
    onCommitStrokeWithWidths: (List<NormalizedPoint>, List<Float>) -> Unit = { pts, _ -> onCommitStroke(pts) },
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
    val roughSheetStrokes = remember { mutableStateListOf<List<NormalizedPoint>>() }
    val roughSheetActivePts = remember { mutableStateListOf<NormalizedPoint>() }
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
    val dockActivePoints = remember { mutableStateListOf<NormalizedPoint>() }
    val dockActiveWidths = remember { mutableStateListOf<Float>() }
    var lassoSelectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showLassoMistakePicker by remember { mutableStateOf(false) }
    var activeGroupPreview by remember { mutableStateOf<List<SharedStroke>?>(null) }
    val activePointWidths = remember { mutableStateListOf<Float>() }
    var holdSnapPreview by remember { mutableStateOf<Pair<String, List<NormalizedPoint>>?>(null) }
    var holdSnapJob by remember { mutableStateOf<Job?>(null) }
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
    val activePoints = remember { mutableStateListOf<NormalizedPoint>() }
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
    val latestSmartRefine by rememberUpdatedState(
        uiState.activeDeck?.smartInkRefinement ?: uiState.notebookPreferences.smartInkRefinement
    )
    val textMeasurer = rememberTextMeasurer()
    val reusablePath = remember { Path() }
    val defaultInkTextColor = if (isLightPaper) Color(0xFF111827) else palette.textPrimary
    val textPaint = remember(defaultInkTextColor) {
        Paint().apply {
            isAntiAlias = true
            color = defaultInkTextColor.toArgb()
            textSize = 36f
        }
    }
    val selectionDash = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }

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
                            onRedo(); true
                        }
                        keyEvent.isCtrlPressed && keyEvent.key == Key.Z -> {
                            onUndo(); true
                        }
                        keyEvent.isCtrlPressed && keyEvent.key == Key.Y -> {
                            onRedo(); true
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
                .pointerInput(canvasSize) {
                    awaitEachGesture {
                        var downEvent = awaitPointerEvent()
                        while (downEvent.changes.none { it.pressed }) downEvent = awaitPointerEvent()
                        val firstDown = downEvent.changes.first { it.pressed }
                        val downPos = firstDown.position
                        val downTime = System.currentTimeMillis()
                        var inTransformGesture = false
                        var isDrawing = false
                        var movedDistance = 0f

                        val startPt = WhiteboardModel.mapScreenToNormalizedCanvas(
                            screenX = firstDown.position.x,
                            screenY = firstDown.position.y,
                            canvasWidth = canvasSize.width.toFloat(),
                            canvasHeight = canvasSize.height.toFloat(),
                            zoomScale = latestZoom,
                            panOffsetX = latestPanX,
                            panOffsetY = latestPanY,
                            unrestricted = isInfiniteBoard
                        )

                        // 0. Interactive On-Canvas Straightedge Ruler (rotate handle, body drag, or edge snap)
                        val rulerHit = WhiteboardModel.hitTestRuler(
                            screenX = firstDown.position.x,
                            screenY = firstDown.position.y,
                            ruler = latestRulerState,
                            canvasWidthPx = canvasSize.width.toFloat(),
                            canvasHeightPx = canvasSize.height.toFloat()
                        )
                        if (rulerHit.zone == WhiteboardModel.RulerHitZone.ROTATE_HANDLE) {
                            val rcx = latestRulerState.centerX * canvasSize.width.toFloat()
                            val rcy = latestRulerState.centerY * canvasSize.height.toFloat()
                            val startPointerAngle = Math.toDegrees(
                                kotlin.math.atan2(
                                    (firstDown.position.y - rcy).toDouble(),
                                    (firstDown.position.x - rcx).toDouble()
                                )
                            ).toFloat()
                            val baseAngle = latestRulerState.angleDeg
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break
                                val ch = pressed.first()
                                ch.consume()
                                val curAngle = Math.toDegrees(
                                    kotlin.math.atan2(
                                        (ch.position.y - rcy).toDouble(),
                                        (ch.position.x - rcx).toDouble()
                                    )
                                ).toFloat()
                                rulerState = latestRulerState.copy(
                                    angleDeg = WhiteboardModel.snapRulerAngle(baseAngle + (curAngle - startPointerAngle))
                                )
                            }
                            return@awaitEachGesture
                        }
                        if (rulerHit.zone == WhiteboardModel.RulerHitZone.BODY) {
                            var prevRulerPos = firstDown.position
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break
                                val ch = pressed.first()
                                ch.consume()
                                val cw = canvasSize.width.toFloat().coerceAtLeast(1f)
                                val chPx = canvasSize.height.toFloat().coerceAtLeast(1f)
                                val dxNorm = (ch.position.x - prevRulerPos.x) / cw
                                val dyNorm = (ch.position.y - prevRulerPos.y) / chPx
                                rulerState = latestRulerState.copy(
                                    centerX = (latestRulerState.centerX + dxNorm).coerceIn(0.06f, 0.94f),
                                    centerY = (latestRulerState.centerY + dyNorm).coerceIn(0.06f, 0.94f)
                                )
                                prevRulerPos = ch.position
                            }
                            return@awaitEachGesture
                        }
                        val rulerEdgeHitSign = if (rulerHit.zone == WhiteboardModel.RulerHitZone.EDGE_SNAP) {
                            rulerHit.edgeSign
                        } else null

                        // "Hands = Scroll / Pan Only" when using a stylus: single-finger or multi-finger touch pans/zooms
                        val isStylusInput = firstDown.type == PointerType.Stylus
                        val barrelLasso = isStylusInput &&
                            (downEvent.buttons.isPrimaryPressed || downEvent.buttons.isSecondaryPressed)
                        if (latestPrefs.handsScrollPanOnly && !isStylusInput) {
                            var prevTouchPos = downPos
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break
                                if (pressed.size >= 2) {
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    if (zoomChange != 1f || panChange != Offset.Zero) {
                                        val nextZoom = (latestZoom * zoomChange).coerceIn(minZoom, maxZoom)
                                        onZoomPan(nextZoom, latestPanX + panChange.x, latestPanY + panChange.y)
                                    }
                                    event.changes.forEach { it.consume() }
                                } else {
                                    val ch = pressed.first()
                                    ch.consume()
                                    val dx = ch.position.x - prevTouchPos.x
                                    val dy = ch.position.y - prevTouchPos.y
                                    if (dx != 0f || dy != 0f) {
                                        onZoomPan(latestZoom, latestPanX + dx, latestPanY + dy)
                                    }
                                    prevTouchPos = ch.position
                                }
                            }
                            return@awaitEachGesture
                        }

                        // Resolve Stylus Barrel Button mapping (Primary / Secondary / Extra)
                        fun mapActionToTempTool(action: String): WhiteboardTool? = when (action) {
                            "Eraser" -> WhiteboardTool.ERASER
                            "Lasso" -> WhiteboardTool.LASSO
                            "Laser" -> WhiteboardTool.LASER
                            else -> null
                        }
                        fun executeBarrelInstantAction(action: String): Boolean = when (action) {
                            "Pen ↔ Eraser" -> {
                                val next = if (latestTool == WhiteboardTool.ERASER) WhiteboardTool.PEN else WhiteboardTool.ERASER
                                onSelectTool(next)
                                gestureToastText = "Switched → ${if (next == WhiteboardTool.ERASER) "Eraser" else "Pen"}"
                                true
                            }
                            "Undo" -> {
                                onUndo()
                                gestureToastText = "Stylus Undo ↶"
                                true
                            }
                            "Redo" -> {
                                onRedo()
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
                                gestureToastText = "Zoom Window"
                                true
                            }
                            "Ink → Text" -> {
                                onRecognizeInk(canvasSize.width.toFloat(), canvasSize.height.toFloat())
                                true
                            }
                            else -> false
                        }

                        val downButtons = currentEvent.buttons
                        var effectiveTool = latestTool
                        if (isStylusInput) {
                            val mappedAction = when {
                                downButtons.isBackPressed || downButtons.isForwardPressed -> latestPrefs.barrelExtraAction
                                downButtons.isTertiaryPressed -> latestPrefs.barrelSecondaryAction
                                downButtons.isSecondaryPressed -> latestPrefs.barrelPrimaryAction
                                else -> null
                            }
                            if (mappedAction != null) {
                                val tempTool = mapActionToTempTool(mappedAction)
                                if (tempTool != null) {
                                    effectiveTool = tempTool
                                } else if (executeBarrelInstantAction(mappedAction)) {
                                    return@awaitEachGesture
                                }
                            }
                        }

                        // 1. Zoom Window viewfinder ownership (4 corners -> resize, interior -> move)
                        if (latestZoomWindowEnabled) {
                            val vf = latestViewfinder
                            val vfBounds = vf.toBounds()
                            val vfHandle = WhiteboardModel.hitTestSelectionHandle(startPt, vfBounds, hitRadius = 0.06f)
                                ?: if (startPt.x in vfBounds.left..vfBounds.right && startPt.y in vfBounds.top..vfBounds.bottom) {
                                    WhiteboardModel.SelectionHandle.CENTER
                                } else null
                            if (vfHandle != null) {
                                var prevNorm = startPt
                                var workingVf = vf
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) break
                                    if (pressed.size >= 2) {
                                        inTransformGesture = true
                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        if (zoomChange != 1f || panChange != Offset.Zero) {
                                            val nextZoom = (latestZoom * zoomChange).coerceIn(minZoom, maxZoom)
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
                                        workingVf = WhiteboardModel.transformZoomViewfinderByHandle(
                                            vf = workingVf,
                                            handle = vfHandle,
                                            deltaX = curNorm.x - prevNorm.x,
                                            deltaY = curNorm.y - prevNorm.y
                                        )
                                        onUpdateZoomViewfinder(workingVf)
                                        prevNorm = curNorm
                                    }
                                }
                                return@awaitEachGesture
                            }
                        }

                        // 2. Lasso group selection handles (4-corner scale + center move -> single atomic commit)
                        val groupStrokes = if (latestLassoIds.isNotEmpty()) {
                            latestStrokes.filter { it.id in latestLassoIds }
                        } else emptyList()
                        val groupBounds = if (groupStrokes.isNotEmpty()) WhiteboardModel.unionBounds(groupStrokes) else null
                        val groupHandle = if (groupBounds != null) {
                            WhiteboardModel.hitTestSelectionHandle(startPt, groupBounds)
                                ?: if (startPt.x in groupBounds.left..groupBounds.right && startPt.y in groupBounds.top..groupBounds.bottom) {
                                    WhiteboardModel.SelectionHandle.CENTER
                                } else null
                        } else null
                        if (groupHandle != null && groupBounds != null && groupStrokes.isNotEmpty()) {
                            var prevNorm = startPt
                            var workingGroup = groupStrokes
                            var workingBounds: WhiteboardModel.NormalizedBounds = groupBounds
                            activeGroupPreview = workingGroup
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break
                                if (pressed.size >= 2) {
                                    inTransformGesture = true
                                    activeGroupPreview = null
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    if (zoomChange != 1f || panChange != Offset.Zero) {
                                        val nextZoom = (latestZoom * zoomChange).coerceIn(minZoom, maxZoom)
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
                                        panOffsetY = latestPanY,
                                        unrestricted = isInfiniteBoard
                                    )
                                    workingGroup = WhiteboardModel.transformGroupStrokes(
                                        strokes = workingGroup,
                                        groupBounds = workingBounds,
                                        handle = groupHandle,
                                        deltaX = curNorm.x - prevNorm.x,
                                        deltaY = curNorm.y - prevNorm.y,
                                        unrestricted = isInfiniteBoard
                                    )
                                    workingBounds = WhiteboardModel.unionBounds(workingGroup) ?: workingBounds
                                    activeGroupPreview = workingGroup
                                    prevNorm = curNorm
                                }
                            }
                            if (!inTransformGesture) {
                                onUpdateStrokeGroup(workingGroup)
                            }
                            activeGroupPreview = null
                            return@awaitEachGesture
                        }

                        // 3. Single-item 4-corner resize handles + center move handle
                        val currentSelected = latestStrokes.firstOrNull { it.id == latestSelectedId }
                        val selectedBounds = currentSelected?.let { WhiteboardModel.strokeBounds(it) }
                        // A down outside the active item commits its current placement and
                        // immediately becomes the beginning of the next ink gesture.
                        if (currentSelected != null && selectedBounds != null &&
                            (startPt.x !in selectedBounds.left..selectedBounds.right ||
                                startPt.y !in selectedBounds.top..selectedBounds.bottom)
                        ) {
                            selectedStrokeId = null
                        }
                        val hitHandle = if (currentSelected != null && selectedBounds != null) {
                            WhiteboardModel.hitTestSelectionHandle(startPt, selectedBounds)
                        } else null

                        if (hitHandle != null && currentSelected != null) {
                            var prevNorm = startPt
                            var workingStroke: SharedStroke = currentSelected
                            activeHandlePreview = workingStroke
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break
                                if (pressed.size >= 2) {
                                    inTransformGesture = true
                                    activeHandlePreview = null
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    if (zoomChange != 1f || panChange != Offset.Zero) {
                                        val nextZoom = (latestZoom * zoomChange).coerceIn(minZoom, maxZoom)
                                        onZoomPan(nextZoom, latestPanX + panChange.x, latestPanY + panChange.y)
                                    }
                                    event.changes.forEach { it.consume() }
                                } else if (!inTransformGesture) {
                                    val ch = pressed.first()
                                    ch.consume()
                                    movedDistance = maxOf(
                                        movedDistance,
                                        kotlin.math.hypot((ch.position.x - downPos.x).toDouble(), (ch.position.y - downPos.y).toDouble()).toFloat()
                                    )
                                    val curNorm = WhiteboardModel.mapScreenToNormalizedCanvas(
                                        screenX = ch.position.x,
                                        screenY = ch.position.y,
                                        canvasWidth = canvasSize.width.toFloat(),
                                        canvasHeight = canvasSize.height.toFloat(),
                                        zoomScale = latestZoom,
                                        panOffsetX = latestPanX,
                                        panOffsetY = latestPanY,
                                        unrestricted = isInfiniteBoard
                                    )
                                    workingStroke = WhiteboardModel.transformStrokeByHandle(
                                        stroke = workingStroke,
                                        handle = hitHandle,
                                        deltaX = curNorm.x - prevNorm.x,
                                        deltaY = curNorm.y - prevNorm.y,
                                        unrestricted = isInfiniteBoard
                                    )
                                    activeHandlePreview = workingStroke
                                    prevNorm = curNorm
                                }
                            }
                            if (!inTransformGesture) {
                                onUpdateStroke(workingStroke)
                            }
                            activeHandlePreview = null
                            return@awaitEachGesture
                        }

                        val palmBlocked = latestPalmGuard &&
                            firstDown.type != PointerType.Stylus &&
                            effectiveTool !in setOf(WhiteboardTool.LASSO, WhiteboardTool.LASER)

                        val activeRulerEdgeSign = if (
                            rulerEdgeHitSign != null &&
                            effectiveTool in setOf(WhiteboardTool.PEN, WhiteboardTool.HIGHLIGHTER)
                        ) rulerEdgeHitSign else null

                        val isErasingGesture = !palmBlocked && effectiveTool == WhiteboardTool.ERASER && attachedVm != null
                        activePoints.clear()
                        activePointWidths.clear()
                        holdSnapPreview = null
                        holdSnapJob?.cancel()
                        if (!palmBlocked) {
                            if (isErasingGesture) {
                                attachedVm?.beginEraseGesture()
                                attachedVm?.eraseAtPoint(startPt)
                                eraserCursorNorm = startPt
                            } else {
                                val snappedStart = when {
                                    activeRulerEdgeSign != null -> {
                                        val (rx, ry) = WhiteboardModel.projectScreenPointOntoRulerEdge(
                                            screenX = firstDown.position.x,
                                            screenY = firstDown.position.y,
                                            ruler = latestRulerState,
                                            edgeSign = activeRulerEdgeSign,
                                            canvasWidthPx = canvasSize.width.toFloat(),
                                            canvasHeightPx = canvasSize.height.toFloat()
                                        )
                                        WhiteboardModel.mapScreenToNormalizedCanvas(
                                            screenX = rx,
                                            screenY = ry,
                                            canvasWidth = canvasSize.width.toFloat(),
                                            canvasHeight = canvasSize.height.toFloat(),
                                            zoomScale = latestZoom,
                                            panOffsetX = latestPanX,
                                            panOffsetY = latestPanY,
                                            unrestricted = isInfiniteBoard
                                        )
                                    }
                                    latestSmartRefine && effectiveTool in setOf(
                                        WhiteboardTool.LINE, WhiteboardTool.DASHED_LINE, WhiteboardTool.ARROW
                                    ) -> WhiteboardModel.snapPointToExistingObjects(startPt, latestStrokes)
                                    else -> startPt
                                }
                                activePoints.add(snappedStart)
                                activePointWidths.add(latestThickness)
                                if (effectiveTool == WhiteboardTool.LASER) {
                                    onEmitLaser(snappedStart.x, snappedStart.y)
                                }
                            }
                            isDrawing = true
                            isCanvasDrawing = true
                        }
                        var lastScreenPos = downPos
                        var lastScreenTimeMs = downTime
                        var lastPointerMoveAt = downTime
                        var maxPointerCount = 1
                        var multiFingerDownTime = 0L
                        var multiFingerMoved = 0f

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressedChanges = event.changes.filter { it.pressed }
                                if (pressedChanges.isEmpty()) {
                                    break
                                }
                                if (pressedChanges.size >= 2) {
                                    if (isDrawing) {
                                        if (isErasingGesture) {
                                            attachedVm?.endEraseGesture()
                                            eraserCursorNorm = null
                                        }
                                        activePoints.clear()
                                        activePointWidths.clear()
                                        holdSnapPreview = null
                                        holdSnapJob?.cancel()
                                        isDrawing = false
                                        isCanvasDrawing = false
                                    }
                                    if (!inTransformGesture) {
                                        multiFingerDownTime = System.currentTimeMillis()
                                    }
                                    inTransformGesture = true
                                    maxPointerCount = maxOf(maxPointerCount, pressedChanges.size)
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    multiFingerMoved += kotlin.math.hypot(panChange.x.toDouble(), panChange.y.toDouble()).toFloat()
                                    if (zoomChange != 1f || panChange != Offset.Zero) {
                                        val nextZoom = (latestZoom * zoomChange).coerceIn(minZoom, maxZoom)
                                        onZoomPan(nextZoom, latestPanX + panChange.x, latestPanY + panChange.y)
                                    }
                                    event.changes.forEach { it.consume() }
                                } else if (!inTransformGesture && isDrawing) {
                                    val ch = pressedChanges.first()
                                    ch.consume()
                                    lastPointerMoveAt = System.currentTimeMillis()
                                    movedDistance = maxOf(
                                        movedDistance,
                                        kotlin.math.hypot((ch.position.x - downPos.x).toDouble(), (ch.position.y - downPos.y).toDouble()).toFloat()
                                    )
                                    val pt = if (activeRulerEdgeSign != null) {
                                        val (rx, ry) = WhiteboardModel.projectScreenPointOntoRulerEdge(
                                            screenX = ch.position.x,
                                            screenY = ch.position.y,
                                            ruler = latestRulerState,
                                            edgeSign = activeRulerEdgeSign,
                                            canvasWidthPx = canvasSize.width.toFloat(),
                                            canvasHeightPx = canvasSize.height.toFloat()
                                        )
                                        WhiteboardModel.mapScreenToNormalizedCanvas(
                                            screenX = rx,
                                            screenY = ry,
                                            canvasWidth = canvasSize.width.toFloat(),
                                            canvasHeight = canvasSize.height.toFloat(),
                                            zoomScale = latestZoom,
                                            panOffsetX = latestPanX,
                                            panOffsetY = latestPanY,
                                            unrestricted = isInfiniteBoard
                                        )
                                    } else {
                                        WhiteboardModel.mapScreenToNormalizedCanvas(
                                            screenX = ch.position.x,
                                            screenY = ch.position.y,
                                            canvasWidth = canvasSize.width.toFloat(),
                                            canvasHeight = canvasSize.height.toFloat(),
                                            zoomScale = latestZoom,
                                            panOffsetX = latestPanX,
                                            panOffsetY = latestPanY,
                                            unrestricted = isInfiniteBoard
                                        )
                                    }
                                    if (isErasingGesture) {
                                        eraserCursorNorm = pt
                                        attachedVm?.eraseAtPoint(pt)
                                    } else if (effectiveTool == WhiteboardTool.LASER) {
                                        onEmitLaser(pt.x, pt.y)
                                    } else if (activeRulerEdgeSign != null) {
                                        if (activePoints.size == 1) activePoints.add(pt)
                                        else activePoints[1] = pt
                                    } else if (effectiveTool in setOf(
                                            WhiteboardTool.LINE,
                                            WhiteboardTool.DASHED_LINE,
                                            WhiteboardTool.ARROW,
                                            WhiteboardTool.RECTANGLE,
                                            WhiteboardTool.CIRCLE
                                        )
                                    ) {
                                        val anchor = activePoints.firstOrNull()
                                        if (anchor != null) {
                                            val snappedEnd = if (latestSmartRefine) {
                                                val objSnapped = WhiteboardModel.snapPointToExistingObjects(pt, latestStrokes)
                                                if (objSnapped != pt) objSnapped
                                                else if (effectiveTool in setOf(WhiteboardTool.LINE, WhiteboardTool.DASHED_LINE, WhiteboardTool.ARROW)) {
                                                    WhiteboardModel.snapEndpointAngle(anchor, pt)
                                                } else pt
                                            } else pt
                                            if (activePoints.size == 1) activePoints.add(snappedEnd)
                                            else activePoints[1] = snappedEnd
                                        }
                                    } else {
                                        val prev = activePoints.lastOrNull()
                                        if (prev == null || kotlin.math.hypot((pt.x - prev.x).toDouble(), (pt.y - prev.y).toDouble()) >= 0.0022) {
                                            val nowMs = System.currentTimeMillis()
                                            val screenDist = kotlin.math.hypot(
                                                (ch.position.x - lastScreenPos.x).toDouble(),
                                                (ch.position.y - lastScreenPos.y).toDouble()
                                            ).toFloat()
                                            val styledW = WhiteboardModel.computeStyledPointWidth(
                                                baseThickness = latestThickness,
                                                penStyle = latestPenStyle,
                                                screenDistancePx = screenDist,
                                                deltaTimeMs = nowMs - lastScreenTimeMs
                                            )
                                            activePoints.add(pt)
                                            activePointWidths.add(styledW)
                                            lastScreenPos = ch.position
                                            lastScreenTimeMs = nowMs
                                        }
                                    }
                                }
                            }
                        } finally {
                            isCanvasDrawing = false
                        }
                        holdSnapJob?.cancel()
                        // Shape recognition happens only after pen lift and a deliberate
                        // pause, so natural writing never changes geometry mid-stroke.
                        if (!inTransformGesture && isDrawing && activeRulerEdgeSign == null && effectiveTool == WhiteboardTool.PEN && activePoints.size >= 8) {
                            if (System.currentTimeMillis() - lastPointerMoveAt >= 400L) {
                                holdSnapPreview = WhiteboardModel.classifyHoldToSnapShape(activePoints.toList())
                            }
                        }
                        eraserCursorNorm = null

                        // Two-finger tap = Undo, Three-finger tap = Redo
                        if (inTransformGesture && multiFingerMoved < 28f && (System.currentTimeMillis() - multiFingerDownTime) < 320L) {
                            if (maxPointerCount == 2) {
                                onUndo()
                                gestureToastText = "Undo ↶"
                            } else if (maxPointerCount >= 3) {
                                onRedo()
                                gestureToastText = "Redo ↷"
                            }
                            activePoints.clear()
                            activePointWidths.clear()
                            holdSnapPreview = null
                            return@awaitEachGesture
                        }

                        // Double-tap 1.0x <-> 2.0x zoom toggle when user taps twice without dragging
                        val isQuickTap = movedDistance < 28f && (System.currentTimeMillis() - downTime) < 250L
                        if (!inTransformGesture && isQuickTap) {
                            // Tap on cloze or mindmap_branch in Recall View toggles reveal
                            val tappedRevealable = latestStrokes.lastOrNull { s ->
                                (s.shape == "cloze" || (latestRecallView && s.shape == "mindmap_branch")) &&
                                    WhiteboardModel.strokeBounds(s)?.let { b ->
                                        startPt.x in b.left..b.right && startPt.y in b.top..b.bottom
                                    } == true
                            }
                            if (tappedRevealable != null) {
                                revealedItemIds[tappedRevealable.id] = !(revealedItemIds[tappedRevealable.id] ?: false)
                                activePoints.clear()
                                holdSnapPreview = null
                                return@awaitEachGesture
                            }
                            val sinceLastTap = downTime - lastTapTimeMs
                            val distFromLastTap = kotlin.math.hypot(
                                (downPos.x - lastTapScreenPos.x).toDouble(),
                                (downPos.y - lastTapScreenPos.y).toDouble()
                            )
                            if (sinceLastTap in 40L..320L && distFromLastTap < 64.0) {
                                if (latestZoom > 1.25f) {
                                    onZoomPan(1.0f, 0f, 0f)
                                } else {
                                    onZoomPan(2.0f, 0f, 0f)
                                }
                                lastTapTimeMs = 0L
                                activePoints.clear()
                                holdSnapPreview = null
                                return@awaitEachGesture
                            } else {
                                lastTapTimeMs = downTime
                                lastTapScreenPos = downPos
                            }
                        }

                        if (!inTransformGesture && isDrawing) {
                            if (isErasingGesture) {
                                attachedVm?.endEraseGesture()
                            } else if (activePoints.isNotEmpty() && effectiveTool != WhiteboardTool.LASER) {
                                val snapped = holdSnapPreview
                                if (effectiveTool == WhiteboardTool.LASSO || barrelLasso) {
                                    val hits = if (activePoints.size >= 3) {
                                        WhiteboardModel.selectStrokesByLasso(latestStrokes, activePoints.toList())
                                    } else emptyList()
                                    lassoSelectedIds = hits.map { it.id }.toSet()
                                    showLassoMistakePicker = false
                                    if (lassoSelectedIds.isNotEmpty()) {
                                        selectedStrokeId = null
                                    }
                                } else if (snapped != null && effectiveTool == WhiteboardTool.PEN) {
                                    onCommitSnappedStroke(activePoints.toList(), activePointWidths.toList(), snapped.first, snapped.second)
                                    gestureToastText = "Snapped: ${snapped.first}"
                                } else {
                                    val isTapOnly = activePoints.size == 1 && isQuickTap
                                    if (activeRulerEdgeSign != null && activePoints.size >= 2) {
                                        onCommitStroke(listOf(activePoints.first(), activePoints.last()))
                                    } else if (!isTapOnly || effectiveTool == WhiteboardTool.PEN || effectiveTool == WhiteboardTool.ERASER) {
                                        if (effectiveTool == WhiteboardTool.PEN && activePointWidths.size == activePoints.size) {
                                            onCommitStrokeWithWidths(activePoints.toList(), activePointWidths.toList())
                                        } else {
                                            onCommitStroke(activePoints.toList())
                                        }
                                    }
                                }
                            }
                        }
                        holdSnapPreview = null
                        activePoints.clear()
                        activePointWidths.clear()
                    }
                }
        ) {
            val layoutDirection = LocalLayoutDirection.current
            val committedDrawScope = remember { CanvasDrawScope() }
            var committedLayerBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
            var bakedStrokeCount by remember { mutableIntStateOf(0) }
            var bakedLastStrokeId by remember { mutableStateOf<String?>(null) }
            var bakedViewportSignature by remember { mutableStateOf("") }
            val revealSnapshot = revealedItemIds.toMap()
            val activeCrossFade = uiState.inkCrossFade
            val crossFadeFraction = inkCrossFadeProgress.value
            val loadedPhotoCount = photoBitmaps.size

            val bakedCommittedBitmap = remember(
                canvasSize,
                wbState.personalStrokes,
                wbState.zoomScale,
                wbState.panOffsetX,
                wbState.panOffsetY,
                wbState.gridMode,
                paperBgColor,
                activeHandlePreview,
                activeGroupPreview,
                revealSnapshot,
                recallViewEnabled,
                activeCrossFade,
                crossFadeFraction,
                loadedPhotoCount
            ) {
                val cwInt = canvasSize.width
                val chInt = canvasSize.height
                if (cwInt <= 1 || chInt <= 1) return@remember null
                val targetBmp = committedLayerBitmap?.takeIf { it.width == cwInt && it.height == chInt }
                    ?: ImageBitmap(cwInt, chInt).also { committedLayerBitmap = it }
                val viewportSignature = "$cwInt:$chInt:${wbState.zoomScale}:${wbState.panOffsetX}:${wbState.panOffsetY}:${wbState.gridMode}:${paperBgColor.toArgb()}"
                val incrementalAppend = bakedViewportSignature == viewportSignature &&
                    wbState.personalStrokes.size == bakedStrokeCount + 1 &&
                    (bakedStrokeCount == 0 || wbState.personalStrokes.getOrNull(bakedStrokeCount - 1)?.id == bakedLastStrokeId)
                if (!incrementalAppend) targetBmp.asAndroidBitmap().eraseColor(android.graphics.Color.TRANSPARENT)
                val w = cwInt.toFloat()
                val h = chInt.toFloat()
                val z = wbState.zoomScale.coerceAtLeast(0.25f)
                val vpLeft = 0.5f - (0.5f + wbState.panOffsetX / w) / z
                val vpTop = 0.5f - (0.5f + wbState.panOffsetY / h) / z
                val vpRight = vpLeft + (1f / z)
                val vpBottom = vpTop + (1f / z)
                val groupPreviewById = activeGroupPreview?.associateBy { it.id }.orEmpty()

                committedDrawScope.draw(
                    density = density,
                    layoutDirection = layoutDirection,
                    canvas = androidx.compose.ui.graphics.Canvas(targetBmp),
                    size = Size(w, h)
                ) {
                    withTransform({
                        translate(left = wbState.panOffsetX, top = wbState.panOffsetY)
                        scale(scaleX = wbState.zoomScale, scaleY = wbState.zoomScale, pivot = Offset(w * 0.5f, h * 0.5f))
                    }) {
                        if (!incrementalAppend) drawNotebookGrid(
                            gridMode = wbState.gridMode,
                            paperColor = paperBgColor,
                            zoomScale = wbState.zoomScale,
                            minZoom = minZoom,
                            maxZoom = maxZoom
                        )
                        val strokesToBake = if (incrementalAppend) wbState.personalStrokes.takeLast(1) else wbState.personalStrokes
                        for (stroke in strokesToBake) {
                            val effective = groupPreviewById[stroke.id]
                                ?: if (activeHandlePreview?.id == stroke.id) activeHandlePreview!! else stroke
                            if (isInfiniteBoard && !WhiteboardModel.isStrokeVisibleInViewport(effective, vpLeft, vpTop, vpRight, vpBottom)) {
                                continue
                            }
                            val base = if (effective.isEraser) paperBgColor else Color(effective.colorArgb)
                            val fadeInMult = if (activeCrossFade?.createdTextId == effective.id) crossFadeFraction else 1f
                            val color = base.copy(alpha = (effective.alpha.coerceIn(0.1f, 1f) * fadeInMult).coerceIn(0.02f, 1f))
                            renderStudioStroke(
                                strokeId = effective.id,
                                pts = effective.points,
                                color = color,
                                width = effective.thickness,
                                shape = effective.shape,
                                isDashed = effective.isDashed,
                                text = effective.text,
                                imageUri = effective.imageUri,
                                pointWidths = effective.pointWidths,
                                penStyleId = effective.penStyle,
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
                targetBmp
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Layer 1: Baked committed strokes + grid (1:1 screen pixel blit)
                if (bakedCommittedBitmap != null) {
                    drawImage(bakedCommittedBitmap)
                }

                // Layer 2: Live active stroke, eraser cursor, lasso, handles & viewfinder
                withTransform({
                    translate(left = wbState.panOffsetX, top = wbState.panOffsetY)
                    scale(scaleX = wbState.zoomScale, scaleY = wbState.zoomScale, pivot = Offset(w * 0.5f, h * 0.5f))
                }) {
                eraserCursorNorm?.let { ep ->
                    val rPx = ((0.014f + wbState.strokeThickness * 0.0022f) * minOf(w, h)).coerceIn(10f, 48f)
                    drawCircle(
                        color = CrimsonAlert.copy(alpha = 0.22f),
                        radius = rPx,
                        center = Offset(ep.x * w, ep.y * h)
                    )
                    drawCircle(
                        color = CrimsonAlert.copy(alpha = 0.85f),
                        radius = rPx,
                        center = Offset(ep.x * w, ep.y * h),
                        style = Stroke(width = 1.8f)
                    )
                }

                // Live Rubber-Band Geometric / Hold-to-Snap / Lasso / Tapered Ink Preview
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
                } else if (activePoints.isNotEmpty()) {
                    if (wbState.tool == WhiteboardTool.LASSO) {
                        if (activePoints.size >= 2) {
                            reusablePath.reset()
                            reusablePath.moveTo(activePoints.first().x * w, activePoints.first().y * h)
                            for (i in 1 until activePoints.size) {
                                reusablePath.lineTo(activePoints[i].x * w, activePoints[i].y * h)
                            }
                            drawPath(
                                reusablePath,
                                palette.primaryBright,
                                style = Stroke(2.2f, cap = StrokeCap.Round, pathEffect = selectionDash)
                            )
                        }
                    } else {
                        val isHi = wbState.tool == WhiteboardTool.HIGHLIGHTER
                        val isEr = wbState.tool == WhiteboardTool.ERASER
                        val previewColor = (if (isEr) paperBgColor else Color(wbState.selectedColorArgb))
                            .copy(alpha = if (isHi) 0.35f else 1f)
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
                            WhiteboardTool.CLOZE -> "cloze"
                            else -> "freehand"
                        }
                        renderStudioStroke(
                            strokeId = "preview",
                            pts = activePoints,
                            color = previewColor,
                            width = previewWidth,
                            shape = activeShape,
                            isDashed = wbState.tool == WhiteboardTool.DASHED_LINE,
                            text = "",
                            imageUri = "",
                            pointWidths = if (wbState.tool == WhiteboardTool.PEN) activePointWidths.toList() else emptyList(),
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
                    }
                }

                // Unified Lasso Group Bounding Box OR Single-Item Bounding Box
                val groupList = activeGroupPreview
                    ?: if (lassoSelectedIds.isNotEmpty()) wbState.personalStrokes.filter { it.id in lassoSelectedIds } else emptyList()
                val groupBounds = if (groupList.isNotEmpty()) WhiteboardModel.unionBounds(groupList) else null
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
                        size = androidx.compose.ui.geometry.Size(bw, bh),
                        style = Stroke(width = 2f / wbState.zoomScale.coerceIn(0.5f, 4f), pathEffect = selectionDash)
                    )
                    val handleRadius = (7.dp.toPx() / wbState.zoomScale.coerceIn(0.5f, 4f)).coerceIn(4f, 14f)
                    val corners = listOf(
                        Offset(bx, by),
                        Offset(bx + bw, by),
                        Offset(bx, by + bh),
                        Offset(bx + bw, by + bh)
                    )
                    corners.forEach { pt ->
                        drawCircle(Color.White, radius = handleRadius, center = pt)
                        drawCircle(palette.primaryBright, radius = handleRadius, center = pt, style = Stroke(2.2f))
                    }
                    val centerPt = Offset(bx + bw * 0.5f, by + bh * 0.5f)
                    drawCircle(palette.secondary.copy(alpha = 0.25f), radius = handleRadius * 1.4f, center = centerPt)
                    drawCircle(palette.secondary, radius = handleRadius * 0.85f, center = centerPt)
                }

                // GoodNotes-Style Precision Zoom Viewfinder Box
                if (zoomWindowEnabled) {
                    val vx = zoomViewfinder.left * w
                    val vy = zoomViewfinder.top * h
                    val vw = zoomViewfinder.width * w
                    val vh = zoomViewfinder.height * h
                    drawRect(
                        color = palette.primaryBright.copy(alpha = 0.09f),
                        topLeft = Offset(vx, vy),
                        size = androidx.compose.ui.geometry.Size(vw, vh)
                    )
                    drawRect(
                        color = palette.primaryBright.copy(alpha = 0.92f),
                        topLeft = Offset(vx, vy),
                        size = androidx.compose.ui.geometry.Size(vw, vh),
                        style = Stroke(width = 2.4f / wbState.zoomScale.coerceIn(0.5f, 4f))
                    )
                    val vfR = (6.5.dp.toPx() / wbState.zoomScale.coerceIn(0.5f, 4f)).coerceIn(4f, 13f)
                    listOf(
                        Offset(vx, vy),
                        Offset(vx + vw, vy),
                        Offset(vx, vy + vh)
                    ).forEach { pt ->
                        drawCircle(Color.White, radius = vfR * 0.72f, center = pt)
                        drawCircle(palette.primaryBright, radius = vfR, center = pt, style = Stroke(2.2f))
                    }
                    // High-contrast bottom-right corner drag/resize handle
                    val br = Offset(vx + vw, vy + vh)
                    drawCircle(palette.secondary, radius = vfR * 1.25f, center = br)
                    drawCircle(Color.White, radius = vfR * 0.65f, center = br)
                }

                for (pulse in uiState.laserPulses) {
                    drawCircle(Color(pulse.colorArgb).copy(alpha = 0.25f), 22f, Offset(pulse.x * w, pulse.y * h))
                    drawCircle(Color(pulse.colorArgb), 8f, Offset(pulse.x * w, pulse.y * h))
                }
                } // end withTransform Layer 2

                if (rulerState.enabled) {
                    drawCanvasRulerOverlay(
                        ruler = rulerState,
                        textMeasurer = textMeasurer,
                        primaryBright = palette.primaryBright,
                        isLightPaper = isLightPaper
                    )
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
                    selectedColorArgb = wbState.selectedColorArgb,
                    canUndo = wbState.canUndo,
                    canRedo = wbState.canRedo,
                    paletteColors = (paletteColors + wbState.customColorSwatches).distinct(),
                    gridMode = wbState.gridMode,
                    showMinimap = showFullscreenMinimap,
                    rulerEnabled = rulerState.enabled,
                    isCanvasDrawing = isCanvasDrawing,
                    onSelectTool = onSelectTool,
                    onSelectColor = onSelectColor,
                    onUndo = onUndo,
                    onRedo = onRedo,
                    onCycleGrid = onCycleGrid,
                    onToggleMinimap = { showFullscreenMinimap = !showFullscreenMinimap },
                    onToggleRuler = {
                        rulerState = rulerState.copy(
                            enabled = !rulerState.enabled,
                            halfThicknessPx = with(density) { 23.dp.toPx() }
                        )
                    },
                    onExitFullscreen = {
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
                visible = zoomWindowEnabled && zoomWindowMinimized,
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
                            onUpdateZoomViewfinder(WhiteboardModel.advanceZoomViewfinderNextLine(zoomViewfinder))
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
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(1.dp, palette.border, CircleShape)
                                    .clickable {
                                        val targets = wbState.personalStrokes.filter { it.id in lassoSelectedIds }
                                        if (targets.isNotEmpty()) {
                                            onUpdateStrokeGroup(WhiteboardModel.recolorGroupStrokes(targets, argb))
                                        }
                                    }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(IndigoDim.copy(alpha = 0.7f))
                                .border(1.dp, IndigoBright.copy(alpha = 0.65f), RoundedCornerShape(50))
                                .clickable {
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
                        text = if (zoomDockScale == 2.5f) "Zoom Window 2.5×" else "Zoom Window ${String.format(Locale.US, "%.1f×", zoomDockScale)}",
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
                            text = if (zoomAutoAdvance) "Auto-Carriage: ON" else "Auto-Carriage",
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
                                onUpdateZoomViewfinder(WhiteboardModel.advanceZoomViewfinderNextLine(zoomViewfinder))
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clipToBounds()
                    .background(paperBgColor)
                    .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                    .onSizeChanged { zoomDockSize = it }
                    .pointerInput(zoomDockSize, zoomViewfinder) {
                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            firstDown.consume()
                            dockActivePoints.clear()
                            dockActiveWidths.clear()
                            val startPt = WhiteboardModel.mapZoomDockToNormalizedCanvas(
                                dockX = firstDown.position.x,
                                dockY = firstDown.position.y,
                                dockWidth = zoomDockSize.width.toFloat(),
                                dockHeight = zoomDockSize.height.toFloat(),
                                viewfinder = zoomViewfinder
                            )
                            dockActivePoints.add(startPt)
                            dockActiveWidths.add(latestThickness)
                            isCanvasDrawing = true
                            var lastPos = firstDown.position
                            var lastTimeMs = System.currentTimeMillis()
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) break
                                    val ch = pressed.first()
                                    ch.consume()
                                    val pt = WhiteboardModel.mapZoomDockToNormalizedCanvas(
                                        dockX = ch.position.x,
                                        dockY = ch.position.y,
                                        dockWidth = zoomDockSize.width.toFloat(),
                                        dockHeight = zoomDockSize.height.toFloat(),
                                        viewfinder = zoomViewfinder
                                    )
                                    val prev = dockActivePoints.lastOrNull()
                                    if (prev == null || kotlin.math.hypot((pt.x - prev.x).toDouble(), (pt.y - prev.y).toDouble()) >= 0.0012) {
                                        val nowMs = System.currentTimeMillis()
                                        val distPx = kotlin.math.hypot(
                                            (ch.position.x - lastPos.x).toDouble(),
                                            (ch.position.y - lastPos.y).toDouble()
                                        ).toFloat()
                                        val w = WhiteboardModel.computeVelocityTaperedWidth(
                                            baseThickness = latestThickness,
                                            screenDistancePx = distPx,
                                            deltaTimeMs = nowMs - lastTimeMs
                                        )
                                        dockActivePoints.add(pt)
                                        dockActiveWidths.add(w)
                                        lastPos = ch.position
                                        lastTimeMs = nowMs
                                    }
                                }
                            } finally {
                                isCanvasDrawing = false
                            }
                            if (dockActivePoints.isNotEmpty()) {
                                val committed = dockActivePoints.toList()
                                if (latestTool == WhiteboardTool.ERASER) {
                                    onCommitStroke(committed)
                                } else {
                                    onCommitStrokeWithWidths(committed, dockActiveWidths.toList())
                                }
                                if (zoomAutoAdvance) {
                                    val strokeRight = committed.maxOf { it.x }
                                    val nextVf = WhiteboardModel.carriageReturnAdvance(zoomViewfinder, strokeRight)
                                    if (nextVf != zoomViewfinder) {
                                        onUpdateZoomViewfinder(nextVf)
                                    }
                                }
                            }
                            dockActivePoints.clear()
                            dockActiveWidths.clear()
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val dw = size.width
                    val dh = size.height
                    val vf = zoomViewfinder
                    fun mapX(nx: Float): Float = ((nx - vf.left) / vf.width.coerceAtLeast(0.01f)) * dw
                    fun mapY(ny: Float): Float = ((ny - vf.top) / vf.height.coerceAtLeast(0.01f)) * dh
                    val scaleBoost = (1f / vf.width.coerceAtLeast(0.14f)).coerceIn(1.5f, 3.2f)

                    // Subtle ruled writing guide + right-25% auto-carriage zone indicator inside zoom dock
                    val guideColor = if (palette.isLight) palette.textMuted.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.10f)
                    drawLine(guideColor, Offset(0f, dh * 0.72f), Offset(dw, dh * 0.72f), strokeWidth = 1.2f)
                    if (zoomAutoAdvance) {
                        drawRect(
                            color = palette.secondary.copy(alpha = 0.06f),
                            topLeft = Offset(dw * 0.75f, 0f),
                            size = androidx.compose.ui.geometry.Size(dw * 0.25f, dh)
                        )
                    }

                    fun drawZoomBezierStroke(
                        pts: List<NormalizedPoint>,
                        widths: List<Float>,
                        fallbackThickness: Float,
                        strokeColor: Color
                    ) {
                        if (pts.size < 2) return
                        val hasWidths = widths.size == pts.size
                        if (pts.size == 2) {
                            val segW = (if (hasWidths) (widths[0] + widths[1]) * 0.5f else fallbackThickness) * scaleBoost
                            drawLine(
                                color = strokeColor,
                                start = Offset(mapX(pts[0].x), mapY(pts[0].y)),
                                end = Offset(mapX(pts[1].x), mapY(pts[1].y)),
                                strokeWidth = segW.coerceAtLeast(1f),
                                cap = StrokeCap.Round
                            )
                            return
                        }
                        var prevMidX = mapX(pts[0].x)
                        var prevMidY = mapY(pts[0].y)
                        for (i in 1 until pts.lastIndex) {
                            val cx = mapX(pts[i].x)
                            val cy = mapY(pts[i].y)
                            val midX = (cx + mapX(pts[i + 1].x)) * 0.5f
                            val midY = (cy + mapY(pts[i + 1].y)) * 0.5f
                            val segW = (if (hasWidths) (widths[i - 1] + widths[i] * 2f + widths[i + 1]) * 0.25f else fallbackThickness) * scaleBoost
                            reusablePath.reset()
                            reusablePath.moveTo(prevMidX, prevMidY)
                            reusablePath.quadraticTo(cx, cy, midX, midY)
                            drawPath(
                                reusablePath,
                                strokeColor,
                                style = Stroke(segW.coerceAtLeast(1f), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                            prevMidX = midX
                            prevMidY = midY
                        }
                        val lastW = (if (hasWidths) widths.last() else fallbackThickness) * scaleBoost
                        drawLine(
                            color = strokeColor,
                            start = Offset(prevMidX, prevMidY),
                            end = Offset(mapX(pts.last().x), mapY(pts.last().y)),
                            strokeWidth = lastW.coerceAtLeast(1f),
                            cap = StrokeCap.Round
                        )
                    }

                    for (s in wbState.personalStrokes) {
                        if (s.points.isEmpty()) continue
                        val c = (if (s.isEraser) paperBgColor else Color(s.colorArgb)).copy(alpha = s.alpha.coerceIn(0.1f, 1f))
                        when {
                            s.points.size == 1 -> {
                                drawCircle(c, s.thickness * 0.5f * scaleBoost, Offset(mapX(s.points[0].x), mapY(s.points[0].y)))
                            }
                            s.shape in setOf("line", "dashed_line", "arrow") -> {
                                drawLine(
                                    color = c,
                                    start = Offset(mapX(s.points.first().x), mapY(s.points.first().y)),
                                    end = Offset(mapX(s.points.last().x), mapY(s.points.last().y)),
                                    strokeWidth = (s.thickness * scaleBoost).coerceAtLeast(1.5f),
                                    cap = StrokeCap.Round
                                )
                            }
                            s.shape == "rectangle" -> {
                                val x0 = mapX(minOf(s.points.first().x, s.points.last().x))
                                val y0 = mapY(minOf(s.points.first().y, s.points.last().y))
                                val rw = kotlin.math.abs(mapX(s.points.last().x) - mapX(s.points.first().x))
                                val rh = kotlin.math.abs(mapY(s.points.last().y) - mapY(s.points.first().y))
                                drawRect(c, Offset(x0, y0), Size(rw, rh), style = Stroke((s.thickness * scaleBoost).coerceAtLeast(1.5f)))
                            }
                            s.shape == "circle" -> {
                                val x0 = mapX(minOf(s.points.first().x, s.points.last().x))
                                val y0 = mapY(minOf(s.points.first().y, s.points.last().y))
                                val rw = kotlin.math.abs(mapX(s.points.last().x) - mapX(s.points.first().x))
                                val rh = kotlin.math.abs(mapY(s.points.last().y) - mapY(s.points.first().y))
                                drawOval(c, Offset(x0, y0), Size(rw, rh), style = Stroke((s.thickness * scaleBoost).coerceAtLeast(1.5f)))
                            }
                            s.shape == "triangle" && s.points.size >= 3 -> {
                                reusablePath.reset()
                                reusablePath.moveTo(mapX(s.points[0].x), mapY(s.points[0].y))
                                reusablePath.lineTo(mapX(s.points[1].x), mapY(s.points[1].y))
                                reusablePath.lineTo(mapX(s.points[2].x), mapY(s.points[2].y))
                                reusablePath.close()
                                drawPath(reusablePath, c, style = Stroke((s.thickness * scaleBoost).coerceAtLeast(1.5f), cap = StrokeCap.Round, join = StrokeJoin.Round))
                            }
                            else -> drawZoomBezierStroke(s.points, s.pointWidths, s.thickness, c)
                        }
                    }
                    if (dockActivePoints.size >= 2) {
                        val c = if (wbState.tool == WhiteboardTool.ERASER) palette.bg else Color(wbState.selectedColorArgb)
                        drawZoomBezierStroke(dockActivePoints, dockActiveWidths, wbState.strokeThickness, c)
                    }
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
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.bg)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                        modifier = Modifier.fillMaxWidth(),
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
                    Box(modifier = Modifier.fillMaxSize().background(paperBgColor)) {
                        canvasComposable(Modifier.fillMaxSize())
                    }
                } else if (isLandscape) {
                    // Landscape Studio Mode: Slim single-row top bar + Left-edge vertical Primary Ink & Color Rail + Full-height Canvas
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
                                if (!isInfiniteBoard && zoomWindowEnabled) {
                                    Text("Zoom ${String.format(Locale.US, "%.1f×", zoomDockScale)}", style = MaterialTheme.typography.labelSmall, color = palette.secondary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(onClick = onUndo, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", tint = palette.textPrimary, modifier = Modifier.size(17.dp))
                                }
                                IconButton(onClick = onRedo, enabled = wbState.canRedo, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo", tint = if (wbState.canRedo) palette.textPrimary else TextMuted, modifier = Modifier.size(17.dp))
                                }
                                Box(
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
                                        androidx.compose.material3.DropdownMenuItem(
                                            text = { Text("Ink → Text") },
                                            onClick = { landscapeToolsMenuExpanded = false; onRecognizeInk(canvasSize.width.toFloat(), canvasSize.height.toFloat()) }
                                        )
                                        androidx.compose.material3.DropdownMenuItem(
                                            text = { Text("Clear Page", color = CrimsonAlert) },
                                            onClick = { landscapeToolsMenuExpanded = false; selectedStrokeId = null; onClear() }
                                        )
                                    }
                                }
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
                                    visible = zoomWindowEnabled && !zoomWindowMinimized,
                                    enter = fadeIn() + expandVertically(),
                                    exit = fadeOut() + shrinkVertically()
                                ) {
                                    zoomDockComposable(Modifier.fillMaxWidth().height(118.dp))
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
                    IconButton(onClick = onUndo, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", tint = TextPrimary, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onRedo, enabled = wbState.canRedo, modifier = Modifier.size(28.dp)) {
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
                    Box(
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
                                text = { Text(if (recallViewEnabled) "Recall: ON" else "Recall Mode", color = if (recallViewEnabled) EmeraldFocus else TextPrimary) },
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
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Clear Page", color = CrimsonAlert) },
                                onClick = {
                                    toolsMenuExpanded = false
                                    selectedStrokeId = null
                                    onClear()
                                }
                            )
                        }
                    }
                }
            }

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
                                                roughSheetStrokes.add(roughSheetActivePts.toList())
                                                roughSheetActivePts.clear()
                                            }
                                        },
                                        onDragCancel = { roughSheetActivePts.clear() }
                                    )
                                }
                        ) {
                            val rw = size.width
                            val rh = size.height
                            val drawRoughList: (List<NormalizedPoint>) -> Unit = { pts ->
                                if (pts.size >= 2) {
                                    val p = androidx.compose.ui.graphics.Path()
                                    p.moveTo(pts.first().x * rw, pts.first().y * rh)
                                    for (i in 1 until pts.size) {
                                        p.lineTo(pts[i].x * rw, pts[i].y * rh)
                                    }
                                    drawPath(p, AmberStreak, style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                }
                            }
                            roughSheetStrokes.forEach(drawRoughList)
                            drawRoughList(roughSheetActivePts)
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = zoomWindowEnabled && !zoomWindowMinimized,
                enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)) + expandVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)),
                exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) + shrinkVertically(spring(stiffness = Spring.StiffnessMedium))
            ) {
                zoomDockComposable(Modifier.fillMaxWidth().height(152.dp))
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
        var prefBarrelPrimary by remember(uiState.notebookPreferences) { mutableStateOf(uiState.notebookPreferences.barrelPrimaryAction) }
        var prefBarrelHold by remember(uiState.notebookPreferences) { mutableStateOf(uiState.notebookPreferences.barrelHoldAction) }
        var prefBarrelSecondary by remember(uiState.notebookPreferences) { mutableStateOf(uiState.notebookPreferences.barrelSecondaryAction) }
        var prefBarrelExtra by remember(uiState.notebookPreferences) { mutableStateOf(uiState.notebookPreferences.barrelExtraAction) }
        var prefHandsScrollPanOnly by remember(uiState.notebookPreferences) { mutableStateOf(uiState.notebookPreferences.handsScrollPanOnly) }
        var prefGrid by remember(uiState.notebookPreferences) { mutableStateOf(uiState.notebookPreferences.defaultGridMode) }
        var prefPaperBg by remember(uiState.notebookPreferences) { mutableLongStateOf(uiState.notebookPreferences.defaultPaperBackgroundArgb) }
        var prefPalmGuard by remember(uiState.notebookPreferences) { mutableStateOf(uiState.notebookPreferences.defaultPalmGuard) }
        var prefThickness by remember(uiState.notebookPreferences) { mutableFloatStateOf(uiState.notebookPreferences.defaultStrokeThickness.coerceIn(1f, 24f)) }

        AlertDialog(
            onDismissRequest = { setNotebookSettingsVisible(false) },
            containerColor = palette.surface,
            title = { Text("Notebook Settings ⚙", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                    Text("Stylus Secondary (Stylus Double-Tap Action)", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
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
                    Text("Default Stroke Thickness: ${prefThickness.roundToInt()}px", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Slider(
                        value = prefThickness,
                        onValueChange = { prefThickness = it.coerceIn(1f, 24f) },
                        valueRange = 1f..24f
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateNotebookPreferences(
                        NotebookUserPreferences(
                            smartInkRefinement = prefSmartInk,
                            barrelPrimaryAction = prefBarrelPrimary,
                            barrelHoldAction = prefBarrelHold,
                            barrelSecondaryAction = prefBarrelSecondary,
                            barrelExtraAction = prefBarrelExtra,
                            barrelDoubleTapAction = prefBarrelSecondary,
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
                    IconButton(onClick = { showPageGridDialog = false }, modifier = Modifier.size(30.dp)) {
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
                    gridItemsIndexed(deck.pages, key = { idx, p -> "${p.pageId}_$idx" }) { idx, page ->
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
