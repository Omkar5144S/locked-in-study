package app.omkar.lockedin.nativeui.ui.notebook

import app.omkar.lockedin.nativeui.haptics.hapticClickable
import app.omkar.lockedin.nativeui.motion.Motion
import app.omkar.lockedin.nativeui.ui.state.ActionableEmptyState
import app.omkar.lockedin.nativeui.ui.state.EmptyState
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog

import app.omkar.lockedin.R
import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.nativeui.ui.theme.LockedInTypography

import app.omkar.lockedin.nativeui.ui.theme.LockedInColors

import app.omkar.lockedin.nativeui.ui.rooms.*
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.draw.shadow
import app.omkar.lockedin.nativeui.haptics.Haptics
import app.omkar.lockedin.nativeui.haptics.rememberLockedInHaptics
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material3.FilterChip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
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
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import androidx.compose.ui.graphics.asImageBitmap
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
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import app.omkar.lockedin.nativeui.data.MistakeErrorClass
import app.omkar.lockedin.nativeui.data.RevisionDeck
import app.omkar.lockedin.nativeui.data.LassoCardLogic
import app.omkar.lockedin.nativeui.data.NoteToQuestionLogic
import app.omkar.lockedin.nativeui.data.CheckStepLogic
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.ui.math.FormulaParser
import app.omkar.lockedin.nativeui.ui.math.FormulaRenderer
import app.omkar.lockedin.nativeui.ui.math.InteractiveFunctionPlotterDialog
import app.omkar.lockedin.nativeui.ui.math.drawFunctionPlotToCanvas
import app.omkar.lockedin.nativeui.ui.theme.ergonomicFocusAndHoverRing
import app.omkar.lockedin.nativeui.ui.theme.matteL1
import app.omkar.lockedin.nativeui.ui.theme.paperTexture
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.semantics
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material3.Surface
import app.omkar.lockedin.nativeui.ink.AddExtraBlockSheet
import app.omkar.lockedin.nativeui.ink.DetectedShape
import app.omkar.lockedin.nativeui.ink.DwellShapeConverter
import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ink.ExtraBlocksOverlay
import app.omkar.lockedin.nativeui.ink.FormulaEditorDialog
import app.omkar.lockedin.nativeui.ink.InkEraserMode
import app.omkar.lockedin.nativeui.ink.InkGesture
import app.omkar.lockedin.nativeui.ink.InkGestureDetector
import app.omkar.lockedin.nativeui.ink.InkPenPickerBar
import app.omkar.lockedin.nativeui.ink.OiiXBinding
import app.omkar.lockedin.nativeui.ink.PenUpDecision
import app.omkar.lockedin.nativeui.ink.savePickedImageToAppStorage
import androidx.activity.result.PickVisualMediaRequest
import app.omkar.lockedin.nativeui.ink.InkCanvasSurface
import app.omkar.lockedin.nativeui.ink.InkPointSample
import app.omkar.lockedin.nativeui.ink.InkRenderer
import app.omkar.lockedin.nativeui.ink.InkSnapToast
import app.omkar.lockedin.nativeui.ink.InkStrokeAdapter
import app.omkar.lockedin.nativeui.ink.MathAnswerBox
import app.omkar.lockedin.nativeui.ink.MathSolver
import app.omkar.lockedin.nativeui.ink.PageTemplate
import app.omkar.lockedin.nativeui.ink.PenStyle as InkEnginePenStyle
import app.omkar.lockedin.nativeui.ink.PenType as InkEnginePenType
import app.omkar.lockedin.nativeui.ink.ShapeSnapper
import app.omkar.lockedin.nativeui.data.AcademicStream
import app.omkar.lockedin.nativeui.data.AcademicStreams
import app.omkar.lockedin.nativeui.ui.theme.AmberDim
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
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
import app.omkar.lockedin.nativeui.adaptive.LocalWindowSize
import app.omkar.lockedin.nativeui.ui.theme.windowWidthTier

/**
 * Clean state-driven header gear trigger that smoothly morphs into **Notebook Settings**
 * whenever the `Notes` tab is active, keeping top-bar integration decoupled.
 */
/**
 * Pure-Kotlin centroid clamping and rapid-dwell coalescing helpers for
 * [ShapeSnapOverlayState] (v3.5.9 G0.5 rec2).
 */
/**
 * Pure-Kotlin binder parallax rotation helper for Document Shelf folder cards (v3.5.9 G2).
 */
internal object DocumentShelfParallaxMath {
    const val TILT_FACTOR: Float = 0.02f
    const val MAX_TILT_DEG: Float = 5f
    const val CAMERA_DISTANCE_DP_FACTOR: Float = 12f

    fun computeRotationX(distanceFromCenterPx: Float): Float {
        if (!distanceFromCenterPx.isFinite()) return 0f
        return (distanceFromCenterPx * TILT_FACTOR).coerceIn(-MAX_TILT_DEG, MAX_TILT_DEG)
    }
}

internal object ShapeSnapOverlayMath {
    const val DWELL_COALESCE_MS: Long = 200L

    /** Returns clamped normalized bounds center `(cx, cy)` in `[0f, 1f]`. */
    fun computeCentroid(points: List<NormalizedPoint>): Pair<Float, Float> {
        if (points.isEmpty()) return 0.5f to 0.5f
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var found = false
        for (p in points) {
            if (!p.x.isFinite() || !p.y.isFinite()) continue
            if (p.x < minX) minX = p.x
            if (p.x > maxX) maxX = p.x
            if (p.y < minY) minY = p.y
            if (p.y > maxY) maxY = p.y
            found = true
        }
        if (!found) return 0.5f to 0.5f
        val cx = ((minX + maxX) * 0.5f).coerceIn(0f, 1f)
        val cy = ((minY + maxY) * 0.5f).coerceIn(0f, 1f)
        return cx to cy
    }

    /** Coalesces rapid consecutive dwell triggers occurring within [coalesceMs]. */
    fun shouldTriggerDwell(
        lastTriggerMs: Long,
        nowMs: Long,
        coalesceMs: Long = DWELL_COALESCE_MS
    ): Boolean {
        if (lastTriggerMs <= 0L) return true
        val elapsed = nowMs - lastTriggerMs
        return elapsed < 0L || elapsed >= coalesceMs
    }
}

private data class ShapeSnapOverlayState(
    val token: Long,
    val messyStroke: SharedStroke,
    val convertedShape: SharedStroke,
    val pivotXNorm: Float,
    val pivotYNorm: Float
)

private class StudioCanvasPointerState {
    var stylusHoverActive: Boolean = false
    var stylusTouching: Boolean = false
    var lastStylusActivityMs: Long = 0L
    var lastPenEventNs: Long = 0L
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
    /** R2 Step 1c: EMA of (handler uptime - MotionEvent.eventTime) for live ink samples. */
    var inputAgeEmaMs: Float = 0f
    var inputAgeSamples: Int = 0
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

private const val USE_INK_CANVAS_SURFACE_V2 = true
private const val USE_DOCKABLE_TOOL_MENU = true

@Composable
internal fun FullScreenNotebookDialog(
    uiState: NotebookUiState,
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
    onLaunchFlashcards: (RevisionDeck) -> Unit = {},
    laserPulses: List<LaserPointerPulse> = emptyList()
) {
    var dialogImmersiveFullscreen by rememberSaveable { mutableStateOf(false) }
    val vmOwner = LocalViewModelStoreOwner.current
    val dialogVm = remember(vmOwner) {
        vmOwner?.let { runCatching { ViewModelProvider(it)[NotebookViewModel::class.java] }.getOrNull() }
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
            onMovePage = { from, to -> dialogVm?.moveNotePage(from, to) },
            onSetPageTemplateAt = { idx, tpl -> dialogVm?.setPageTemplateAt(idx, tpl) },
            onSetCanvasFormat = { fmt -> dialogVm?.setCanvasFormat(fmt) },
            onFlagLassoMistake = { err, strokes -> dialogVm?.flagLassoSelectionAsMistake(err, strokes) },
            onOpenFolderInShelf = { dialogVm?.openFolderInShelf(it) },
            onOpenNotebookDeck = { dialogVm?.openNotebookDeck(it) },
            onOpenDeckAtPage = { deckId, pageIdx -> dialogVm?.openNotebookDeckAtPage(deckId, pageIdx) },
            onNavigateBackInShelf = { dialogVm?.navigateBackInShelf() },
            onCreateCustomNotebook = { folder, title, accent, fmt, grid, smart ->
                dialogVm?.createCustomNotebook(folder, title, accent, fmt, grid, smart)
            },
            onUpdateNotebookPreferences = { dialogVm?.updateNotebookPreferences(it) },
            onSetPinnedFormula = { dialogVm?.setPinnedFormula(it) },
            laserPulses = laserPulses
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
internal fun ProNotebookStudio(
    uiState: NotebookUiState,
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
    onMovePage: (Int, Int) -> Unit = { _, _ -> },
    onSetPageTemplateAt: (Int, String) -> Unit = { _, _ -> },
    onSetCanvasFormat: (NotebookCanvasFormat) -> Unit = {},
    onFlagLassoMistake: (MistakeErrorClass, List<SharedStroke>) -> Unit = { _, _ -> },
    onOpenFolderInShelf: (String) -> Unit = {},
    onOpenNotebookDeck: (NoteDeck) -> Unit = {},
    onOpenDeckAtPage: (String, Int) -> Unit = { _, _ -> },
    onNavigateBackInShelf: () -> Unit = {},
    onCreateCustomNotebook: (String, String, Long, NotebookCanvasFormat, WhiteboardGridMode, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onUpdateNotebookPreferences: (NotebookUserPreferences) -> Unit = {},
    onSetPinnedFormula: (String?) -> Unit = {},
    onNavigateRoute: (String, String?, String?) -> Unit = { _, _, _ -> },
    onSummarizeWithSensei: (String) -> Unit = {},
    onOpenAiSettings: () -> Unit = {},
    laserPulses: List<LaserPointerPulse> = emptyList(),
    isImmersiveFullscreen: Boolean = false,
    onToggleImmersiveFullscreen: (Boolean) -> Unit = {},
    onCanvasDrawingChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val haptics = rememberLockedInHaptics()
    val windowSize = LocalWindowSize.current
    val showTabletOnlyTools = windowWidthTier(windowSize.widthDp) == WindowWidthTier.STUDY_DECK_720
    val isLandscape = windowSize.useNavRail || windowSize.isLandscape
    val isInfiniteBoard = uiState.activeDeck?.isInfiniteCanvas == true
    val minZoom = if (isInfiniteBoard) 0.25f else 0.5f
    val maxZoom = if (isInfiniteBoard) 5.0f else 4.0f
    val viewModelStoreOwner = LocalViewModelStoreOwner.current
    val attachedVm = remember(viewModelStoreOwner) {
        viewModelStoreOwner?.let {
            runCatching { ViewModelProvider(it)[NotebookViewModel::class.java] }.getOrNull()
        }
    }
    var showCreateNotebookDialog by remember { mutableStateOf(false) }
    val skeletonCache = remember { app.omkar.lockedin.nativeui.ink.StrokeSkeletonCache() }
    val reducedMotion = LocalReducedMotion.current
    var showSummarizeByokDialog by remember { mutableStateOf(false) }
    var showOfflineSummaryDialog by remember { mutableStateOf(false) }
    var offlineSummaryText by remember { mutableStateOf("") }
    var offlineSummaryPrompt by remember { mutableStateOf("") }
    var offlineSummaryHasByok by remember { mutableStateOf(false) }
    var activeStudioPresetKey by remember { mutableStateOf("summary") }
    var isStudioPresetOutdated by remember { mutableStateOf(false) }
    // v3.6.4 G1: Spatial Memory Ghost Overlays (off by default; zero DB I/O until enabled) & Constellation 2D
    var ghostOverlayEnabled by remember { mutableStateOf(false) }
    var showConstellation2dDialog by remember { mutableStateOf(false) }
    var ghostOverlayClusters by remember {
        mutableStateOf<List<app.omkar.lockedin.nativeui.spatial.GhostOverlayCluster>>(emptyList())
    }
    var constellation2dGraph by remember {
        mutableStateOf(app.omkar.lockedin.nativeui.spatial.Constellation2dGraph.EMPTY)
    }
    // v3.6.4 G2: Non-destructive Smudge displacements & ephemeral Laser pointer variants (~900ms fade)
    var smudgeModeEnabled by remember { mutableStateOf(false) }
    var smudgeDisplacements by remember {
        mutableStateOf<List<app.omkar.lockedin.nativeui.ink.SmudgeDisplacement>>(emptyList())
    }
    var lastSmudgeNorm by remember { mutableStateOf<NormalizedPoint?>(null) }
    var laserVariant by remember { mutableStateOf(app.omkar.lockedin.nativeui.ink.LaserVariant.DOT) }
    var ephemeralLaserTrail by remember {
        mutableStateOf<List<app.omkar.lockedin.nativeui.ink.LaserTrailSample>>(emptyList())
    }
    var laserFrameNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(ephemeralLaserTrail.isNotEmpty()) {
        while (ephemeralLaserTrail.isNotEmpty()) {
            val now = System.currentTimeMillis()
            laserFrameNowMs = now
            val pruned = app.omkar.lockedin.nativeui.ink.LaserFadeEngine.pruneExpired(
                ephemeralLaserTrail,
                now
            )
            if (pruned.size != ephemeralLaserTrail.size) {
                ephemeralLaserTrail = pruned
            }
            if (ephemeralLaserTrail.isEmpty()) break
            delay(32L)
        }
    }
    val ghostDbRef = remember { mutableStateOf<app.omkar.lockedin.data.spatial.SpatialMemoryDatabase?>(null) }
    var pendingDeletePageIndex by remember { mutableStateOf<Int?>(null) }
    var templateTargetPageIndex by remember { mutableStateOf<Int?>(null) }
    var noteSearchCurrentOnly by remember { mutableStateOf(true) }
    var showZoomPill by remember { mutableStateOf(false) }
    var lastObservedZoom by remember { mutableFloatStateOf(wbState.zoomScale) }
    LaunchedEffect(wbState.zoomScale) {
        if (kotlin.math.abs(wbState.zoomScale - lastObservedZoom) > 0.005f) {
            lastObservedZoom = wbState.zoomScale
            showZoomPill = true
            delay(1500L)
            showZoomPill = false
        }
    }
    var prevPageForAnim by remember { mutableIntStateOf(uiState.activeDeck?.safePageIndex ?: 0) }
    val pageTurnOffset = remember { Animatable(0f) }
    val currentPageIdxForAnim = uiState.activeDeck?.safePageIndex ?: 0
    LaunchedEffect(currentPageIdxForAnim) {
        if (currentPageIdxForAnim != prevPageForAnim) {
            val dir = if (currentPageIdxForAnim > prevPageForAnim) 1f else -1f
            prevPageForAnim = currentPageIdxForAnim
            if (!reducedMotion) {
                pageTurnOffset.snapTo(dir * 48f)
                pageTurnOffset.animateTo(0f, animationSpec = Motion.springSnappy)
            } else {
                pageTurnOffset.snapTo(0f)
            }
        }
    }
    var selectionMode by remember { mutableStateOf(app.omkar.lockedin.nativeui.ink.SelectionMode.LASSO) }
    var showVersionHistoryDialog by remember { mutableStateOf(false) }
    var versionHistorySnapshots by remember { mutableStateOf<List<app.omkar.lockedin.nativeui.ink.PageSnapshot>>(emptyList()) }
    var previewSnapshot by remember { mutableStateOf<app.omkar.lockedin.nativeui.ink.PageSnapshot?>(null) }
    var showNoteSearchDialog by remember { mutableStateOf(false) }
    var noteSearchQuery by remember { mutableStateOf("") }
    var noteSearchResults by remember { mutableStateOf<List<app.omkar.lockedin.nativeui.ink.NoteSearchResult>>(emptyList()) }
    var noteSearchIndexVersion by remember { mutableStateOf(0L) }
    // v3.6.19 G1: Explicit state-aware cross-deck jump guard — onJumpToPage NEVER fires
    // until uiState.activeDeck?.id matches pendingSearchDeckJump.deckId.
    var pendingSearchDeckJump by remember { mutableStateOf<DeckJumpCoordinator.DeckJumpTarget?>(null) }
    LaunchedEffect(uiState.activeDeck?.id, pendingSearchDeckJump) {
        val target = pendingSearchDeckJump ?: return@LaunchedEffect
        val activeDeck = uiState.activeDeck ?: return@LaunchedEffect
        if (activeDeck.id == target.deckId) {
            val safePage = DeckJumpCoordinator.resolveSafePageIndex(target.pageIndex, activeDeck.pages.size)
            pendingSearchDeckJump = null
            onJumpToPage(safePage)
        }
    }
    LaunchedEffect(showNoteSearchDialog, noteSearchQuery, noteSearchCurrentOnly, uiState.activeDeck?.id) {
        if (showNoteSearchDialog) {
            if (noteSearchQuery.isNotBlank()) delay(200L)
            val deckId = uiState.activeDeck?.id
            val vm = attachedVm
            if (vm != null) {
                noteSearchResults = vm.searchNotes(
                    query = noteSearchQuery,
                    deckId = if (noteSearchCurrentOnly) deckId else null
                )
                noteSearchIndexVersion = vm.searchIndexVersion()
            } else {
                noteSearchResults = emptyList()
            }
        }
    }
    var localNotebookSettingsDialog by remember { mutableStateOf(false) }
    val showNotebookSettingsDialog = localNotebookSettingsDialog || uiState.isNotebookSettingsOpen
    val setNotebookSettingsVisible: (Boolean) -> Unit = { open ->
        localNotebookSettingsDialog = open
        attachedVm?.setNotebookSettingsOpen(open)
    }
    var toolsMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var showStructureNoteDialog by remember { mutableStateOf(false) }
    var showConceptMapDialog by remember { mutableStateOf(false) }
    var showTemplateDialog by remember { mutableStateOf(false) }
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
    // v3.4.1.1 G1: InkRenderer engine state (default BALLPOINT + palette.primary)
    var inkEnginePenStyle by remember(palette.primary) { mutableStateOf(InkEnginePenStyle.ballpoint(palette.primary)) }
    var showInkPenPicker by remember { mutableStateOf(false) }
    var showSenseiModelDialog by remember { mutableStateOf(false) }
    var inkSnapToastShape by remember { mutableStateOf<DetectedShape?>(null) }
    var inkSnapToastMessage by remember { mutableStateOf<String?>(null) }
    var activeDockFlyout by remember { mutableStateOf(EditorFlyout.NONE) }
    var conversionToast by remember { mutableStateOf<ConversionToastState?>(null) }
    // G4: Presentation-only shape conversion snap overlay (data already replaced by DwellShapeConverter).
    var shapeSnapOverlay by remember { mutableStateOf<ShapeSnapOverlayState?>(null) }
    var lastShapeSnapTriggerMs by remember { mutableLongStateOf(0L) }
    val snapMessyScale = remember { Animatable(1f) }
    val snapMessyAlpha = remember { Animatable(0f) }
    val snapShapeScale = remember { Animatable(1f) }
    val snapShapeAlpha = remember { Animatable(0f) }
    LaunchedEffect(shapeSnapOverlay?.token) {
        val overlay = shapeSnapOverlay ?: return@LaunchedEffect
        if (reducedMotion) {
            snapMessyAlpha.snapTo(0f)
            snapShapeAlpha.snapTo(1f)
            snapShapeScale.snapTo(1f)
            shapeSnapOverlay = null
            return@LaunchedEffect
        }
        snapMessyScale.snapTo(1f)
        snapMessyAlpha.snapTo(1f)
        snapShapeScale.snapTo(0.9f)
        snapShapeAlpha.snapTo(0f)
        val snapSpring = spring<Float>(stiffness = 500f, dampingRatio = 0.6f)
        coroutineScope {
            val m1 = launch { snapMessyScale.animateTo(0.95f, tween(durationMillis = 120)) }
            val m2 = launch { snapMessyAlpha.animateTo(0f, tween(durationMillis = 120)) }
            val s1 = launch { snapShapeScale.animateTo(1f, snapSpring) }
            val s2 = launch { snapShapeAlpha.animateTo(1f, snapSpring) }
            m1.join(); m2.join(); s1.join(); s2.join()
        }
        if (shapeSnapOverlay?.token == overlay.token) {
            shapeSnapOverlay = null
        }
    }
    var showRenameNotebookDialog by remember { mutableStateOf(false) }
    var highlightedSourceStrokeIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(highlightedSourceStrokeIds) {
        if (highlightedSourceStrokeIds.isNotEmpty()) {
            delay(2200L)
            highlightedSourceStrokeIds = emptySet()
        }
    }
    var dwellShapeJob by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(Unit) {
        onDispose { dwellShapeJob?.cancel() }
    }
    var inkMathAnswer by remember { mutableStateOf<Pair<String, NormalizedPoint>?>(null) }
    var showPageTemplateSheet by remember { mutableStateOf(false) }
    val activePageTemplate = remember(uiState.activeDeck?.id, uiState.activeDeck?.safePageIndex, uiState.activeDeck?.activePage?.template) {
        PageTemplate.fromStorageName(uiState.activeDeck?.activePage?.template)
    }
    var localPageTemplate by remember(uiState.activeDeck?.id, uiState.activeDeck?.safePageIndex, activePageTemplate) {
        mutableStateOf(activePageTemplate)
    }
    // v3.4.1.2 G3/G4/G5: Mixed-mode overlay blocks state
    var showAddBlockSheet by remember { mutableStateOf(false) }
    var selectedExtraBlockId by remember(uiState.activeDeck?.id, uiState.activeDeck?.safePageIndex) { mutableStateOf<String?>(null) }
    var editingFormulaBlock by remember { mutableStateOf<ExtraBlock.FormulaBlock?>(null) }
    var showNewFormulaDialog by remember { mutableStateOf(false) }
    val activePageBlocks = uiState.activeDeck?.activePage?.extraBlocks ?: emptyList()
    LaunchedEffect(activePageBlocks, attachedVm) {
        val vm = attachedVm ?: return@LaunchedEffect
        val pendingId = vm.pendingSelectedBlockId.value ?: return@LaunchedEffect
        if (activePageBlocks.any { it.id == pendingId }) {
            selectedExtraBlockId = vm.consumePendingSelectedBlockId()
        }
    }
    val blockPickerContext = LocalContext.current
    val blockPickerScope = rememberCoroutineScope()
    val blockImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri ->
        val pageId = uiState.activeDeck?.activePage?.pageId ?: return@rememberLauncherForActivityResult
        if (pickedUri != null) {
            blockPickerScope.launch {
                val blockId = java.util.UUID.randomUUID().toString()
                val saved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    savePickedImageToAppStorage(blockPickerContext, pickedUri, blockId)
                }
                if (saved != null) {
                    val created = attachedVm?.addImageBlock(
                        pageId = pageId,
                        uri = saved.first,
                        aspectRatio = saved.second
                    )
                    selectedExtraBlockId = created?.id
                }
            }
        }
    }
    // v3.4.1.5 G3: Photo -> OCR -> TextBlock flow (gallery or camera)
    var showPhotoOcrSourceDialog by remember { mutableStateOf(false) }
    var ocrCameraTempFile by remember { mutableStateOf<File?>(null) }
    var ocrPendingPreviewText by remember { mutableStateOf<String?>(null) }
    var ocrInProgress by remember { mutableStateOf(false) }
    val runPhotoOcrUri: (android.net.Uri) -> Unit = { uri ->
        ocrInProgress = true
        blockPickerScope.launch {
            val recognized = app.omkar.lockedin.nativeui.ink.OcrHelper.recognizeTextFromUri(blockPickerContext, uri)
            ocrInProgress = false
            if (recognized.isNullOrBlank()) {
                Toast.makeText(blockPickerContext, blockPickerContext.getString(R.string.ocr_no_text_found), Toast.LENGTH_SHORT).show()
            } else {
                ocrPendingPreviewText = recognized
            }
        }
    }
    val ocrGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri ->
        if (pickedUri != null) {
            runPhotoOcrUri(pickedUri)
        }
    }
    val ocrCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { ok ->
        val tempFile = ocrCameraTempFile
        ocrCameraTempFile = null
        if (ok && tempFile != null && tempFile.exists() && tempFile.length() > 0L) {
            runPhotoOcrUri(android.net.Uri.fromFile(tempFile))
        } else {
            tempFile?.delete()
        }
    }
    val launchOcrCamera: () -> Unit = {
        val (file, uri) = app.omkar.lockedin.nativeui.ocr.DocumentImportPipeline.createCameraCaptureUri(blockPickerContext)
        ocrCameraTempFile = file
        ocrCameraLauncher.launch(uri)
    }
    val ocrCameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchOcrCamera()
        } else {
            Toast.makeText(blockPickerContext, blockPickerContext.getString(R.string.ocr_camera_denied), Toast.LENGTH_SHORT).show()
        }
    }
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
    var showLassoCardDialog by remember { mutableStateOf(false) }
    val studyAidVm = remember { StudyAidViewModel() }
    val studyAidState by studyAidVm.uiState.collectAsStateWithLifecycle()
    var showStudyAidSheet by remember { mutableStateOf(false) }
    var studyAidSourceText by remember { mutableStateOf("") }
    DisposableEffect(studyAidVm) {
        onDispose { studyAidVm.clear() }
    }
    var showDiagramBrowser by remember { mutableStateOf(false) }
    val diagramCtx = androidx.compose.ui.platform.LocalContext.current
    val diagramKey = "${uiState.activeDeck?.id ?: "board"}_p${uiState.activeDeck?.safePageIndex ?: 0}"
    var insertedDiagramAssetPath by remember(diagramKey) {
        mutableStateOf(
            diagramCtx.getSharedPreferences("lockedin_notebook_diagrams_v1", android.content.Context.MODE_PRIVATE)
                .getString("diag_$diagramKey", null)
        )
    }
    var lassoCardDraftFront by remember { mutableStateOf("") }
    var lassoCardDraftBack by remember { mutableStateOf("") }
    var lassoCardDraftStrokeIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var lassoCardIsTextNote by remember { mutableStateOf(false) }
    var checkStepTitle by remember { mutableStateOf<String?>(null) }
    var checkStepBody by remember { mutableStateOf<String?>(null) }
    var checkStepLoading by remember { mutableStateOf(false) }
    var gridSnapEnabled by rememberSaveable { mutableStateOf(false) }
    var showTabStrip by rememberSaveable { mutableStateOf(true) }
    var showTabPickerMenu by remember { mutableStateOf(false) }
    val openNotebookTabs = remember { mutableStateListOf<NoteDeck>() }
    var allSavedDecks by remember { mutableStateOf<List<NoteDeck>>(emptyList()) }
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
    // R2 Step 3: export options dialog state.
    var showExportDialog by remember { mutableStateOf(false) }
    var exportScope by remember { androidx.compose.runtime.mutableIntStateOf(0) } // 0 whole notebook, 1 current page, 2 range
    var exportRangeFrom by remember { mutableStateOf("1") }
    var exportRangeTo by remember { mutableStateOf("") }
    var exportIncludeTitle by remember { mutableStateOf(true) }
    var exportIncludeRuled by remember { mutableStateOf(false) }
    var exportIncludePageNumbers by remember { mutableStateOf(true) }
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
    // v3.5.36 G1: Read ONLY inside draw-phase lambdas of isolated leaf composables (never in ProNotebookStudio).
    var liveStrokeTick by remember { mutableIntStateOf(0) }
    // v3.5.36 G2: Synchronous wet-to-dry handoff buffer preventing 1-2 frame flicker on pen-up.
    val pendingHandoffStrokes = remember { mutableStateListOf<app.omkar.lockedin.nativeui.ink.PendingHandoffEntry>() }
    val lastBakedStrokeIdsRef = remember { java.util.concurrent.atomic.AtomicReference<Set<String>>(emptySet()) }
    val lastBakedCountRef = remember { java.util.concurrent.atomic.AtomicInteger(0) }
    // v3.5.37 G2/G3: Strictly local state controller for always-mounted pointer-anchored radial menu.
    // Never read its fields in ProNotebookStudio composition body.
    val radialMenuState = rememberPointerRadialMenuState()
    var isCanvasDrawing by remember { mutableStateOf(false) }
    LaunchedEffect(isCanvasDrawing) {
        onCanvasDrawingChanged(isCanvasDrawing)
    }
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
    var isSelectionDragging by remember { mutableStateOf(false) }
    var isZoomingOrPanning by remember { mutableStateOf(false) }
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapScreenPos by remember { mutableStateOf(Offset.Zero) }
    val context = LocalContext.current
    // v3.5.14 G1–G3: Chapter Binder Loop Seal + Source Stamps (refreshes ONLY on notebook open / page change).
    val loopSealDeckId = uiState.activeDeck?.id
    val loopSealPageId = uiState.activeDeck?.activePage?.pageId
    val loopSealPageIndex = uiState.activeDeck?.safePageIndex ?: 0
    val loopSealSubject = uiState.activeDeck?.folderName?.ifBlank { uiState.selectedFolder } ?: uiState.selectedFolder
    val loopSealTitle = uiState.activeDeck?.title?.ifBlank { "From this page" } ?: "From this page"
    var loopSealExpanded by remember(loopSealDeckId, loopSealPageId) { mutableStateOf(false) }
    var loopSealLastOpenMs by remember(loopSealDeckId) { mutableStateOf(0L) }
    var loopSealLastOpenReady by remember(loopSealDeckId) { mutableStateOf(false) }
    var loopSealSessionPulseFired by remember(loopSealDeckId) { mutableStateOf(false) }
    var loopSealRefreshTick by remember(loopSealDeckId, loopSealPageId) { mutableIntStateOf(0) }
    var pendingLiftOrigin by remember(loopSealDeckId, loopSealPageId) {
        mutableStateOf(
            app.omkar.lockedin.nativeui.ui.notebook.FlashcardLiftLogic.DEFAULT_START_X_FRACTION to
                app.omkar.lockedin.nativeui.ui.notebook.FlashcardLiftLogic.DEFAULT_START_Y_FRACTION
        )
    }
    var loopSealState by remember(loopSealDeckId, loopSealPageId) {
        mutableStateOf(
            LoopSealLogic.computeLoopSealState(
                allCards = emptyList(),
                pageId = loopSealPageId.orEmpty(),
                strokes = wbState.personalStrokes,
                blocks = activePageBlocks,
                notebookId = loopSealDeckId.orEmpty(),
                pageIndex = loopSealPageIndex,
                nowMs = System.currentTimeMillis(),
                lastOpenMs = 0L,
                subject = loopSealSubject,
                deckTitle = loopSealTitle
            )
        )
    }
    var loopSealStamps by remember(loopSealDeckId, loopSealPageId) {
        mutableStateOf<List<LoopSealLogic.SourceStampTarget>>(emptyList())
    }
    // G3: Read previous open timestamp once per notebook open, then record the new open timestamp.
    LaunchedEffect(loopSealDeckId) {
        val deckId = loopSealDeckId ?: return@LaunchedEffect
        val prefs = context.getSharedPreferences(LoopSealLogic.PREFS_NAME, Context.MODE_PRIVATE)
        val key = LoopSealLogic.lastOpenKey(deckId)
        val previousOpen = prefs.getLong(key, 0L)
        loopSealLastOpenMs = previousOpen
        loopSealSessionPulseFired = false
        loopSealLastOpenReady = true
        prefs.edit().putLong(key, System.currentTimeMillis()).apply()
    }
    // G1.14 / v3.5.16 G0.5 rec 3: Refresh strictly on notebook open, page change, or card creation bump (no reactive flow).
    LaunchedEffect(loopSealDeckId, loopSealPageId, loopSealLastOpenReady, loopSealRefreshTick) {
        if (!loopSealLastOpenReady) return@LaunchedEffect
        val deckId = loopSealDeckId ?: return@LaunchedEffect
        val pageId = loopSealPageId ?: return@LaunchedEffect
        val pageSnapshot = uiState.activeDeck?.activePage
        val strokesSnapshot = pageSnapshot?.strokes ?: wbState.personalStrokes
        val blocksSnapshot = pageSnapshot?.extraBlocks ?: activePageBlocks
        val nowMs = System.currentTimeMillis()
        val prevOpen = loopSealLastOpenMs
        val (nextState, nextStamps) = withContext(Dispatchers.IO) {
            val allCards = runCatching {
                RevisionDeckStore.loadAllDecks(context).flatMap { deck -> deck.cards }
            }.getOrDefault(emptyList())
            val computed = LoopSealLogic.computeLoopSealState(
                allCards = allCards,
                pageId = pageId,
                strokes = strokesSnapshot,
                blocks = blocksSnapshot,
                notebookId = deckId,
                pageIndex = loopSealPageIndex,
                nowMs = nowMs,
                lastOpenMs = prevOpen,
                subject = loopSealSubject,
                deckTitle = loopSealTitle
            )
            val stamps = LoopSealLogic.computeSourceStamps(
                matchedCards = computed.matchedCards,
                blocks = blocksSnapshot,
                strokes = strokesSnapshot,
                lastOpenMs = prevOpen
            )
            computed to stamps
        }
        loopSealState = nextState
        loopSealStamps = nextStamps
    }
    // R2 Step 1b/1c: front-buffer surface for the active freehand stroke + latency debug.
    val latencyDebugEnabled = remember {
        context.getSharedPreferences("lockedin_latency_debug", Context.MODE_PRIVATE)
            .getBoolean("enabled", false)
    }
    val frontBufferHolder = remember { mutableStateOf<android.view.SurfaceHolder?>(null) }
    val frontPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeCap = android.graphics.Paint.Cap.ROUND
            strokeJoin = android.graphics.Paint.Join.ROUND
        }
    }
    val frontPath = remember { android.graphics.Path() }
    fun frontBufferActive(): Boolean =
        (wbState.tool == WhiteboardTool.PEN || wbState.tool == WhiteboardTool.HIGHLIGHTER) &&
            (wbState.penStyle == PenStyle.FOUNTAIN || wbState.penStyle == PenStyle.BALLPOINT)

    // v3.5.36 G1: Helper invoked inside draw phase / touch handlers so ProNotebookStudio never reads frontBufferHolder.
    fun isFrontBufferInUse(): Boolean = frontBufferActive() && frontBufferHolder.value != null
    // v3.4.1.5 G5: battery-aware prediction skip + focus-freeze idle tracking for front buffer
    val batteryThrottled by app.omkar.lockedin.nativeui.ink.rememberBatteryThrottledState()
    val inkFocusRunning by app.omkar.lockedin.nativeui.ink.rememberFocusRunningState()
    val latestReducedMotionForInk = app.omkar.lockedin.nativeui.motion.LocalReducedMotion.current
    var inkLastTouchMs by remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
    var inkWetFrameCounter by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var inkFocusFrozen by remember { mutableStateOf(false) }
    LaunchedEffect(inkFocusRunning, inkLastTouchMs) {
        if (!inkFocusRunning) {
            inkFocusFrozen = false
            return@LaunchedEffect
        }
        inkFocusFrozen = app.omkar.lockedin.nativeui.ink.InkPowerPolicy.shouldFreezeWetLayer(
            true, System.currentTimeMillis(), inkLastTouchMs
        )
        while (!inkFocusFrozen && inkFocusRunning) {
            delay(5_000L)
            inkFocusFrozen = app.omkar.lockedin.nativeui.ink.InkPowerPolicy.shouldFreezeWetLayer(
                true, System.currentTimeMillis(), inkLastTouchMs
            )
        }
    }

    fun drawFrontBufferStroke() {
        val holder = frontBufferHolder.value ?: return
        val srcPts = livePointsBuffer
        // Skip every 2nd active frame while battery-throttled without clearing the prior live stroke.
        if (srcPts.isNotEmpty() && !inkFocusFrozen && frontBufferActive()) {
            inkWetFrameCounter++
            if (app.omkar.lockedin.nativeui.ink.InkPowerPolicy.shouldSkipFrame(batteryThrottled, inkWetFrameCounter)) return
        }
        val canvas = runCatching { holder.lockHardwareCanvas() }.getOrNull() ?: return
        try {
            canvas.drawColor(android.graphics.Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
            if (!frontBufferActive() || inkFocusFrozen) return
            val ptCount = srcPts.size
            if (ptCount == 0) return
            val w = canvas.width.toFloat()
            val h = canvas.height.toFloat()
            if (w <= 0f || h <= 0f) return
            val zoom = wbState.zoomScale.coerceAtLeast(0.25f)
            canvas.translate(wbState.panOffsetX, wbState.panOffsetY)
            canvas.scale(zoom, zoom, w * 0.5f, h * 0.5f)
            val isHi = wbState.tool == WhiteboardTool.HIGHLIGHTER
            val baseWidth = if (isHi) {
                (wbState.strokeThickness * 2.2f).coerceIn(6f, 48f)
            } else {
                wbState.strokeThickness.coerceIn(1f, 24f)
            }
            val argb = Color(wbState.selectedColorArgb).toArgb()
            frontPaint.color = if (isHi) (argb and 0x00FFFFFF) or (107 shl 24) else argb
            frontPaint.pathEffect = null

            // v3.5.36 G3: Unified zero-alloc quadratic-Bezier fast path (removed >160 pt threshold
            // and per-move OutlineInk/ArrayList/prediction allocations). Full OutlineInk polygon bakes
            // once on pen-up inside InkRenderer.
            if (ptCount == 1) {
                val p0 = srcPts[0]
                frontPaint.style = android.graphics.Paint.Style.FILL
                canvas.drawCircle(p0.x * w, p0.y * h, (baseWidth * 0.5f).coerceAtLeast(0.75f), frontPaint)
                frontPaint.style = android.graphics.Paint.Style.STROKE
                return
            }

            frontPath.rewind()
            val p0 = srcPts[0]
            frontPath.moveTo(p0.x * w, p0.y * h)
            val lastIdx = ptCount - 1
            for (i in 1 until lastIdx) {
                val cur = srcPts[i]
                val next = srcPts[i + 1]
                val cx = cur.x * w
                val cy = cur.y * h
                frontPath.quadTo(cx, cy, (cx + next.x * w) * 0.5f, (cy + next.y * h) * 0.5f)
            }
            val last = srcPts[lastIdx]
            frontPath.lineTo(last.x * w, last.y * h)

            // Zero-alloc inline velocity prediction (matches WhiteboardModel.predictStrokePoints: count=2, maxExt=0.02f).
            if (ptCount >= 3 && app.omkar.lockedin.nativeui.ink.InkPowerPolicy.isPredictionEnabled(true, latestReducedMotionForInk, batteryThrottled)) {
                val prev = srcPts[lastIdx - 1]
                val vx = last.x - prev.x
                val vy = last.y - prev.y
                val stepLen = kotlin.math.hypot(vx.toDouble(), vy.toDouble()).toFloat()
                if (stepLen > 0f && stepLen.isFinite()) {
                    val totalLen = stepLen * 2f
                    val scale = if (totalLen > 0.02f) 0.02f / totalLen else 1f
                    var predX = last.x + vx * scale * 2f
                    var predY = last.y + vy * scale * 2f
                    if (!isInfiniteBoard) {
                        predX = predX.coerceIn(0f, 1f)
                        predY = predY.coerceIn(0f, 1f)
                    }
                    frontPath.lineTo(predX * w, predY * h)
                }
            }

            frontPaint.style = android.graphics.Paint.Style.STROKE
            frontPaint.strokeWidth = baseWidth.coerceAtLeast(1f)
            canvas.drawPath(frontPath, frontPaint)
        } finally {
            runCatching { holder.unlockCanvasAndPost(canvas) }
        }
    }

    // v3.5.36 G1: Do NOT key on liveStrokeTick — drawFrontBufferStroke() is invoked synchronously
    // on ACTION_DOWN/MOVE/UP. Keying on liveStrokeTick previously recomposed all of ProNotebookStudio
    // and cancelled/relaunched this coroutine on every single pointer move.
    LaunchedEffect(
        wbState.zoomScale, wbState.panOffsetX, wbState.panOffsetY,
        wbState.selectedColorArgb, wbState.strokeThickness, wbState.tool, wbState.penStyle, canvasSize
    ) {
        drawFrontBufferStroke()
    }

    val ioScope = rememberCoroutineScope()

    // v3.6.4 G1 + v3.6.7 G1: Constellation 2D full-syllabus loader (Room syllabus_nodes + closure + Mistake DNA)
    LaunchedEffect(showConstellation2dDialog, uiState.decks) {
        if (!showConstellation2dDialog) return@LaunchedEffect
        val built = withContext(Dispatchers.IO) {
            val baseConfig = app.omkar.lockedin.nativeui.data.ClassLevelFilter.readConfig(context)
            val questions = app.omkar.lockedin.nativeui.data.ClassLevelFilter.filterQuestions(
                runCatching { app.omkar.lockedin.nativeui.data.PyqBankStore.loadBundled(context) }.getOrDefault(emptyList()),
                baseConfig
            )
            val stats = runCatching { app.omkar.lockedin.nativeui.data.PyqBankStore.getStats(context) }.getOrDefault(emptyMap())
            val mistakes = runCatching {
                app.omkar.lockedin.nativeui.data.StudyHistoryStore.getAllFlaggedMistakes(context).mistakes
            }.getOrDefault(emptyList())
            val baseGraph = app.omkar.lockedin.nativeui.data.ConstellationEngine.buildGraph(
                questions = questions,
                statsById = stats,
                mistakes = mistakes,
                nowMs = System.currentTimeMillis()
            )
            val noteNodes = uiState.decks.filterNot { it.isTrashed }.map { d ->
                app.omkar.lockedin.nativeui.spatial.NoteLinkNode(
                    noteId = d.id,
                    title = d.title,
                    folderName = d.folderName,
                    linkedConceptIds = d.tags,
                    updatedAtMs = d.updatedAtMs
                )
            }
            val db = (context.applicationContext as? app.omkar.lockedin.Application)?.getContainer()?.database
            app.omkar.lockedin.nativeui.spatial.Constellation2dLoader.load(
                syllabusNodeDao = db?.syllabusNodeDao(),
                mistakeDnaDao = db?.mistakeDnaDao(),
                constellationGraph = baseGraph,
                notes = noteNodes,
                flaggedMistakes = mistakes
            )
        }
        constellation2dGraph = built
    }
    val ghostController = remember(ghostOverlayEnabled) {
        if (!ghostOverlayEnabled) null
        else {
            val db = ghostDbRef.value ?: app.omkar.lockedin.data.spatial.SpatialMemoryDatabase.build(context)
                .also { ghostDbRef.value = it }
            val throttleMs = app.omkar.lockedin.nativeui.ui.theme.PerformanceMode.effectiveSpatialThrottleMs(context)
            app.omkar.lockedin.nativeui.spatial.GhostOverlayController(
                searcher = app.omkar.lockedin.nativeui.spatial.SpatialMemorySearcher(
                    dao = db.spatialMemoryDao(),
                    computeDispatcher = Dispatchers.Default,
                    ioDispatcher = Dispatchers.IO
                ),
                scope = ioScope,
                debounceMs = throttleMs,
                minIntervalMs = throttleMs
            )
        }
    }
    LaunchedEffect(ghostController) {
        if (ghostController == null) {
            ghostOverlayClusters = emptyList()
        } else {
            ghostController.state.collect { st ->
                ghostOverlayClusters = st.clusters
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            ghostDbRef.value?.close()
            ghostDbRef.value = null
        }
    }

    // D7: OCR-gated AI check of lassoed rough work. Garbled text never reaches the AI.
    val runCheckStep: (String) -> Unit = { rough ->
        val clean = rough.trim()
        checkStepTitle = "Check Step"
        if (!CheckStepLogic.isUsableOcr(clean)) {
            checkStepBody = CheckStepLogic.FALLBACK_OCR
            checkStepLoading = false
        } else {
            checkStepBody = null
            checkStepLoading = true
            val appCtx = context.applicationContext
            ioScope.launch(Dispatchers.IO) {
                val text = runCatching {
                    val container = (appCtx as? app.omkar.lockedin.Application)?.getContainer()
                    val keyStore = container?.aiKeyStore
                    val client = container?.byokClient
                    if (container == null || keyStore?.activeProvider() == null || client == null) {
                        "Save a BYOK key in Settings → AI Assistant first."
                    } else {
                        val systemCtx = container.studentContextRepository.asSystemContext()
                        val response = client.callCheckStep(clean, systemCtx)
                        response.getOrNull()?.trim().orEmpty().ifBlank {
                            response.exceptionOrNull()?.message ?: "AI unavailable. Try again."
                        }
                    }
                }.getOrDefault("AI unavailable. Try again.")
                withContext(Dispatchers.Main) {
                    checkStepBody = text
                    checkStepLoading = false
                }
            }
        }
    }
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
    val runPdfExport: () -> Unit = {
        if (!isExportingPdf) {
            isExportingPdf = true
            ioScope.launch {
                val baseDeck = uiState.activeDeck ?: NoteDeck(
                    folderName = uiState.selectedFolder,
                    title = "${uiState.selectedFolder} Notes",
                    pages = listOf(NotePage(strokes = wbState.personalStrokes))
                )
                val totalPages = baseDeck.pages.size.coerceAtLeast(1)
                val (firstPage, lastPage) = when (exportScope) {
                    1 -> baseDeck.safePageIndex to baseDeck.safePageIndex
                    2 -> {
                        val a = (exportRangeFrom.toIntOrNull() ?: 1) - 1
                        val b = (exportRangeTo.toIntOrNull() ?: totalPages) - 1
                        minOf(a, b).coerceIn(0, totalPages - 1) to maxOf(a, b).coerceIn(0, totalPages - 1)
                    }
                    else -> 0 to (totalPages - 1)
                }
                val options = NotesStorage.PdfExportOptions(
                    firstPage = firstPage,
                    lastPage = lastPage,
                    includeTitlePage = exportIncludeTitle,
                    includeRuledBackground = exportIncludeRuled,
                    includePageNumbers = exportIncludePageNumbers
                )
                val pdfFile = withContext(Dispatchers.IO) {
                    app.omkar.lockedin.nativeui.ink.PdfExporter.exportDeckToPdf(context, baseDeck, options)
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
    val exportAndSharePdf: () -> Unit = { showExportDialog = true }
    val hostView = LocalView.current
    val runOfflineSummary: (String) -> Unit = { noteText ->
        try {
            offlineSummaryText = app.omkar.lockedin.nativeui.study.OfflineStudyEngine.localSummary(noteText)
            offlineSummaryHasByok = app.omkar.lockedin.nativeui.ai.ByokVault.cachedConfig()?.isConfigured == true
            offlineSummaryPrompt = NotebookEditorChromeLogic.buildSummarizePrompt(
                noteTitle = uiState.activeDeck?.title ?: uiState.selectedFolder,
                noteText = noteText
            )
            showOfflineSummaryDialog = true
        } catch (e: IllegalArgumentException) {
            Toast.makeText(
                context,
                e.message ?: "Add some writing or a text block to summarize",
                Toast.LENGTH_LONG
            ).show()
        }
    }
    val handleSummarizeNote: () -> Unit = {
        val noteText = NotebookEditorChromeLogic.extractNoteTextForSummary(uiState.activeDeck?.activePage)
        if (noteText.isBlank()) {
            Toast.makeText(context, "Add some writing or a text block to summarize", Toast.LENGTH_LONG).show()
        } else {
            ioScope.launch {
                val hasByok = runCatching {
                    app.omkar.lockedin.nativeui.ai.ByokVault.getConfigAsync(context).isConfigured
                }.getOrDefault(false)
                offlineSummaryHasByok = hasByok
                offlineSummaryPrompt = NotebookEditorChromeLogic.buildSummarizePrompt(
                    noteTitle = uiState.activeDeck?.title ?: uiState.selectedFolder,
                    noteText = noteText
                )
                if (!hasByok) {
                    runOfflineSummary(noteText)
                } else {
                    showSummarizeByokDialog = true
                }
            }
        }
    }
    val handleGenerateFlashcards: () -> Unit = {
        val noteText = NotebookEditorChromeLogic.extractNoteTextForSummary(uiState.activeDeck?.activePage)
        val strokeItems = wbState.personalStrokes.filter {
            it.shape in setOf("text", "cloze", "mindmap_hub", "mindmap_branch") && it.text.isNotBlank()
        }
        val offlineCards = if (noteText.isNotBlank()) {
            runCatching {
                app.omkar.lockedin.nativeui.study.OfflineStudyEngine.localCards(
                    source = noteText,
                    count = 10,
                    subject = uiState.selectedFolder
                )
            }.getOrDefault(emptyList())
        } else emptyList()
        when {
            offlineCards.isNotEmpty() -> {
                val (deckBuilt, added) = RevisionDeckStore.addOfflineCards(
                    context = context,
                    subject = uiState.selectedFolder,
                    cards = offlineCards
                )
                if (strokeItems.isNotEmpty()) {
                    RevisionDeckStore.createFlashcardsFromNotebookElements(
                        context = context,
                        subject = uiState.selectedFolder,
                        elements = strokeItems,
                        sourceNoteId = uiState.activeDeck?.id,
                        sourcePageId = uiState.activeDeck?.activePage?.pageId
                    )
                }
                Toast.makeText(context, "Added $added cards to revision deck", Toast.LENGTH_SHORT).show()
                loopSealRefreshTick++
                onLaunchFlashcards(deckBuilt)
            }
            strokeItems.isNotEmpty() -> {
                val cardDeck = RevisionDeckStore.createFlashcardsFromNotebookElements(
                    context = context,
                    subject = uiState.selectedFolder,
                    elements = strokeItems,
                    sourceNoteId = uiState.activeDeck?.id,
                    sourcePageId = uiState.activeDeck?.activePage?.pageId
                )
                loopSealRefreshTick++
                onLaunchFlashcards(cardDeck)
            }
            else -> {
                Toast.makeText(context, "Add some writing or a text block to summarize", Toast.LENGTH_LONG).show()
            }
        }
    }
    val exportCurrentNotePdf: () -> Unit = {
        if (!isExportingPdf) {
            isExportingPdf = true
            val pageSnapshot = (uiState.activeDeck?.activePage ?: NotePage()).copy(
                strokes = wbState.personalStrokes,
                template = localPageTemplate.name
            )
            val noteTitle = uiState.activeDeck?.title?.ifBlank { "${uiState.selectedFolder} Note" }
                ?: "${uiState.selectedFolder} Note"
            ioScope.launch {
                val outFile = File(
                    app.omkar.lockedin.nativeui.ink.PdfExporter.resolveExportDir(context),
                    app.omkar.lockedin.nativeui.ink.PdfExporter.buildNoteFilename(noteTitle)
                )
                val ok = withContext(Dispatchers.IO) {
                    app.omkar.lockedin.nativeui.ink.PdfExporter.exportNoteToPdf(
                        context = context,
                        notePage = pageSnapshot,
                        outputFile = outFile,
                        title = noteTitle
                    )
                }
                isExportingPdf = false
                if (ok) {
                    app.omkar.lockedin.nativeui.ink.PdfExporter.sharePdfWithFeedback(
                        context = context,
                        pdfFile = outFile,
                        title = noteTitle,
                        view = hostView
                    )
                } else {
                    app.omkar.lockedin.nativeui.ink.PdfExporter.handleExportFailure(context, hostView)
                }
            }
        }
    }

    // R2 Step 3: export options (scope, title page, ruled background, page numbers).
    if (showStructureNoteDialog) {
        StructureNoteDialog(
            onDismiss = { showStructureNoteDialog = false }
        )
    }
    if (showConceptMapDialog) {
        ConceptMapDialog(
            onDismiss = { showConceptMapDialog = false }
        )
    }
    if (showTemplateDialog) {
        DiagramTemplateDialog(
            onDismiss = { showTemplateDialog = false }
        )
    }
    if (showExportDialog) {
        GlassAlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text(stringResource(R.string.nb_export_pdf)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Motion.SPACE_8)) {
                    listOf("Whole notebook", "Current page", "Page range").forEachIndexed { idx, label ->
                        val selected = exportScope == idx
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(if (selected) LocalLockedInPalette.current.primaryDim.copy(alpha = 0.65f) else palette.surface)
                                .border(1.dp, if (selected) LocalLockedInPalette.current.primaryBright.copy(alpha = 0.6f) else palette.border, RoundedCornerShape(Dimens.radiusSm))
                                .hapticClickable { exportScope = idx }
                                .padding(horizontal = Dimens.space3, vertical = Motion.SPACE_8),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                        ) {
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = LocalLockedInPalette.current.primaryBright, modifier = Modifier.size(16.dp)) // decorative
                            }
                            Text(label, color = palette.textPrimary, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                    if (exportScope == 2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space2), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = exportRangeFrom,
                                onValueChange = { exportRangeFrom = it.filter { c -> c.isDigit() }.take(4) },
                                label = { Text(stringResource(R.string.nb_from)) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = exportRangeTo,
                                onValueChange = { exportRangeTo = it.filter { c -> c.isDigit() }.take(4) },
                                label = { Text(stringResource(R.string.nb_to)) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.nb_title_page), color = palette.textPrimary)
                        Switch(checked = exportIncludeTitle, onCheckedChange = { exportIncludeTitle = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.nb_ruled_background), color = palette.textPrimary)
                        Switch(checked = exportIncludeRuled, onCheckedChange = { exportIncludeRuled = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.nb_page_numbers), color = palette.textPrimary)
                        Switch(checked = exportIncludePageNumbers, onCheckedChange = { exportIncludePageNumbers = it })
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExportDialog = false
                        runPdfExport()
                    },
                    enabled = !isExportingPdf
                ) { Text(if (isExportingPdf) "Exporting…" else "Export & share") }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) { Text(stringResource(R.string.nb_cancel)) }
            }
        )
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
    var panSettleJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val latestTool by rememberUpdatedState(wbState.tool)
    val latestStrokes by rememberUpdatedState(wbState.personalStrokes)
    val latestPageBlocks by rememberUpdatedState(activePageBlocks)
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
    val defaultInkTextColor = if (isLightPaper) LockedInColors.Gray900 else palette.textPrimary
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
    val undoHaptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val handleStudioUndoToLastSave: () -> Unit = {
        val count = attachedVm?.undoToLastSave() ?: 0
        if (count > 0) {
            lassoSelectedIds = emptySet()
            showLassoMistakePicker = false
            Toast.makeText(
                context,
                context.getString(R.string.notes_reverted_to_last_save, count),
                Toast.LENGTH_SHORT
            ).show()
            undoHaptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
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

    val isLandscapeImmersive = isLandscape && isImmersiveFullscreen && !isInfiniteBoard
    val showPageBoundary = PageFrameLogic.shouldShowPageBoundary(
        isInfiniteBoard = isInfiniteBoard,
        isLandscapeImmersive = isLandscapeImmersive,
        zoomScale = wbState.zoomScale
    )
    val latestIsLandscapeImmersive by rememberUpdatedState(isLandscapeImmersive)
    val immersiveScrollState = rememberScrollState()
    val stageBgColor = when {
        isInfiniteBoard -> paperBgColor
        isLandscapeImmersive && !showPageBoundary -> paperBgColor
        isLightPaper -> Color(0xFF141821)
        else -> Color(0xFF07090E)
    }
    val pageBorderColor = if (isLightPaper) Color.Black.copy(alpha = 0.22f) else palette.border.copy(alpha = 0.85f)
    val canvasOuterShape = if (isLandscapeImmersive) androidx.compose.ui.graphics.RectangleShape else RoundedCornerShape(Dimens.radiusMd)
    val canvasComposable: @Composable (Modifier) -> Unit = { boxMod ->
        Box(
            modifier = boxMod
                .clip(canvasOuterShape)
                .background(stageBgColor)
                .ergonomicFocusAndHoverRing(canvasOuterShape)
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
                .onSizeChanged { /* stage measured by BoxWithConstraints below */ }
        ) {
            val pointerState = remember { StudioCanvasPointerState() }
            val disallowIntercept = remember { RequestDisallowInterceptTouchEvent() }
            val palmWithStylusPx = with(density) { 36.dp.toPx() }
            val palmFingerOnlyPx = with(density) { 78.dp.toPx() }
            val latestCanvasSize by rememberUpdatedState(canvasSize)
            val latestColorArgb by rememberUpdatedState(wbState.selectedColorArgb)
            val latestPaperColor by rememberUpdatedState(paperBgColor)
            val latestIsLightPaperForMenu by rememberUpdatedState(isLightPaper)
            val radialLongPressJobRef = remember { java.util.concurrent.atomic.AtomicReference<kotlinx.coroutines.Job?>(null) }
            val hoverRadialJobRef = remember { java.util.concurrent.atomic.AtomicReference<kotlinx.coroutines.Job?>(null) }
            val hoverCoordsRef = remember { FloatArray(2) }

            fun cancelRadialTimers() {
                radialLongPressJobRef.getAndSet(null)?.cancel()
                hoverRadialJobRef.getAndSet(null)?.cancel()
            }

            fun dispatchRadialMenuSlot(slot: RadialMenuSlot?) {
                if (slot == null) return
                when (slot.action) {
                    RadialMenuAction.TOOL_PEN -> onSelectTool(WhiteboardTool.PEN)
                    RadialMenuAction.TOOL_HIGHLIGHTER -> onSelectTool(WhiteboardTool.HIGHLIGHTER)
                    RadialMenuAction.TOOL_ERASER -> onSelectTool(WhiteboardTool.ERASER)
                    RadialMenuAction.TOOL_LASSO -> onSelectTool(WhiteboardTool.LASSO)
                    RadialMenuAction.UNDO -> handleStudioUndo()
                    RadialMenuAction.CYCLE_COLOR -> onSelectColor(
                        RadialMenuGeometry.nextQuickColorArgb(latestColorArgb, latestIsLightPaperForMenu)
                    )
                }
                Haptics.select(hostView)
            }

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

            fun isPalmMotionPointer(
                ev: MotionEvent,
                pIdx: Int,
                applyPenCooldown: Boolean = false
            ): Boolean {
                val toolType = ev.getToolType(pIdx)
                if (isStylusToolType(toolType) || toolType == MotionEvent.TOOL_TYPE_MOUSE) return false
                if (pointerState.stylusHoverActive || pointerState.stylusTouching) return true
                if (applyPenCooldown &&
                    app.omkar.lockedin.nativeui.ink.PalmRejectionPolicy.shouldRejectFingerTouch(
                        isStylus = false,
                        isMouse = false,
                        isPanOrZoomTool = latestPrefs.handsScrollPanOnly,
                        nowNs = System.nanoTime(),
                        lastPenEventNs = pointerState.lastPenEventNs
                    )
                ) {
                    return true
                }
                val touchMajor = ev.getTouchMajor(pIdx)
                if (touchMajor > palmFingerOnlyPx) return true
                if ((ev.eventTime - pointerState.lastStylusActivityMs) in 0L..450L && touchMajor > palmWithStylusPx) {
                    return true
                }
                return false
            }

            fun abortActiveCanvasGesture() {
                dwellShapeJob?.cancel()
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
                isSelectionDragging = false
                isZoomingOrPanning = false
                pointerState.activePointerId = -1
                pointerState.activePointerIsStylus = false
                pointerState.isErasingGesture = false
                pointerState.activeRulerEdgeSign = null
                pointerState.mode = StudioGestureMode.NONE
                isCanvasDrawing = false
                disallowIntercept.invoke(false)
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
                    WhiteboardTool.CLOZE,
                    WhiteboardTool.TAPE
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
                liveRawInkPointsBuffer.clear()
                dwellShapeJob?.cancel()

                if (isErasing) {
                    attachedVm?.beginEraseGesture()
                    val inkMode = if (inkEnginePenStyle.type == InkEnginePenType.ERASER) inkEnginePenStyle.eraserMode else null
                    attachedVm?.eraseAtPoint(startPt, inkMode)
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
                        val sens = if (resolvedTool == WhiteboardTool.HIGHLIGHTER) 0f else 1f
                        app.omkar.lockedin.nativeui.ink.OutlineInk.inkFlowWidth(
                            baseWidth = latestThickness,
                            force = ev.getPressure(pIdx),
                            sensitivity = sens
                        ).coerceIn(0.8f, 32f)
                    } else latestThickness
                    liveWidthsBuffer.add(initialPressureW)
                    if (resolvedTool == WhiteboardTool.LASER) {
                        onEmitLaser(snappedStart.x, snappedStart.y)
                        val now = System.currentTimeMillis()
                        val sample = app.omkar.lockedin.nativeui.ink.LaserTrailSample(
                            id = "${now}_s",
                            x = snappedStart.x,
                            y = snappedStart.y,
                            createdAtMs = now,
                            colorArgb = wbState.selectedColorArgb,
                            variant = laserVariant
                        )
                        ephemeralLaserTrail = (app.omkar.lockedin.nativeui.ink.LaserFadeEngine.pruneExpired(ephemeralLaserTrail, now) + sample).takeLast(96)
                    }
                    if (smudgeModeEnabled && resolvedTool == WhiteboardTool.PEN) {
                        lastSmudgeNorm = snappedStart
                    }
                }
                if (!isFrontBufferInUse() || latencyDebugEnabled) {
                    liveStrokeTick++
                }
                if (isFrontBufferInUse()) {
                    drawFrontBufferStroke()
                }
                isCanvasDrawing = true
                disallowIntercept.invoke(true)
            }

            fun processInkSample(sx: Float, sy: Float, pressure: Float, tilt: Float, eventTimeMs: Long, isFinalSample: Boolean) {
                // R2 Step 1c: input-age EMA (uptime at handling - event time).
                val inputAgeMs = (SystemClock.uptimeMillis() - eventTimeMs).coerceAtLeast(0L).toFloat()
                pointerState.inputAgeEmaMs = if (pointerState.inputAgeSamples == 0) inputAgeMs
                    else pointerState.inputAgeEmaMs * 0.8f + inputAgeMs * 0.2f
                pointerState.inputAgeSamples++
                val moveDistFromDown = kotlin.math.hypot((sx - pointerState.downPos.x).toDouble(), (sy - pointerState.downPos.y).toDouble()).toFloat()
                if (moveDistFromDown > pointerState.movedDistancePx) pointerState.movedDistancePx = moveDistFromDown

                val sigDist = kotlin.math.hypot((sx - pointerState.lastSignificantMovePos.x).toDouble(), (sy - pointerState.lastSignificantMovePos.y).toDouble()).toFloat()
                if (sigDist > 6f) {
                    pointerState.lastSignificantMovePos = Offset(sx, sy)
                    pointerState.lastSignificantMoveMs = eventTimeMs
                }

                val isShape = pointerState.effectiveTool in setOf(
                    WhiteboardTool.LINE,
                    WhiteboardTool.DASHED_LINE,
                    WhiteboardTool.ARROW,
                    WhiteboardTool.RECTANGLE,
                    WhiteboardTool.CIRCLE,
                    WhiteboardTool.CLOZE,
                    WhiteboardTool.TAPE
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
                        val inkMode = if (inkEnginePenStyle.type == InkEnginePenType.ERASER) inkEnginePenStyle.eraserMode else null
                        attachedVm?.eraseAtPoint(pt, inkMode)
                    }
                    return
                }
                if (pointerState.effectiveTool == WhiteboardTool.LASER) {
                    val now = System.currentTimeMillis()
                    val sample = app.omkar.lockedin.nativeui.ink.LaserTrailSample(
                        id = "${now}_${ephemeralLaserTrail.size}",
                        x = pt.x,
                        y = pt.y,
                        createdAtMs = now,
                        colorArgb = wbState.selectedColorArgb,
                        variant = laserVariant
                    )
                    ephemeralLaserTrail = (app.omkar.lockedin.nativeui.ink.LaserFadeEngine.pruneExpired(ephemeralLaserTrail, now) + sample).takeLast(96)
                    if (isFinalSample) onEmitLaser(pt.x, pt.y)
                    return
                }
                if (smudgeModeEnabled && pointerState.effectiveTool == WhiteboardTool.PEN) {
                    val prev = lastSmudgeNorm
                    if (prev != null) {
                        val dx = pt.x - prev.x
                        val dy = pt.y - prev.y
                        val added = app.omkar.lockedin.nativeui.ink.SmudgeEngine.computeDisplacements(
                            strokes = latestStrokes,
                            pointerX = pt.x,
                            pointerY = pt.y,
                            deltaX = dx,
                            deltaY = dy
                        )
                        if (added.isNotEmpty()) {
                            smudgeDisplacements = app.omkar.lockedin.nativeui.ink.SmudgeEngine.mergeDisplacements(
                                smudgeDisplacements,
                                added
                            )
                        }
                    }
                    lastSmudgeNorm = pt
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
                val isQuickTap = pointerState.movedDistancePx < 28f && (ev.eventTime - pointerState.downTimeMs) < 250L
                val tapPt = mapScreenPoint(pointerState.downPos.x, pointerState.downPos.y)
                eraserCursorNorm = null

                if (isQuickTap) {
                    val tappedRevealable = latestStrokes.lastOrNull { s ->
                        if (s.isTape || s.shape == "tape") {
                            WhiteboardModel.isPointOnTape(tapPt, s)
                        } else {
                            (s.shape == "cloze" || (latestRecallView && s.shape == "mindmap_branch")) &&
                                WhiteboardModel.strokeBounds(s)?.let { b ->
                                    tapPt.x in b.left..b.right && tapPt.y in b.top..b.bottom
                                } == true
                        }
                    }
                    if (tappedRevealable != null) {
                        revealedItemIds[tappedRevealable.id] = !(revealedItemIds[tappedRevealable.id] ?: false)
                        livePointsBuffer.clear()
                        liveWidthsBuffer.clear()
                        liveRawInkPointsBuffer.clear()
                        liveStrokeTick++
                        return
                    }
                    val sinceLastTap = ev.eventTime - lastTapTimeMs
                    val distFromLastTap = kotlin.math.hypot(
                        (pointerState.downPos.x - lastTapScreenPos.x).toDouble(),
                        (pointerState.downPos.y - lastTapScreenPos.y).toDouble()
                    )
                    if (sinceLastTap in 40L..320L && distFromLastTap < 64.0) {
                        panSettleJob?.cancel()
                        val cw = latestCanvasSize.width.toFloat().coerceAtLeast(1f)
                        val ch = latestCanvasSize.height.toFloat().coerceAtLeast(1f)
                        val (nextZ, targetPanX, targetPanY) = PageFrameLogic.computeDoubleTapTransform(
                            tapX = pointerState.downPos.x,
                            tapY = pointerState.downPos.y,
                            currentZoom = latestZoom,
                            panX = latestPanX,
                            panY = latestPanY,
                            pageWidth = cw,
                            pageHeight = ch,
                            clampBounded = !latestIsInfiniteBoard
                        )
                        onZoomPan(nextZ, targetPanX, targetPanY)
                        lastTapTimeMs = 0L
                        livePointsBuffer.clear()
                        liveWidthsBuffer.clear()
                        liveRawInkPointsBuffer.clear()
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
                    if (pointerState.effectiveTool == WhiteboardTool.LASSO || pointerState.barrelLasso) {
                        val hits = if (selectionMode == app.omkar.lockedin.nativeui.ink.SelectionMode.RECTANGLE && livePointsBuffer.size >= 2) {
                            val start = livePointsBuffer.first()
                            val end = livePointsBuffer.last()
                            app.omkar.lockedin.nativeui.ink.SelectionGeometry.selectStrokesByRectangle(
                                strokes = latestStrokes,
                                x1 = start.x,
                                y1 = start.y,
                                x2 = end.x,
                                y2 = end.y,
                                cache = skeletonCache
                            )
                        } else if (livePointsBuffer.size >= 3) {
                            app.omkar.lockedin.nativeui.ink.SelectionGeometry.selectStrokesByLassoCached(
                                strokes = latestStrokes,
                                lassoPolygon = livePointsBuffer.toList(),
                                cache = skeletonCache
                            )
                        } else emptyList()
                        lassoSelectedIds = hits.map { it.id }.toSet()
                        showLassoMistakePicker = false
                        if (lassoSelectedIds.isNotEmpty()) {
                            selectedStrokeId = null
                        }
                    } else {
                        val isTapOnly = livePointsBuffer.size == 1 && isQuickTap
                        if (pointerState.activeRulerEdgeSign != null && livePointsBuffer.size >= 2) {
                            onCommitStroke(listOf(livePointsBuffer.first(), livePointsBuffer.last()))
                        } else if (!isTapOnly || pointerState.effectiveTool == WhiteboardTool.PEN || pointerState.effectiveTool == WhiteboardTool.ERASER) {
                            val committedPts = livePointsBuffer.toList()
                            val committedWidths = liveWidthsBuffer.toList()
                            val committedRaw = liveRawInkPointsBuffer.toList()
                            val cw = canvasSize.width.toFloat().coerceAtLeast(1f)
                            val ch = canvasSize.height.toFloat().coerceAtLeast(1f)
                            if (pointerState.effectiveTool == WhiteboardTool.PEN && committedPts.size >= 2) {
                                val samplePts = committedPts.mapIndexed { idx, np ->
                                    val raw = committedRaw.getOrNull(idx)
                                    InkPointSample(
                                        x = np.x * cw,
                                        y = np.y * ch,
                                        pressure = raw?.pressure ?: 1f,
                                        timeMs = raw?.timeMs ?: (idx.toLong() * 8L)
                                    )
                                }
                                val targets = InkGestureDetector.buildTargetRects(
                                    strokes = latestStrokes,
                                    blocks = latestPageBlocks,
                                    canvasWidthPx = cw,
                                    canvasHeightPx = ch
                                )
                                when (val decision = InkGestureDetector.evaluatePenUp(
                                    points = samplePts,
                                    targets = targets,
                                    density = density.density,
                                    autoConvertShapes = latestPrefs.autoConvertShapes
                                )) {
                                    is PenUpDecision.UnistrokeMatched -> {
                                        val label = context.getString(R.string.ink_converted_to_symbol, decision.match.symbol.symbol)
                                        val committed = attachedVm?.commitUnistrokeMatch(
                                            points = committedPts,
                                            pointWidths = committedWidths,
                                            rawInkPoints = committedRaw,
                                            match = decision.match,
                                            canvasWidthPx = cw,
                                            canvasHeightPx = ch,
                                            statusMessage = label
                                        ) == true
                                        if (committed) {
                                            inkSnapToastMessage = label
                                            conversionToast = ConversionToastState(
                                                strokeId = wbState.personalStrokes.lastOrNull()?.id.orEmpty(),
                                                label = label,
                                                detectedKind = decision.match.symbol.name,
                                                alternates = emptyList(),
                                                isSymbol = true
                                            )
                                        } else if (committedWidths.size == committedPts.size) {
                                            onCommitStrokeWithWidths(committedPts, committedWidths, committedRaw)
                                        } else {
                                            onCommitStroke(committedPts)
                                        }
                                    }
                                    is PenUpDecision.GestureMatched -> {
                                        when (val gesture = decision.gesture) {
                                            is InkGesture.Surround -> {
                                                if (gesture.targetStrokeIds.isNotEmpty()) {
                                                    lassoSelectedIds = gesture.targetStrokeIds.toSet()
                                                    showLassoMistakePicker = false
                                                    selectedStrokeId = null
                                                }
                                                if (gesture.targetBlockIds.isNotEmpty()) {
                                                    selectedExtraBlockId = gesture.targetBlockIds.first()
                                                }
                                                gestureToastText = "Selected ${gesture.targetStrokeIds.size + gesture.targetBlockIds.size} item(s)"
                                            }
                                            is InkGesture.Scratch -> {
                                                val count = gesture.targetStrokeIds.size + gesture.targetBlockIds.size
                                                attachedVm?.applyInkGesture(gesture, wbState.selectedColorArgb, wbState.strokeThickness, cw, ch)
                                                inkSnapToastMessage = context.getString(R.string.ink_gesture_scratched, count)
                                            }
                                            is InkGesture.Underline -> {
                                                attachedVm?.applyInkGesture(gesture, wbState.selectedColorArgb, wbState.strokeThickness, cw, ch)
                                                inkSnapToastMessage = context.getString(R.string.ink_gesture_underlined)
                                            }
                                            is InkGesture.StrikeThrough -> {
                                                attachedVm?.applyInkGesture(gesture, wbState.selectedColorArgb, wbState.strokeThickness, cw, ch)
                                                inkSnapToastMessage = context.getString(R.string.ink_gesture_strikethrough)
                                            }
                                        }
                                    }
                                    PenUpDecision.KeepInkAndScheduleDwell -> {
                                        val committed = attachedVm?.commitWhiteboardStrokeReturning(committedPts, committedWidths, committedRaw)
                                        if (committed != null) {
                                            val color = Color(WhiteboardModel.calibrateInkColorForPaper(committed.colorArgb, isLightPaper))
                                            pendingHandoffStrokes.add(
                                                app.omkar.lockedin.nativeui.ink.PendingHandoffEntry(
                                                    stroke = InkStrokeAdapter.fromSharedStroke(committed, cw, ch, colorOverride = color),
                                                    expectedUpstreamCount = Int.MAX_VALUE
                                                )
                                            )
                                        } else {
                                            val handoffSamples = committedPts.mapIndexed { idx, np ->
                                                val raw = committedRaw.getOrNull(idx)
                                                InkPointSample(
                                                    x = np.x * cw,
                                                    y = np.y * ch,
                                                    pressure = raw?.pressure ?: 1f,
                                                    timeMs = raw?.timeMs ?: (idx.toLong() * 8L)
                                                )
                                            }
                                            val handoffColor = Color(WhiteboardModel.calibrateInkColorForPaper(wbState.selectedColorArgb, isLightPaper))
                                            pendingHandoffStrokes.add(
                                                app.omkar.lockedin.nativeui.ink.PendingHandoffEntry(
                                                    stroke = app.omkar.lockedin.nativeui.ink.InkStrokeData(
                                                        id = "handoff_${System.nanoTime()}",
                                                        points = handoffSamples,
                                                        color = handoffColor,
                                                        baseWidthDp = wbState.strokeThickness.coerceAtLeast(0.5f),
                                                        pressureScale = if (wbState.penStyle == PenStyle.FOUNTAIN) 0.8f else 0f,
                                                        opacity = 1f,
                                                        isHighlighter = false,
                                                        isFountain = wbState.penStyle == PenStyle.FOUNTAIN
                                                    ),
                                                    expectedUpstreamCount = latestStrokes.size + 1
                                                )
                                            )
                                            if (committedWidths.size == committedPts.size) {
                                                onCommitStrokeWithWidths(committedPts, committedWidths, committedRaw)
                                            } else {
                                                onCommitStroke(committedPts)
                                            }
                                        }
                                        Haptics.select(hostView)
                                        val endNorm = committedPts.lastOrNull()
                                        if (endNorm != null) {
                                            MathSolver.solveIfEquationAsync(samplePts, cw, ch) { answer ->
                                                if (answer != null) {
                                                    inkMathAnswer = answer to endNorm
                                                }
                                            }
                                        }
                                        if (committed != null && latestPrefs.autoConvertShapes) {
                                            val capturedId = committed.id
                                            val capturedStroke = committed
                                            val capturedPts = samplePts
                                            val capturedDensity = density.density
                                            dwellShapeJob?.cancel()
                                            dwellShapeJob = ioScope.launch {
                                                delay(DwellShapeConverter.DWELL_DELAY_MS)
                                                val shape = DwellShapeConverter.classify(
                                                    points = capturedPts,
                                                    density = capturedDensity,
                                                    strokeId = OiiXBinding.toUUID(capturedId)
                                                ) ?: return@launch
                                                val converted = DwellShapeConverter.toSharedStroke(capturedStroke, shape, cw, ch)
                                                val label = context.getString(R.string.ink_converted_to_shape, shape.shapeKey)
                                                withContext(Dispatchers.Main) {
                                                    if (attachedVm?.convertStrokeAtomically(capturedId, converted, label) == true) {
                                                        haptics.snap()
                                                        val nowMs = android.os.SystemClock.uptimeMillis()
                                                        if (ShapeSnapOverlayMath.shouldTriggerDwell(lastShapeSnapTriggerMs, nowMs)) {
                                                            lastShapeSnapTriggerMs = nowMs
                                                            val (cx, cy) = ShapeSnapOverlayMath.computeCentroid(capturedStroke.points)
                                                            shapeSnapOverlay = ShapeSnapOverlayState(
                                                                token = System.nanoTime(),
                                                                messyStroke = capturedStroke,
                                                                convertedShape = converted,
                                                                pivotXNorm = cx,
                                                                pivotYNorm = cy
                                                            )
                                                        }
                                                        inkSnapToastMessage = label
                                                        conversionToast = ConversionToastState(
                                                            strokeId = capturedId,
                                                            label = label,
                                                            detectedKind = shape.shapeKey,
                                                            alternates = NotebookEditorChromeLogic.shapeAlternatesFor(shape.shapeKey),
                                                            isSymbol = false
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else if (pointerState.effectiveTool == WhiteboardTool.HIGHLIGHTER && committedPts.isNotEmpty()) {
                                val hiSamples = committedPts.mapIndexed { idx, np ->
                                    val raw = committedRaw.getOrNull(idx)
                                    InkPointSample(
                                        x = np.x * cw,
                                        y = np.y * ch,
                                        pressure = 0.5f,
                                        timeMs = raw?.timeMs ?: (idx.toLong() * 8L)
                                    )
                                }
                                val hiColor = Color(WhiteboardModel.calibrateInkColorForPaper(wbState.selectedColorArgb, isLightPaper))
                                pendingHandoffStrokes.add(
                                    app.omkar.lockedin.nativeui.ink.PendingHandoffEntry(
                                        stroke = app.omkar.lockedin.nativeui.ink.InkStrokeData(
                                            id = "handoff_${System.nanoTime()}",
                                            points = hiSamples,
                                            color = hiColor,
                                            baseWidthDp = (wbState.strokeThickness * 2.2f).coerceIn(6f, 48f),
                                            pressureScale = 0f,
                                            opacity = 0.42f,
                                            isHighlighter = true
                                        ),
                                        expectedUpstreamCount = latestStrokes.size + 1
                                    )
                                )
                                onCommitStroke(committedPts)
                            } else if (pointerState.effectiveTool == WhiteboardTool.PEN && committedWidths.size == committedPts.size) {
                                onCommitStrokeWithWidths(committedPts, committedWidths, committedRaw)
                            } else {
                                onCommitStroke(committedPts)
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
                    dwellShapeJob?.cancel()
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
                isSelectionDragging = false
                isZoomingOrPanning = true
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
            // v3.4.1.1 G1: Layer 1 replaced by InkRenderer composable (no inline bakedCommittedBitmap).
            val revealSnapshot = revealedItemIds.toMap()
            val activeCrossFade = uiState.inkCrossFade
            val crossFadeFraction = inkCrossFadeProgress.value
            val inkRendererStrokes = remember(
                wbState.personalStrokes,
                canvasSize,
                lassoSelectedIds,
                activeSingleDragId,
                isLightPaper,
                smudgeDisplacements
            ) {
                val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                wbState.personalStrokes
                    .asSequence()
                    .filter { it.shape == "freehand" && !it.isTape && it.id !in lassoSelectedIds && it.id != activeSingleDragId }
                    .map { stroke ->
                        val color = if (stroke.isEraser) {
                            paperBgColor
                        } else {
                            Color(WhiteboardModel.calibrateInkColorForPaper(stroke.colorArgb, isLightPaper))
                        }
                        val renderStroke = if (smudgeDisplacements.isNotEmpty()) {
                            stroke.copy(
                                points = app.omkar.lockedin.nativeui.ink.SmudgeEngine.applyDisplacementsForRender(
                                    stroke,
                                    smudgeDisplacements
                                )
                            )
                        } else {
                            stroke
                        }
                        InkStrokeAdapter.fromSharedStroke(renderStroke, w, h, colorOverride = color)
                    }
                    .toList()
            }
            val specialRenderStrokes = remember(
                wbState.personalStrokes,
                lassoSelectedIds,
                activeSingleDragId
            ) {
                wbState.personalStrokes.filter {
                    (it.shape != "freehand" || it.isTape) &&
                        it.id !in lassoSelectedIds &&
                        it.id != activeSingleDragId
                }
            }

            if (isLandscapeImmersive && !showPageBoundary && isLightPaper) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .paperTexture()
                )
            }
            @OptIn(ExperimentalComposeUiApi::class)
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val aspectRatio = uiState.activeDeck?.canvasFormat?.aspectRatio
                val marginDp = if (isInfiniteBoard || isLandscapeImmersive) 0f else 12f
                val pageDims = if (isLandscapeImmersive) {
                    PageFrameLogic.computeFitWidthPageSize(
                        stageWidth = maxWidth.value,
                        stageHeight = maxHeight.value,
                        aspectRatio = aspectRatio
                    )
                } else {
                    PageFrameLogic.computePageSize(
                        stageWidth = maxWidth.value,
                        stageHeight = maxHeight.value,
                        aspectRatio = aspectRatio,
                        margin = marginDp
                    )
                }
                val pageCornerDp = if (!showPageBoundary) 0.dp else 6.dp
                val sheetShape = RoundedCornerShape(pageCornerDp)
                val sheetModifier = when {
                    isInfiniteBoard -> Modifier.fillMaxSize()
                    isLandscapeImmersive && !showPageBoundary -> Modifier
                        .align(Alignment.TopCenter)
                        .graphicsLayer { translationX = pageTurnOffset.value }
                        .size(pageDims.width.dp, pageDims.height.dp)
                        .then(if (isLightPaper) Modifier else Modifier.background(paperBgColor))
                    isLandscapeImmersive -> Modifier
                        .align(Alignment.TopCenter)
                        .graphicsLayer { translationX = pageTurnOffset.value }
                        .size(pageDims.width.dp, pageDims.height.dp)
                        .matteL1(
                            shape = sheetShape,
                            cornerRadius = pageCornerDp,
                            isDark = !isLightPaper,
                            surfaceColor = paperBgColor
                        )
                        .clip(sheetShape)
                        .border(1.5.dp, pageBorderColor, sheetShape)
                    else -> Modifier
                        .align(Alignment.Center)
                        .graphicsLayer { translationX = pageTurnOffset.value }
                        .size(pageDims.width.dp, pageDims.height.dp)
                        .matteL1(
                            shape = sheetShape,
                            cornerRadius = pageCornerDp,
                            isDark = !isLightPaper,
                            surfaceColor = paperBgColor
                        )
                        .clip(sheetShape)
                        .border(1.5.dp, pageBorderColor, sheetShape)
                }
                val stageMinH = maxHeight
                Box(
                    modifier = if (!isInfiniteBoard) {
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(immersiveScrollState)
                    } else {
                        Modifier.fillMaxSize()
                    }
                ) {
                Column(
                    modifier = if (!isInfiniteBoard) {
                        Modifier.fillMaxWidth()
                    } else {
                        Modifier.fillMaxSize()
                    },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                Box(
                    modifier = when {
                        isInfiniteBoard -> Modifier.fillMaxSize()
                        !isLandscapeImmersive -> Modifier.fillMaxWidth().heightIn(min = stageMinH)
                        else -> Modifier.fillMaxWidth()
                    }
                ) {
                Box(
                    modifier = sheetModifier
                        .onSizeChanged { newSize ->
                            if (newSize.width > 0 && newSize.height > 0) {
                                val oldSize = canvasSize
                                canvasSize = newSize
                                if (oldSize.width > 1 && oldSize.height > 1 && oldSize != newSize &&
                                    (latestPanX != 0f || latestPanY != 0f)
                                ) {
                                    val (nextPx, nextPy) = PageFrameLogic.remapPanForResize(
                                        panX = latestPanX,
                                        panY = latestPanY,
                                        zoom = latestZoom,
                                        oldWidth = oldSize.width.toFloat(),
                                        oldHeight = oldSize.height.toFloat(),
                                        newWidth = newSize.width.toFloat(),
                                        newHeight = newSize.height.toFloat(),
                                        clampBounded = !latestIsInfiniteBoard
                                    )
                                    if (kotlin.math.abs(nextPx - latestPanX) > 0.5f ||
                                        kotlin.math.abs(nextPy - latestPanY) > 0.5f
                                    ) {
                                        onZoomPan(latestZoom, nextPx, nextPy)
                                    }
                                }
                            }
                        }
                        .motionEventSpy { ev ->
                        when (ev.actionMasked) {
                            MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> {
                                if ((0 until ev.pointerCount).any { isStylusToolType(ev.getToolType(it)) }) {
                                    pointerState.stylusHoverActive = true
                                    pointerState.lastStylusActivityMs = ev.eventTime
                                    pointerState.lastPenEventNs = System.nanoTime()
                                    val hoverBtnHeld = (ev.buttonState and (MotionEvent.BUTTON_STYLUS_SECONDARY or MotionEvent.BUTTON_STYLUS_PRIMARY)) != 0
                                    if (hoverBtnHeld) {
                                        hoverCoordsRef[0] = ev.x
                                        hoverCoordsRef[1] = ev.y
                                        if (radialMenuState.isOpen) {
                                            radialMenuState.updateDrag(ev.x, ev.y)
                                        } else if (hoverRadialJobRef.get() == null) {
                                            hoverRadialJobRef.set(ioScope.launch {
                                                delay(320L)
                                                radialMenuState.openAt(hoverCoordsRef[0], hoverCoordsRef[1])
                                                Haptics.select(hostView)
                                            })
                                        }
                                    } else {
                                        hoverRadialJobRef.getAndSet(null)?.cancel()
                                        if (radialMenuState.isOpen && pointerState.mode != StudioGestureMode.RADIAL_MENU) {
                                            dispatchRadialMenuSlot(radialMenuState.commitAndClose())
                                        }
                                    }
                                }
                            }
                            MotionEvent.ACTION_HOVER_EXIT -> {
                                pointerState.stylusHoverActive = false
                                pointerState.lastStylusActivityMs = ev.eventTime
                                hoverRadialJobRef.getAndSet(null)?.cancel()
                                if (radialMenuState.isOpen && pointerState.mode != StudioGestureMode.RADIAL_MENU) {
                                    radialMenuState.dismiss()
                                }
                            }
                            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_MOVE -> {
                                if ((0 until ev.pointerCount).any { isStylusToolType(ev.getToolType(it)) }) {
                                    pointerState.stylusTouching = true
                                    pointerState.stylusHoverActive = false
                                    pointerState.lastStylusActivityMs = ev.eventTime
                                    pointerState.lastPenEventNs = System.nanoTime()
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
                        inkLastTouchMs = System.currentTimeMillis()
                        if (inkFocusFrozen) inkFocusFrozen = false
                        val action = event.actionMasked
                        if (action == MotionEvent.ACTION_HOVER_ENTER ||
                            action == MotionEvent.ACTION_HOVER_MOVE ||
                            action == MotionEvent.ACTION_HOVER_EXIT
                        ) {
                            return@pointerInteropFilter false
                        }

                        val cw = latestCanvasSize.width.toFloat().coerceAtLeast(1f)
                        val ch = latestCanvasSize.height.toFloat().coerceAtLeast(1f)
                        val isFlagCanceled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            (event.flags and MotionEvent.FLAG_CANCELED) != 0

                        when (action) {
                            MotionEvent.ACTION_CANCEL -> {
                                cancelRadialTimers()
                                if (pointerState.mode == StudioGestureMode.RADIAL_MENU || radialMenuState.isOpen) {
                                    radialMenuState.dismiss()
                                }
                                pointerState.palmRejectedIds.clear()
                                abortActiveCanvasGesture()
                                return@pointerInteropFilter true
                            }
                            MotionEvent.ACTION_DOWN -> {
                                cancelRadialTimers()
                                pointerState.palmRejectedIds.clear()
                                if (radialMenuState.isOpen) {
                                    pointerState.mode = StudioGestureMode.RADIAL_MENU
                                    pointerState.activePointerId = event.getPointerId(0)
                                    radialMenuState.updateDrag(event.getX(0), event.getY(0))
                                    disallowIntercept.invoke(true)
                                    return@pointerInteropFilter true
                                }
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

                                if (isPalmMotionPointer(event, downIdx, applyPenCooldown = true)) {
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
                                    isZoomingOrPanning = true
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
                                val selHitRadius = app.omkar.lockedin.nativeui.ink.SelectionHandleMetrics.normalizedHitRadius(
                                    canvasMinDimPx = minOf(cw, ch),
                                    densityPx = density.density
                                )
                                if (latestLassoIds.isNotEmpty()) {
                                    val curGroupBounds = WhiteboardModel.NormalizedBounds(
                                        lassoLiveLeft,
                                        lassoLiveTop,
                                        lassoLiveRight,
                                        lassoLiveBottom
                                    )
                                    val groupHandle = WhiteboardModel.hitTestSelectionHandle(
                                        startPt, curGroupBounds, hitRadius = selHitRadius, zoomScale = latestZoom
                                    )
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
                                        isSelectionDragging = true
                                        return@pointerInteropFilter true
                                    } else {
                                        // Tap-away outside Lasso box: commit pending transform/color back to cached layer once
                                        commitLassoOverlayToModel(true)
                                        lassoSelectedIds = emptySet()
                                        selectedExtraBlockId = null
                                        showLassoMistakePicker = false
                                        if (latestTool == WhiteboardTool.LASSO) {
                                            pointerState.downPos = Offset(sx, sy)
                                            pointerState.downTimeMs = event.eventTime
                                            // Allow starting a new lasso immediately if dragged
                                        }
                                    }
                                }

                                // 3. Single-item selection handles + reliable empty-canvas deselection
                                val currentSelected = latestStrokes.firstOrNull { it.id == latestSelectedId }
                                val selectedBounds = currentSelected?.let { WhiteboardModel.strokeBounds(it) }
                                val hitHandle = if (currentSelected != null && selectedBounds != null) {
                                    WhiteboardModel.hitTestSelectionHandle(
                                        startPt, selectedBounds, hitRadius = selHitRadius, zoomScale = latestZoom
                                    )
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
                                    isSelectionDragging = true
                                    return@pointerInteropFilter true
                                }
                                if (currentSelected != null && selectedBounds != null &&
                                    (startPt.x !in selectedBounds.left..selectedBounds.right ||
                                        startPt.y !in selectedBounds.top..selectedBounds.bottom)
                                ) {
                                    selectedStrokeId = null
                                }
                                if (selectedExtraBlockId != null) {
                                    selectedExtraBlockId = null
                                }

                                // 4. Start Ink / Eraser / Lasso / Laser stroke
                                pointerState.activeRulerEdgeSign = if (edgeHitSign != null &&
                                    latestTool in setOf(WhiteboardTool.PEN, WhiteboardTool.HIGHLIGHTER)
                                ) edgeHitSign else null
                                startInkDrawingFromPointer(event, downIdx)
                                if (pointerState.mode == StudioGestureMode.INK_DRAW && !pointerState.isErasingGesture) {
                                    val anchorX = sx
                                    val anchorY = sy
                                    val anchorPtrId = downId
                                    radialLongPressJobRef.set(ioScope.launch {
                                        delay(450L)
                                        if (pointerState.mode == StudioGestureMode.INK_DRAW &&
                                            pointerState.activePointerId == anchorPtrId &&
                                            pointerState.movedDistancePx < 18f
                                        ) {
                                            abortActiveCanvasGesture()
                                            drawFrontBufferStroke()
                                            pointerState.mode = StudioGestureMode.RADIAL_MENU
                                            pointerState.activePointerId = anchorPtrId
                                            radialMenuState.openAt(anchorX, anchorY)
                                            Haptics.select(hostView)
                                        }
                                    })
                                }
                                return@pointerInteropFilter true
                            }

                            MotionEvent.ACTION_POINTER_DOWN -> {
                                cancelRadialTimers()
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
                                    StudioGestureMode.RADIAL_MENU -> {
                                        val pIdx = event.findPointerIndex(pointerState.activePointerId)
                                        if (pIdx >= 0) {
                                            radialMenuState.updateDrag(event.getX(pIdx), event.getY(pIdx))
                                        }
                                    }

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
                                            val scrollConsumedY = if (latestIsLandscapeImmersive && nextZoom <= 1.01f && kotlin.math.abs(panDelta.y) > 0f) {
                                                immersiveScrollState.dispatchRawDelta(-panDelta.y)
                                            } else 0f
                                            val (rawPanX, computedPanY) = PageFrameLogic.computePinchTransform(
                                                prevCentroidX = pointerState.multiPrevCentroid.x,
                                                prevCentroidY = pointerState.multiPrevCentroid.y,
                                                curCentroidX = curCentroid.x,
                                                curCentroidY = curCentroid.y,
                                                curZoom = latestZoom,
                                                nextZoom = nextZoom,
                                                panX = latestPanX,
                                                panY = latestPanY,
                                                pageWidth = cw,
                                                pageHeight = ch
                                            )
                                            val rawPanY = if (latestIsLandscapeImmersive && nextZoom <= 1.01f && scrollConsumedY != 0f) {
                                                0f
                                            } else {
                                                computedPanY
                                            }
                                            val (boundedX, boundedY) = if (latestIsInfiniteBoard) {
                                                rawPanX to rawPanY
                                            } else {
                                                PageFrameLogic.applyRubberBandPan(rawPanX, rawPanY, nextZoom, cw, ch)
                                            }
                                            panSettleJob?.cancel()
                                            onZoomPan(nextZoom, boundedX, boundedY)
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
                                                val scrollConsumedY = if (latestIsLandscapeImmersive && latestZoom <= 1.01f && dy != 0f) {
                                                    immersiveScrollState.dispatchRawDelta(-dy)
                                                } else 0f
                                                val effDy = if (scrollConsumedY != 0f) 0f else dy
                                                val (boundedX, boundedY) = if (latestIsInfiniteBoard) {
                                                    (latestPanX + dx) to (latestPanY + effDy)
                                                } else {
                                                    PageFrameLogic.applyRubberBandPan(latestPanX + dx, latestPanY + effDy, latestZoom, cw, ch)
                                                }
                                                panSettleJob?.cancel()
                                                onZoomPan(latestZoom, boundedX, boundedY)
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
                                            if (pointerState.movedDistancePx >= 18f) {
                                                radialLongPressJobRef.getAndSet(null)?.cancel()
                                            }
                                            if (!isFrontBufferInUse() || latencyDebugEnabled) {
                                                liveStrokeTick++
                                            }
                                            // R2 Step 1 fix: draw front-buffer synchronously in the
                                            // input handler (effect-based redraw landed a frame late).
                                            drawFrontBufferStroke()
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
                                        cancelRadialTimers()
                                        if (pointerState.mode == StudioGestureMode.RADIAL_MENU) radialMenuState.dismiss()
                                        abortActiveCanvasGesture()
                                    } else {
                                        cancelRadialTimers()
                                        when (pointerState.mode) {
                                            StudioGestureMode.RADIAL_MENU -> {
                                                dispatchRadialMenuSlot(radialMenuState.commitAndClose())
                                            }
                                            StudioGestureMode.INK_DRAW -> {
                                                isCanvasDrawing = false
                                                finishInkDrawingGesture(event)
                                            }
                                            StudioGestureMode.LASSO_GROUP_DRAG -> {
                                                commitLassoOverlayToModel(true)
                                                isSelectionDragging = false
                                            }
                                            StudioGestureMode.SINGLE_ITEM_DRAG -> {
                                                pointerState.singleWorking?.let(onUpdateStroke)
                                                activeSingleDragId = null
                                                activeHandlePreview = null
                                                isSelectionDragging = false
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
                                cancelRadialTimers()
                                pointerState.palmRejectedIds.clear()
                                disallowIntercept.invoke(false)
                                isCanvasDrawing = false
                                if (isFlagCanceled) {
                                    if (pointerState.mode == StudioGestureMode.RADIAL_MENU) radialMenuState.dismiss()
                                    abortActiveCanvasGesture()
                                    return@pointerInteropFilter true
                                }
                                when (pointerState.mode) {
                                    StudioGestureMode.RADIAL_MENU -> {
                                        dispatchRadialMenuSlot(radialMenuState.commitAndClose())
                                    }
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
                                        if (!latestIsInfiniteBoard) {
                                            val (targetX, targetY) = PageFrameLogic.clampPan(latestPanX, latestPanY, latestZoom, cw, ch)
                                            if (kotlin.math.abs(targetX - latestPanX) > 0.5f || kotlin.math.abs(targetY - latestPanY) > 0.5f) {
                                                val startX = latestPanX
                                                val startY = latestPanY
                                                val settleZoom = latestZoom
                                                panSettleJob?.cancel()
                                                panSettleJob = ioScope.launch {
                                                    androidx.compose.animation.core.animate(
                                                        initialValue = 0f,
                                                        targetValue = 1f,
                                                        animationSpec = Motion.settleSpring()
                                                    ) { t, _ ->
                                                        onZoomPan(
                                                            settleZoom,
                                                            startX + (targetX - startX) * t,
                                                            startY + (targetY - startY) * t
                                                        )
                                                    }
                                                    haptics.settle()
                                                }
                                            }
                                        }
                                    }
                                    StudioGestureMode.HANDS_PAN -> {
                                        if (!latestIsInfiniteBoard) {
                                            val (targetX, targetY) = PageFrameLogic.clampPan(latestPanX, latestPanY, latestZoom, cw, ch)
                                            if (kotlin.math.abs(targetX - latestPanX) > 0.5f || kotlin.math.abs(targetY - latestPanY) > 0.5f) {
                                                val startX = latestPanX
                                                val startY = latestPanY
                                                val settleZoom = latestZoom
                                                panSettleJob?.cancel()
                                                panSettleJob = ioScope.launch {
                                                    androidx.compose.animation.core.animate(
                                                        initialValue = 0f,
                                                        targetValue = 1f,
                                                        animationSpec = Motion.settleSpring()
                                                    ) { t, _ ->
                                                        onZoomPan(
                                                            settleZoom,
                                                            startX + (targetX - startX) * t,
                                                            startY + (targetY - startY) * t
                                                        )
                                                    }
                                                    haptics.settle()
                                                }
                                            }
                                        }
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
                                            if (!isFrontBufferInUse() || latencyDebugEnabled) {
                                                liveStrokeTick++
                                            }
                                        }
                                        finishInkDrawingGesture(event)
                                        drawFrontBufferStroke()
                                    }
                                    else -> Unit
                                }
                                pointerState.activePointerId = -1
                                pointerState.activePointerIsStylus = false
                                pointerState.isErasingGesture = false
                                pointerState.activeRulerEdgeSign = null
                                pointerState.mode = StudioGestureMode.NONE
                                isSelectionDragging = false
                                isZoomingOrPanning = false
                                return@pointerInteropFilter true
                            }

                            else -> return@pointerInteropFilter false
                        }
                    }
            ) {
                // Layer 0: Static tiled paper-grain texture BEHIND ink canvas (never on canvas modifier chain).
                if (!isInfiniteBoard && isLightPaper && !(isLandscapeImmersive && !showPageBoundary)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .paperTexture()
                    )
                }

                // Layer 1a: Legacy grid background cached via drawWithCache (suppressed when an InkRenderer PageTemplate is active)
                if (localPageTemplate == PageTemplate.BLANK) {
                    Spacer(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithCache {
                                onDrawBehind {
                                    withTransform({
                                        translate(left = wbState.panOffsetX, top = wbState.panOffsetY)
                                        scale(scaleX = wbState.zoomScale, scaleY = wbState.zoomScale, pivot = Offset(size.width * 0.5f, size.height * 0.5f))
                                    }) {
                                        drawNotebookGrid(
                                            gridMode = wbState.gridMode,
                                            paperColor = paperBgColor,
                                            zoomScale = wbState.zoomScale,
                                            minZoom = minZoom,
                                            maxZoom = maxZoom,
                                            panOffsetX = wbState.panOffsetX,
                                            panOffsetY = wbState.panOffsetY,
                                            singlePageBounds = !isInfiniteBoard
                                        )
                                    }
                                }
                            }
                    )
                }

                // v3.6.4 G1: Spatial Memory Ghost Overlay beneath active ink (alpha blending in drawWithCache, zero blur).
                LaunchedEffect(ghostController, wbState.zoomScale, wbState.panOffsetX, wbState.panOffsetY, canvasSize, uiState.activeDeck?.id) {
                    val ctrl = ghostController ?: return@LaunchedEffect
                    val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                    val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                    val excludePage = uiState.activeDeck?.activePage?.pageId?.hashCode()?.toLong() ?: -1L
                    ctrl.onViewportChanged(
                        GhostOverlayRenderMath.viewportToNormalizedQuery(
                            panX = wbState.panOffsetX,
                            panY = wbState.panOffsetY,
                            zoomScale = wbState.zoomScale,
                            viewportWidth = w,
                            viewportHeight = h,
                            excludePageId = excludePage
                        )
                    )
                }
                if (ghostOverlayEnabled && ghostOverlayClusters.isNotEmpty()) {
                    GhostOverlayLayer(
                        clusters = ghostOverlayClusters,
                        zoomScale = wbState.zoomScale,
                        panOffsetX = wbState.panOffsetX,
                        panOffsetY = wbState.panOffsetY,
                        isLightPaper = isLightPaper,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Layer 1b: v3.6.9 G2 / v3.6.19 G3 — Decoupled 4-layer InkCanvasSurface enforced as default.
                // Legacy InkRenderer is strictly gated behind BuildConfig.DEBUG and never runs in release builds.
                PendingHandoffCleanupEffect(
                    pendingHandoffStrokes = pendingHandoffStrokes,
                    lastBakedStrokeIdsRef = lastBakedStrokeIdsRef,
                    lastBakedCountRef = lastBakedCountRef
                )
                if (USE_INK_CANVAS_SURFACE_V2) {
                    val inkViewportState = remember {
                        app.omkar.lockedin.nativeui.ink.InkViewportState(
                            initialPanX = wbState.panOffsetX,
                            initialPanY = wbState.panOffsetY,
                            initialScale = wbState.zoomScale
                        )
                    }
                    LaunchedEffect(wbState.panOffsetX, wbState.panOffsetY, wbState.zoomScale) {
                        inkViewportState.updateTransform(
                            panX = wbState.panOffsetX,
                            panY = wbState.panOffsetY,
                            scale = wbState.zoomScale
                        )
                    }
                    val liveStrokeIds = remember(wbState.personalStrokes, lassoSelectedIds, activeSingleDragId) {
                        wbState.personalStrokes
                            .filter { it.shape == "freehand" && !it.isTape && it.id !in lassoSelectedIds && it.id != activeSingleDragId }
                            .map { it.id }
                    }
                    InkCanvasSurface(
                        strokes = inkRendererStrokes,
                        strokeColor = Color(wbState.selectedColorArgb),
                        baseWidthDp = wbState.strokeThickness,
                        onStrokeComplete = { completed ->
                            val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                            val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                            val normPts = InkStrokeAdapter.toNormalizedPoints(completed.points, w, h)
                            val inkPts = InkStrokeAdapter.toInkPoints(completed.points, w, h)
                            onCommitStrokeWithWidths(normPts, emptyList(), inkPts)
                        },
                        handleInput = false,
                        drawBackgroundGrid = false,
                        viewportState = inkViewportState,
                        strokeIds = liveStrokeIds,
                        onBakedStateChanged = { bakedIds, bakedCount, _ ->
                            lastBakedStrokeIdsRef.set(bakedIds)
                            lastBakedCountRef.set(bakedCount)
                            if (pendingHandoffStrokes.isNotEmpty()) {
                                pendingHandoffStrokes.removeAll { entry ->
                                    !app.omkar.lockedin.nativeui.ink.PendingStrokeHandoff.shouldKeep(entry, bakedIds, bakedCount)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (app.omkar.lockedin.BuildConfig.DEBUG) {
                    InkRenderer(
                        strokes = inkRendererStrokes,
                        penStyle = inkEnginePenStyle,
                        onStrokeComplete = { completed ->
                            // v3.5.5 G1: Eager pen-up ShapeSnapper removed — strokes always commit as ink.
                            // Manual "Snap Shape" remains available in selection/overflow menu.
                            val w = canvasSize.width.toFloat().coerceAtLeast(1f)
                            val h = canvasSize.height.toFloat().coerceAtLeast(1f)
                            val normPts = InkStrokeAdapter.toNormalizedPoints(completed.points, w, h)
                            val inkPts = InkStrokeAdapter.toInkPoints(completed.points, w, h)
                            onCommitStrokeWithWidths(normPts, emptyList(), inkPts)
                            val lastPt = normPts.lastOrNull()
                            if (lastPt != null && latestPrefs.autoSolveMathEnabled) {
                                MathSolver.solveIfEquationAsync(completed.points, w, h) { answer ->
                                    if (answer != null) {
                                        inkMathAnswer = answer to lastPt
                                    }
                                }
                            }
                        },
                        handleInput = false,
                        zoomScale = wbState.zoomScale,
                        panOffsetX = wbState.panOffsetX,
                        panOffsetY = wbState.panOffsetY,
                        pageTemplate = localPageTemplate,
                        templateLineColor = if (isLightPaper) LockedInColors.Slate8002 else Color.White,
                        zoomInProgress = isZoomingOrPanning,
                        infiniteMode = isInfiniteBoard,
                        pendingStrokesProvider = { pendingHandoffStrokes },
                        onBakedStateChanged = { bakedIds, bakedCount, _ ->
                            lastBakedStrokeIdsRef.set(bakedIds)
                            lastBakedCountRef.set(bakedCount)
                            if (pendingHandoffStrokes.isNotEmpty()) {
                                pendingHandoffStrokes.removeAll { entry ->
                                    !app.omkar.lockedin.nativeui.ink.PendingStrokeHandoff.shouldKeep(entry, bakedIds, bakedCount)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Layer 1c: Non-freehand items (shapes, text, photo, tape, cloze) + cross-fade & G4 snap overlays
                val activeSnapOverlay = shapeSnapOverlay
                if (specialRenderStrokes.isNotEmpty() || activeSnapOverlay != null || (activeCrossFade != null && crossFadeFraction < 0.99f)) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        withTransform({
                            translate(left = wbState.panOffsetX, top = wbState.panOffsetY)
                            scale(scaleX = wbState.zoomScale, scaleY = wbState.zoomScale, pivot = Offset(w * 0.5f, h * 0.5f))
                        }) {
                            for (stroke in specialRenderStrokes) {
                                if (activeSnapOverlay != null && stroke.id == activeSnapOverlay.convertedShape.id) continue
                                val base = if (stroke.isEraser) paperBgColor else Color(WhiteboardModel.calibrateInkColorForPaper(stroke.colorArgb, isLightPaper))
                                val fadeInMult = if (activeCrossFade?.createdTextId == stroke.id) crossFadeFraction else 1f
                                val inkAlpha = if (kotlin.math.abs(stroke.alpha - 0.35f) < 0.001f) 0.42f else stroke.alpha
                                val color = base.copy(alpha = (inkAlpha.coerceIn(0.1f, 1f) * fadeInMult).coerceIn(0.02f, 1f))
                                renderStudioStroke(
                                    strokeId = stroke.id, pts = stroke.points, color = color,
                                    width = stroke.thickness, shape = stroke.shape, isDashed = stroke.isDashed,
                                    text = stroke.text, imageUri = stroke.imageUri, pointWidths = stroke.pointWidths,
                                    penStyleId = stroke.penStyle, w = w, h = h, textMeasurer = textMeasurer,
                                    textPaint = textPaint, reusablePath = reusablePath, densityScale = density.density,
                                    photoBitmaps = photoBitmaps, revealedItemIds = revealSnapshot,
                                    recallViewEnabled = recallViewEnabled
                                )
                            }
                            if (activeSnapOverlay != null) {
                                val pivot = Offset(activeSnapOverlay.pivotXNorm * w, activeSnapOverlay.pivotYNorm * h)
                                val mAlpha = snapMessyAlpha.value.coerceIn(0f, 1f)
                                if (mAlpha > 0.01f) {
                                    val messy = activeSnapOverlay.messyStroke
                                    val mBase = Color(WhiteboardModel.calibrateInkColorForPaper(messy.colorArgb, isLightPaper))
                                    val mColor = mBase.copy(alpha = (messy.alpha * mAlpha).coerceIn(0f, 1f))
                                    withTransform({ scale(snapMessyScale.value, snapMessyScale.value, pivot = pivot) }) {
                                        renderStudioStroke(
                                            strokeId = messy.id, pts = messy.points, color = mColor,
                                            width = messy.thickness, shape = messy.shape, isDashed = messy.isDashed,
                                            text = messy.text, imageUri = messy.imageUri, pointWidths = messy.pointWidths,
                                            penStyleId = messy.penStyle, w = w, h = h, textMeasurer = textMeasurer,
                                            textPaint = textPaint, reusablePath = reusablePath, densityScale = density.density,
                                            photoBitmaps = photoBitmaps, revealedItemIds = revealSnapshot,
                                            recallViewEnabled = recallViewEnabled
                                        )
                                    }
                                }
                                val sAlpha = snapShapeAlpha.value.coerceIn(0f, 1f)
                                if (sAlpha > 0.01f) {
                                    val snapped = activeSnapOverlay.convertedShape
                                    val sBase = Color(WhiteboardModel.calibrateInkColorForPaper(snapped.colorArgb, isLightPaper))
                                    val sColor = sBase.copy(alpha = (snapped.alpha * sAlpha).coerceIn(0f, 1f))
                                    withTransform({ scale(snapShapeScale.value, snapShapeScale.value, pivot = pivot) }) {
                                        renderStudioStroke(
                                            strokeId = snapped.id, pts = snapped.points, color = sColor,
                                            width = snapped.thickness, shape = snapped.shape, isDashed = snapped.isDashed,
                                            text = snapped.text, imageUri = snapped.imageUri, pointWidths = snapped.pointWidths,
                                            penStyleId = snapped.penStyle, w = w, h = h, textMeasurer = textMeasurer,
                                            textPaint = textPaint, reusablePath = reusablePath, densityScale = density.density,
                                            photoBitmaps = photoBitmaps, revealedItemIds = revealSnapshot,
                                            recallViewEnabled = recallViewEnabled
                                        )
                                    }
                                }
                            }
                            if (activeCrossFade != null && crossFadeFraction < 0.99f) {
                                val fadeOutAlpha = (1f - crossFadeFraction).coerceIn(0f, 1f)
                                for (ghost in activeCrossFade.fadedOutStrokes) {
                                    renderStudioStroke(
                                        strokeId = ghost.id, pts = ghost.points,
                                        color = Color(ghost.colorArgb).copy(alpha = (ghost.alpha * fadeOutAlpha).coerceIn(0f, 1f)),
                                        width = ghost.thickness, shape = ghost.shape, isDashed = ghost.isDashed,
                                        text = ghost.text, imageUri = ghost.imageUri, pointWidths = ghost.pointWidths,
                                        penStyleId = ghost.penStyle, w = w, h = h, textMeasurer = textMeasurer,
                                        textPaint = textPaint, reusablePath = reusablePath, densityScale = density.density,
                                        photoBitmaps = photoBitmaps, revealedItemIds = revealSnapshot,
                                        recallViewEnabled = recallViewEnabled
                                    )
                                }
                            }
                        }
                    }
                }

                // Layer 1d: v3.6.9 G4 — Dedicated Tape drag handle for effortless rigid repositioning.
                val activeTapeForHandle = remember(wbState.personalStrokes, selectedStrokeId, wbState.tool) {
                    val selectedTape = wbState.personalStrokes.firstOrNull {
                        it.id == selectedStrokeId && (it.isTape || it.shape == "tape")
                    }
                    selectedTape ?: if (wbState.tool == WhiteboardTool.TAPE) {
                        wbState.personalStrokes.lastOrNull { it.isTape || it.shape == "tape" }
                    } else null
                }
                if (activeTapeForHandle != null && canvasSize.width > 0 && canvasSize.height > 0) {
                    TapeDragHandleOverlay(
                        tapeStroke = activeTapeForHandle,
                        canvasSize = canvasSize,
                        zoomScale = wbState.zoomScale,
                        panOffsetX = wbState.panOffsetX,
                        panOffsetY = wbState.panOffsetY,
                        isRevealed = revealedItemIds[activeTapeForHandle.id] == true,
                        onMoveTape = { id, dxNorm, dyNorm ->
                            attachedVm?.moveTapeStroke(id, dxNorm, dyNorm)
                        },
                        onToggleReveal = { id ->
                            revealedItemIds[id] = !(revealedItemIds[id] ?: false)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Layer 2a: v3.5.36 G1 — Isolated wet active-ink overlay leaf composable.
                // Reads liveStrokeTick and front-buffer state ONLY inside its draw phase.
                WetInkOverlayCanvas(
                    readTick = { liveStrokeTick },
                    isFrontBufferActive = { isFrontBufferInUse() },
                    livePointsBuffer = livePointsBuffer,
                    liveWidthsBuffer = liveWidthsBuffer,
                    panOffsetX = wbState.panOffsetX,
                    panOffsetY = wbState.panOffsetY,
                    zoomScale = wbState.zoomScale,
                    tool = wbState.tool,
                    barrelLasso = pointerState.barrelLasso,
                    selectionMode = selectionMode,
                    paperBgColor = paperBgColor,
                    primaryColor = palette.primary,
                    primaryBrightColor = palette.primaryBright,
                    selectedColorArgb = wbState.selectedColorArgb,
                    strokeThickness = wbState.strokeThickness,
                    penStyleId = wbState.penStyle.id,
                    isInfiniteBoard = latestIsInfiniteBoard,
                    predictionEnabled = app.omkar.lockedin.nativeui.ink.InkPowerPolicy.isPredictionEnabled(
                        true,
                        latestReducedMotionForInk,
                        batteryThrottled
                    ),
                    nativePath = liveNativePath,
                    nativePaint = liveNativePaint,
                    haloPaint = liveHaloPaint,
                    lassoDashEffect = liveLassoDashEffect,
                    strokeDashEffect = liveStrokeDashEffect,
                    modifier = Modifier.fillMaxSize()
                )

                // Layer 2b: Live Lasso transform matrix, handles, viewfinder, lasers, ruler
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    @Suppress("UNUSED_VARIABLE")
                    val activeLassoTick = lassoOverlayTick

                    withTransform({
                        translate(left = wbState.panOffsetX, top = wbState.panOffsetY)
                        scale(scaleX = wbState.zoomScale, scaleY = wbState.zoomScale, pivot = Offset(w * 0.5f, h * 0.5f))
                    }) {
                        // R2 Step 4: grid moved to Layer 1 (see below) so it is not
                        // redrawn on every live-ink tick in this overlay.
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

                        // Unified Lasso Group Bounding Box OR Single-Item Bounding Box
                        // (Handles shrunk to 10–12dp visual dots & hidden during active drag/resize)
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
                            if (app.omkar.lockedin.nativeui.ink.SelectionHandleMetrics.shouldShowHandles(
                                    hasSelection = true,
                                    isDragging = isSelectionDragging
                                )
                            ) {
                                val handleRadius = app.omkar.lockedin.nativeui.ink.SelectionHandleMetrics.visualRadiusPx(
                                    densityPx = density.density,
                                    zoomScale = wbState.zoomScale
                                )
                                val handleInk = if (paperBgColor.luminance() > 0.5f) LockedInColors.Blue950 else Color.White
                                val corners = listOf(
                                    Offset(bx, by),
                                    Offset(bx + bw, by),
                                    Offset(bx, by + bh),
                                    Offset(bx + bw, by + bh)
                                )
                                corners.forEach { pt ->
                                    drawCircle(handleInk, radius = handleRadius, center = pt)
                                    drawCircle(palette.primaryBright, radius = handleRadius, center = pt, style = Stroke(1.8f))
                                }
                                val centerPt = Offset(bx + bw * 0.5f, by + bh * 0.5f)
                                drawCircle(palette.secondary.copy(alpha = 0.25f), radius = handleRadius * 1.3f, center = centerPt)
                                drawCircle(palette.secondary, radius = handleRadius * 0.8f, center = centerPt)
                            }
                        }

                        // v3.5.4 G2.3d: Temporary highlight halos for source strokes linked to a TextBlock Ink badge
                        if (highlightedSourceStrokeIds.isNotEmpty()) {
                            wbState.personalStrokes.forEach { st ->
                                if (st.id in highlightedSourceStrokeIds) {
                                    val sb = WhiteboardModel.strokeBounds(st) ?: return@forEach
                                    val hx = sb.left * w
                                    val hy = sb.top * h
                                    val hw = ((sb.right - sb.left) * w).coerceAtLeast(14f)
                                    val hh = ((sb.bottom - sb.top) * h).coerceAtLeast(14f)
                                    drawRect(
                                        color = AmberStreak.copy(alpha = 0.22f),
                                        topLeft = Offset(hx - 4f, hy - 4f),
                                        size = Size(hw + 8f, hh + 8f)
                                    )
                                    drawRect(
                                        color = AmberStreak,
                                        topLeft = Offset(hx - 4f, hy - 4f),
                                        size = Size(hw + 8f, hh + 8f),
                                        style = Stroke(width = 2.8f / wbState.zoomScale.coerceIn(0.5f, 4f))
                                    )
                                }
                            }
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

                        for (pulse in laserPulses) {
                            val ageAlpha = app.omkar.lockedin.nativeui.ink.LaserFadeEngine.computeAlpha(pulse.createdAtMs, laserFrameNowMs)
                            if (ageAlpha > 0.01f) {
                                drawCircle(Color(pulse.colorArgb).copy(alpha = 0.25f * ageAlpha), 22f, Offset(pulse.x * w, pulse.y * h))
                                drawCircle(Color(pulse.colorArgb).copy(alpha = ageAlpha), 8f, Offset(pulse.x * w, pulse.y * h))
                            }
                        }
                        if (ephemeralLaserTrail.isNotEmpty()) {
                            val now = laserFrameNowMs
                            val nTrail = ephemeralLaserTrail.size
                            for (idx in ephemeralLaserTrail.indices) {
                                val sample = ephemeralLaserTrail[idx]
                                val alpha = app.omkar.lockedin.nativeui.ink.LaserFadeEngine.computeAlpha(sample.createdAtMs, now)
                                if (alpha <= 0.01f) continue
                                val ptColor = if (sample.variant == app.omkar.lockedin.nativeui.ink.LaserVariant.RAINBOW) {
                                    Color(app.omkar.lockedin.nativeui.ink.LaserFadeEngine.rainbowColorArgb(idx.toFloat() / nTrail.coerceAtLeast(1)))
                                } else {
                                    Color(sample.colorArgb)
                                }
                                val curr = Offset(sample.x * w, sample.y * h)
                                if (sample.variant == app.omkar.lockedin.nativeui.ink.LaserVariant.DOT || idx == 0) {
                                    drawCircle(ptColor.copy(alpha = 0.28f * alpha), 18f, curr)
                                    drawCircle(ptColor.copy(alpha = alpha), 6.5f, curr)
                                } else {
                                    val prev = ephemeralLaserTrail[idx - 1]
                                    if (app.omkar.lockedin.nativeui.ink.LaserFadeEngine.isConnectedSegment(prev, sample)) {
                                        drawLine(
                                            color = ptColor.copy(alpha = alpha),
                                            start = Offset(prev.x * w, prev.y * h),
                                            end = curr,
                                            strokeWidth = if (sample.variant == app.omkar.lockedin.nativeui.ink.LaserVariant.RAINBOW) 8f else 5.5f,
                                            cap = StrokeCap.Round
                                        )
                                    }
                                    if (idx == nTrail - 1) {
                                        drawCircle(ptColor.copy(alpha = 0.35f * alpha), 14f, curr)
                                        drawCircle(ptColor.copy(alpha = alpha), 5f, curr)
                                    }
                                }
                            }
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

                // R2 Step 1b: front-buffer SurfaceView for the active freehand stroke.
                // Transparent where not drawing; commits to the Compose canvas on pen-up
                // (the stroke lands in personalStrokes and Layer 1 re-bakes it).
                AndroidView(
                    factory = { ctx ->
                        android.view.SurfaceView(ctx).also { sv ->
                            // CRITICAL: without a transparent format the surface is opaque
                            // and covers the page (paper colour/content hidden).
                            sv.holder.setFormat(android.graphics.PixelFormat.TRANSPARENT)
                            sv.setZOrderOnTop(true)
                            sv.isClickable = false
                            sv.isFocusable = false
                            sv.holder.addCallback(object : android.view.SurfaceHolder.Callback {
                                override fun surfaceCreated(holder: android.view.SurfaceHolder) {
                                    frontBufferHolder.value = holder
                                    drawFrontBufferStroke()
                                }

                                override fun surfaceChanged(
                                    holder: android.view.SurfaceHolder,
                                    format: Int,
                                    width: Int,
                                    height: Int
                                ) {
                                    frontBufferHolder.value = holder
                                    drawFrontBufferStroke()
                                }

                                override fun surfaceDestroyed(holder: android.view.SurfaceHolder) {
                                    if (frontBufferHolder.value == holder) frontBufferHolder.value = null
                                }
                            })
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                // v3.5.6 G3: Subtle empty-page hint when no ink or blocks exist yet.
                if (wbState.personalStrokes.isEmpty() && activePageBlocks.isEmpty()) {
                    Text(
                        text = "Draw, insert, or type to start",
                        style = MaterialTheme.typography.bodyMedium,
                        color = (if (isLightPaper) Color(0xFF1F2937) else palette.textSecondary).copy(alpha = 0.42f),
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                // v3.5.6 G4: ExtraBlocksOverlay placed inside the pageSheet Box so typed/formula
                // blocks clip and translate identically to ink on landscape zoom-out.
                val sheetPageIdForBlocks = uiState.activeDeck?.activePage?.pageId
                if (sheetPageIdForBlocks != null && activePageBlocks.isNotEmpty()) {
                    val blockAuraStates = remember(activePageBlocks, loopSealState.matchedCards) {
                        app.omkar.lockedin.nativeui.ui.notebook.BlockAuraLogic.computeBlockAuraStates(
                            blocks = activePageBlocks,
                            matchedCards = loopSealState.matchedCards,
                            nowMs = System.currentTimeMillis()
                        )
                    }
                    ExtraBlocksOverlay(
                        blocks = activePageBlocks,
                        selectedBlockId = selectedExtraBlockId,
                        blockAuraStates = blockAuraStates,
                        onSelectBlock = { selectedExtraBlockId = it },
                        onUpdateBlock = { updated, recordUndo ->
                            attachedVm?.updateBlock(sheetPageIdForBlocks, updated, recordUndo = recordUndo)
                        },
                        onDeleteBlock = { blockId ->
                            attachedVm?.deleteBlock(sheetPageIdForBlocks, blockId)
                            if (selectedExtraBlockId == blockId) selectedExtraBlockId = null
                        },
                        onEditFormula = { formulaBlock ->
                            editingFormulaBlock = formulaBlock
                        },
                        onOpenCrossLink = { linkBlock ->
                            val route = app.omkar.lockedin.nativeui.ink.ExtraBlock.resolveCrossLinkRoute(linkBlock)
                            val label = app.omkar.lockedin.nativeui.ink.ExtraBlock.resolveCrossLinkLabel(linkBlock)
                            val entityId = app.omkar.lockedin.nativeui.ink.ExtraBlock.resolveCrossLinkEntityId(linkBlock)
                            if (route != null) {
                                onNavigateRoute(route, label, entityId)
                            }
                        },
                        onOpenClozeCard = { textBlock, _ ->
                            onNavigateRoute("study", textBlock.content.take(40), null)
                        },
                        onCreateClozeCard = { textBlock, mask ->
                            val wire = app.omkar.lockedin.nativeui.ink.ClozeMaskLogic.toRevisionDeckClozeWire(textBlock.content, mask)
                            if (wire != null) {
                                val subject = uiState.activeDeck?.folderName?.ifBlank { "Notes" } ?: "Notes"
                                val clozeStroke = SharedStroke(
                                    id = "cloze_${textBlock.id}_${mask.start}_${mask.end}",
                                    colorArgb = 0xFFFFFFFFL,
                                    thickness = 1f,
                                    points = emptyList(),
                                    shape = "cloze",
                                    text = wire
                                )
                                app.omkar.lockedin.nativeui.data.RevisionDeckStore.createFlashcardsFromNotebookElements(
                                    context = context,
                                    subject = subject,
                                    elements = listOf(clozeStroke),
                                    sourceNoteId = uiState.activeDeck?.id,
                                    sourcePageId = uiState.activeDeck?.activePage?.pageId,
                                    sourceBlockId = textBlock.id
                                )
                                pendingLiftOrigin = app.omkar.lockedin.nativeui.ui.notebook.FlashcardLiftLogic.resolveBlockOrigin(textBlock)
                                loopSealRefreshTick++
                            }
                        },
                        onHighlightSourceStrokes = { uuids ->
                            val uuidSet = uuids.map { it.toString() }.toSet()
                            val matched = wbState.personalStrokes
                                .filter { it.id in uuidSet || OiiXBinding.toUUID(it.id) in uuids }
                                .map { it.id }
                                .toSet()
                            if (matched.isNotEmpty()) {
                                highlightedSourceStrokeIds = matched
                            } else {
                                gestureToastText = "Linked to ${uuids.size} ink stroke(s)"
                            }
                        },
                        zoomScale = wbState.zoomScale,
                        panOffsetX = wbState.panOffsetX,
                        panOffsetY = wbState.panOffsetY,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                // v3.5.14 G2–G3: Source stamps aligned beside linked blocks / stroke groups.
                if (loopSealStamps.isNotEmpty()) {
                    SourceStampOverlay(
                        stamps = loopSealStamps,
                        hasFiredSessionPulse = loopSealSessionPulseFired,
                        onSessionPulseFired = { loopSealSessionPulseFired = true },
                        zoomScale = wbState.zoomScale,
                        panOffsetX = wbState.panOffsetX,
                        panOffsetY = wbState.panOffsetY,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } // end inner page sheet Box
            } // end sheet stage wrapper Box
                val curPageNum = (uiState.activeDeck?.safePageIndex ?: 0) + 1
                val totalPageCount = uiState.activeDeck?.pages?.size ?: 1
                if (!isInfiniteBoard && curPageNum >= totalPageCount) {
                    OutlinedButton(
                        onClick = onAddPage,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, palette.primaryBright.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .padding(top = 12.dp, bottom = 72.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add Page",
                            tint = palette.primaryBright,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Add Page",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primaryBright,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } // end Column page stack
            } // end verticalScroll wrapper
            } // end BoxWithConstraints stage wrapper

            // v3.4.1.2 G2-G5 / v3.4.1.3 G1+G3: cross-link picker state and orphan cleanup
            val activePageIdForBlocks = uiState.activeDeck?.activePage?.pageId
            var activeCrossLinkPicker by remember {
                mutableStateOf<app.omkar.lockedin.nativeui.ink.CrossLinkPickerType?>(null)
            }
            var crossLinkOptions by remember {
                mutableStateOf<List<app.omkar.lockedin.nativeui.ink.CrossLinkPickerOption>>(emptyList())
            }
            LaunchedEffect(activeCrossLinkPicker, uiState.activeDeck?.title) {
                val pickerType = activeCrossLinkPicker ?: return@LaunchedEffect
                crossLinkOptions = app.omkar.lockedin.nativeui.ink.loadCrossLinkOptions(
                    context = context,
                    type = pickerType,
                    chapterHint = uiState.activeDeck?.title
                )
            }
            DisposableEffect(activePageIdForBlocks) {
                onDispose {
                    app.omkar.lockedin.nativeui.ink.ImageOrphanCleanup.sweepPendingDeletes(context.filesDir)
                }
            }
            activeCrossLinkPicker?.let { pickerType ->
                app.omkar.lockedin.nativeui.ink.CrossLinkPickerDialog(
                    type = pickerType,
                    options = crossLinkOptions,
                    onPick = { opt ->
                        if (activePageIdForBlocks != null) {
                            val block = app.omkar.lockedin.nativeui.ink.buildCrossLinkBlock(pickerType, opt)
                            attachedVm?.addCrossLinkBlock(activePageIdForBlocks, block)
                            selectedExtraBlockId = block.id
                        }
                        activeCrossLinkPicker = null
                    },
                    onDismiss = { activeCrossLinkPicker = null }
                )
            }

            // v3.5.12 G1: Top-center floating pill row restricted to immersive fullscreen only
            // (removed in landscape where CompactEditorTopBar + UnifiedLandscapeToolRail replace it).
            if (isLandscape || isImmersiveFullscreen) Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp, start = 10.dp, end = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isImmersiveFullscreen) Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.surface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, if (showInkPenPicker) palette.primaryBright else palette.border),
                        modifier = Modifier.hapticClickable { showInkPenPicker = !showInkPenPicker }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Create,
                                contentDescription = stringResource(inkEnginePenStyle.type.labelResId),
                                tint = palette.primaryBright,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(inkEnginePenStyle.type.labelResId),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.surface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, if (showPageTemplateSheet) palette.primaryBright else palette.border),
                        modifier = Modifier.hapticClickable { showPageTemplateSheet = !showPageTemplateSheet }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GridOn,
                                contentDescription = stringResource(R.string.ink_template_picker_title),
                                tint = palette.primaryBright,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(localPageTemplate.labelResId),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.surface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.65f)),
                        modifier = Modifier.hapticClickable { showSenseiModelDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Sensei AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primaryBright,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.surface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, if (showAddBlockSheet) palette.primaryBright else palette.border),
                        modifier = Modifier.hapticClickable { showAddBlockSheet = !showAddBlockSheet }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.block_add_title),
                                tint = palette.primaryBright,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                if (showAddBlockSheet) {
                    val activePageId = uiState.activeDeck?.activePage?.pageId
                    AddExtraBlockSheet(
                        onAddText = {
                            if (activePageId != null) {
                                val created = attachedVm?.addTextBlock(
                                    pageId = activePageId,
                                    colorHex = (palette.textPrimary.value shr 32).toLong()
                                )
                                selectedExtraBlockId = created?.id
                            }
                        },
                        onAddImage = {
                            blockImagePickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onAddFormula = {
                            showNewFormulaDialog = true
                        },
                        onPhotoToText = {
                            showPhotoOcrSourceDialog = true
                        },
                        onLinkCrossLink = { pickerType ->
                            activeCrossLinkPicker = pickerType
                        },
                        onDismiss = { showAddBlockSheet = false }
                    )
                }
                val activeDeckForRelated = uiState.activeDeck
                val relatedNotes = remember(activeDeckForRelated?.id, activeDeckForRelated?.folderName, uiState.decks) {
                    if (activeDeckForRelated == null) emptyList()
                    else app.omkar.lockedin.nativeui.ink.BacklinksLogic.findRelatedNotes(activeDeckForRelated, uiState.decks)
                }
                if (relatedNotes.isNotEmpty()) {
                    app.omkar.lockedin.nativeui.ink.RelatedNotesPanel(
                        relatedNotes = relatedNotes,
                        onOpenNote = { target -> attachedVm?.flushAndOpenNotebookDeck(target) }
                    )
                }
                if (showPhotoOcrSourceDialog) {
                    GlassAlertDialog(
                        onDismissRequest = { showPhotoOcrSourceDialog = false },
                        title = { Text(stringResource(R.string.block_photo_to_text)) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        showPhotoOcrSourceDialog = false
                                        ocrGalleryLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(stringResource(R.string.ocr_pick_gallery))
                                }
                                Button(
                                    onClick = {
                                        showPhotoOcrSourceDialog = false
                                        val hasCam = androidx.core.content.ContextCompat.checkSelfPermission(
                                            blockPickerContext,
                                            Manifest.permission.CAMERA
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasCam) {
                                            launchOcrCamera()
                                        } else {
                                            ocrCameraPermLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(stringResource(R.string.ocr_take_photo))
                                }
                            }
                        },
                        confirmButton = {},
                        dismissButton = {
                            TextButton(onClick = { showPhotoOcrSourceDialog = false }) {
                                Text(stringResource(R.string.nb_cancel))
                            }
                        }
                    )
                }
                ocrPendingPreviewText?.let { recognized ->
                    GlassAlertDialog(
                        onDismissRequest = { ocrPendingPreviewText = null },
                        title = { Text(stringResource(R.string.ocr_preview_title, recognized.length)) },
                        text = {
                            Text(
                                text = recognized.take(320),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        },
                        confirmButton = {
                            Button(onClick = {
                                val pageId = uiState.activeDeck?.activePage?.pageId
                                if (pageId != null) {
                                    val created = attachedVm?.addTextBlock(
                                        pageId = pageId,
                                        x = 0.22f,
                                        y = 0.43f,
                                        content = recognized,
                                        colorHex = (palette.textPrimary.value shr 32).toLong()
                                    )
                                    selectedExtraBlockId = created?.id
                                }
                                ocrPendingPreviewText = null
                            }) {
                                Text(stringResource(R.string.ocr_insert_action))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { ocrPendingPreviewText = null }) {
                                Text(stringResource(R.string.nb_cancel))
                            }
                        }
                    )
                }
                if (ocrInProgress) {
                    Text(
                        text = stringResource(R.string.ocr_recognizing),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                if (showNewFormulaDialog) {
                    val activeDeckForFormula = uiState.activeDeck
                    FormulaEditorDialog(
                        initialSubject = activeDeckForFormula?.folderName.orEmpty(),
                        initialChapter = activeDeckForFormula?.title.orEmpty(),
                        isEditing = false,
                        onSave = { latex, subject, chapter, isOnRevisionSheet ->
                            val pageId = activeDeckForFormula?.activePage?.pageId
                            if (pageId != null) {
                                val created = attachedVm?.addFormulaBlock(
                                    pageId = pageId,
                                    latex = latex,
                                    subject = subject,
                                    chapter = chapter,
                                    isOnRevisionSheet = isOnRevisionSheet
                                )
                                selectedExtraBlockId = created?.id
                            }
                            showNewFormulaDialog = false
                        },
                        onDismiss = { showNewFormulaDialog = false }
                    )
                }
                editingFormulaBlock?.let { existingFormula ->
                    val activePageId = uiState.activeDeck?.activePage?.pageId
                    FormulaEditorDialog(
                        initialLatex = existingFormula.latex,
                        initialSubject = existingFormula.subject.orEmpty(),
                        initialChapter = existingFormula.chapter.orEmpty(),
                        initialOnRevisionSheet = existingFormula.isOnRevisionSheet,
                        isEditing = true,
                        onSave = { latex, subject, chapter, isOnRevisionSheet ->
                            if (activePageId != null) {
                                attachedVm?.updateBlock(
                                    activePageId,
                                    existingFormula.copy(
                                        latex = latex,
                                        displayLatex = ExtraBlock.formatDisplayLatex(latex),
                                        subject = subject,
                                        chapter = chapter,
                                        isOnRevisionSheet = isOnRevisionSheet
                                    ),
                                    recordUndo = true
                                )
                            }
                            editingFormulaBlock = null
                        },
                        onDelete = {
                            if (activePageId != null) {
                                attachedVm?.deleteBlock(activePageId, existingFormula.id)
                                if (selectedExtraBlockId == existingFormula.id) selectedExtraBlockId = null
                            }
                            editingFormulaBlock = null
                        },
                        onDismiss = { editingFormulaBlock = null }
                    )
                }
                if (showPageTemplateSheet) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.ink_template_picker_title),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PageTemplate.entries.forEach { tpl ->
                                    val selected = tpl == localPageTemplate
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (selected) palette.primaryDim else Color.Transparent,
                                        border = BorderStroke(1.dp, if (selected) palette.primaryBright else palette.border),
                                        modifier = Modifier.hapticClickable {
                                            localPageTemplate = tpl
                                            attachedVm?.setCurrentPageTemplate(tpl.name)
                                            showPageTemplateSheet = false
                                        }
                                    ) {
                                        Text(
                                            text = stringResource(tpl.labelResId),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selected) palette.primaryBright else palette.textPrimary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (isImmersiveFullscreen && showInkPenPicker) {
                    InkPenPickerBar(
                        selectedStyle = inkEnginePenStyle,
                        onStyleChange = { nextStyle ->
                            inkEnginePenStyle = nextStyle
                            when (nextStyle.type) {
                                InkEnginePenType.ERASER -> {
                                    attachedVm?.setEraserMode(
                                        if (nextStyle.eraserMode == InkEraserMode.PIXEL) EraserMode.PARTIAL_PIXEL
                                        else EraserMode.WHOLE_STROKE
                                    )
                                    onSelectTool(WhiteboardTool.ERASER)
                                }
                                InkEnginePenType.HIGHLIGHTER -> onSelectTool(WhiteboardTool.HIGHLIGHTER)
                                else -> onSelectTool(WhiteboardTool.PEN)
                            }
                            if (nextStyle.type != InkEnginePenType.ERASER) {
                                onSelectColor(nextStyle.color.toArgb().toLong() and 0xFFFFFFFFL)
                            }
                            attachedVm?.setStrokeThickness(nextStyle.baseWidthDp)
                        }
                    )
                }
                if (conversionToast == null) InkSnapToast(
                    shape = inkSnapToastShape,
                    messageOverride = inkSnapToastMessage,
                    onUndo = {
                        inkSnapToastShape = null
                        inkSnapToastMessage = null
                        handleStudioUndo()
                    },
                    onDismiss = {
                        inkSnapToastShape = null
                        inkSnapToastMessage = null
                    }
                )
            }

            // v3.4.1.1 G1: Floating MathAnswerBox near recognized equation stroke end
            inkMathAnswer?.let { (answer, anchorNorm) ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { inkMathAnswer = null }
                ) {
                    val anchorXPx = (anchorNorm.x * canvasSize.width).toInt().coerceIn(8, (canvasSize.width - 180).coerceAtLeast(8))
                    val anchorYPx = (anchorNorm.y * canvasSize.height).toInt().coerceIn(8, (canvasSize.height - 120).coerceAtLeast(8))
                    MathAnswerBox(
                        answer = answer,
                        onInsert = { value ->
                            onCommitText(anchorNorm.x.coerceIn(0.05f, 0.9f), anchorNorm.y.coerceIn(0.05f, 0.9f), value)
                            inkMathAnswer = null
                        },
                        modifier = Modifier.offset { androidx.compose.ui.unit.IntOffset(anchorXPx, anchorYPx) }
                    )
                }
            }

            // R2 Step 1c: latency debug overlay isolated in its own leaf composable so
            // ProNotebookStudio never reads liveStrokeTick during composition.
            if (latencyDebugEnabled) {
                LatencyDebugOverlay(
                    readTick = { liveStrokeTick },
                    pointerState = pointerState,
                    modifier = Modifier.align(Alignment.TopStart)
                )
            }

            // v3.5.37 G2/G3: Always-mounted pointer-anchored radial menu overlay.
            // Open/drag/close operate purely in placement & draw phases (0 parent/ink recompositions).
            PointerRadialMenuOverlay(
                state = radialMenuState,
                accentColor = palette.primary,
                surfaceColor = palette.surface1,
                onSurfaceColor = palette.textPrimary
            )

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
                        .hapticClickable {
                            onCommitText(suggestion.anchor.x, suggestion.anchor.y, "= ${suggestion.answer}")
                            equationSuggestion = null
                        }
                        .padding(horizontal = Dimens.space3, vertical = Motion.SPACE_4),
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
                        .padding(end = Motion.SPACE_8, bottom = if (isImmersiveFullscreen) 68.dp else 10.dp)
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

            // v3.5.5 G3 — Transient zoom percentage indicator pill (fades after 1.5s)
            ZoomIndicatorPill(
                visible = showZoomPill,
                zoomScale = wbState.zoomScale,
                labelOverride = PageFrameLogic.zoomLabel(wbState.zoomScale, isLandscapeImmersive),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp)
            )

            // G2.2 — Lecture Companion moved out of canvas top to bottom-start capsule (hidden in immersive fullscreen so dock never overlaps)
            val formulaCount = remember(wbState.personalStrokes) {
                wbState.personalStrokes.count { it.text.contains("∑ Formula", ignoreCase = true) || it.shape == "cloze" || it.text.contains("∑") }
            }
            val questionCount = remember(wbState.personalStrokes) {
                wbState.personalStrokes.count { it.text.contains("? Question", ignoreCase = true) }
            }
            val keyIdeaCount = remember(wbState.personalStrokes) {
                wbState.personalStrokes.count { it.text.contains("★ Key Idea", ignoreCase = true) }
            }
            if (!isImmersiveFullscreen && lassoSelectedIds.isEmpty() && conversionToast == null) {
                FloatingStudyCapsuleBar(
                    lectureElapsedSec = lectureElapsedSec,
                    lectureRunning = lectureCaptureRunning,
                    activeCategory = annotationsDrawerCategory,
                    formulaCount = formulaCount,
                    questionCount = questionCount,
                    keyIdeaCount = keyIdeaCount,
                    onToggleLectureTimer = { lectureCaptureRunning = !lectureCaptureRunning },
                    onSelectCategory = { tag ->
                        annotationsDrawerCategory = if (annotationsDrawerCategory == tag) null else tag
                    },
                    onSummarizeNote = handleSummarizeNote,
                    onOpenFlashcards = handleGenerateFlashcards,
                    onToggleActiveRecall = onToggleRecallView,
                    recallViewEnabled = recallViewEnabled,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = Dimens.space2, bottom = Dimens.space2)
                )
            }

            // G2.3a — Conversion feedback toast/capsule for dwell shape & $1 unistroke matches
            ConversionFeedbackChip(
                toast = conversionToast,
                onUndo = {
                    inkSnapToastShape = null
                    inkSnapToastMessage = null
                    handleStudioUndo()
                },
                onOverrideShape = { strokeId, targetShapeKey ->
                    attachedVm?.overrideStrokeShape(strokeId, targetShapeKey)
                    gestureToastText = "Switched to ${targetShapeKey.replace('_', ' ')}"
                },
                onKeepAsInk = {
                    conversionToast?.strokeId?.takeIf { it.isNotBlank() }?.let { sid ->
                        attachedVm?.overrideStrokeShape(sid, "freehand")
                    }
                },
                onDismiss = { conversionToast = null },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = Dimens.space2, start = Dimens.space2, end = Dimens.space2)
            )

            // G2.3b/c — Single selected stroke action capsule (Convert to Shape ▾ / Revert to ink / Color / Link / Duplicate / Delete)
            val singleSelectedStroke = remember(selectedStrokeId, wbState.personalStrokes) {
                selectedStrokeId?.let { id -> wbState.personalStrokes.firstOrNull { it.id == id } }
            }
            if (singleSelectedStroke != null && lassoSelectedIds.isEmpty() && conversionToast == null) {
                SingleStrokeActionCapsule(
                    strokeShape = singleSelectedStroke.shape,
                    paletteColors = paletteColors,
                    currentColorArgb = singleSelectedStroke.colorArgb,
                    onChangeShape = { targetShape ->
                        attachedVm?.overrideStrokeShape(singleSelectedStroke.id, targetShape)
                        gestureToastText = "Converted to ${targetShape.replace('_', ' ')}"
                    },
                    onRevertToInk = {
                        attachedVm?.overrideStrokeShape(singleSelectedStroke.id, "freehand")
                        gestureToastText = "Reverted to ink"
                    },
                    onChangeColor = { argb ->
                        onUpdateStroke(singleSelectedStroke.copy(colorArgb = argb))
                    },
                    onDuplicate = {
                        val clonedIds = attachedVm?.duplicateWhiteboardStrokeGroup(setOf(singleSelectedStroke.id)).orEmpty()
                        if (clonedIds.isNotEmpty()) selectedStrokeId = clonedIds.first()
                    },
                    onLinkFlashcard = {
                        lassoSelectedIds = setOf(singleSelectedStroke.id)
                        showLassoMistakePicker = true
                    },
                    onDelete = {
                        attachedVm?.deleteWhiteboardStrokeGroup(setOf(singleSelectedStroke.id))
                        selectedStrokeId = null
                    },
                    onDone = { selectedStrokeId = null },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 48.dp, start = Dimens.space2, end = Dimens.space2)
                )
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
                    .padding(top = 44.dp, end = Motion.SPACE_4, bottom = Motion.SPACE_4)
            ) {
                val activeCat = annotationsDrawerCategory ?: "Formula"
                val activeGlyph = when (activeCat) {
                    "Question" -> "?"
                    "Key Idea" -> "★"
                    else -> "∑"
                }
                val taggedItems = remember(wbState.personalStrokes, activeCat, activeGlyph) {
                    wbState.personalStrokes.filter { s ->
                        s.text.isNotBlank() && (
                            s.text.contains("$activeGlyph $activeCat", ignoreCase = true) ||
                                (activeCat == "Formula" && (s.shape == "cloze" || s.text.contains("\\") || s.text.contains("="))) ||
                                (activeCat == "Question" && s.text.contains("?")) ||
                                (activeCat == "Key Idea" && (s.shape == "mindmap_hub" || s.shape == "mindmap_branch" || s.text.contains("★")))
                            )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(Dimens.radiusMd))
                        .background(palette.surface.copy(alpha = 0.97f))
                        .border(1.2.dp, LocalLockedInPalette.current.primaryBright.copy(alpha = 0.55f), RoundedCornerShape(Dimens.radiusMd))
                        .padding(Motion.SPACE_8),
                    verticalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space1)) {
                            listOf("Formula" to "∑", "Question" to "?", "Key Idea" to "★").forEach { (cat, glyph) ->
                                val selected = activeCat == cat
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (selected) LocalLockedInPalette.current.primary else SlateElevated)
                                        .hapticClickable { annotationsDrawerCategory = cat }
                                        .padding(horizontal = Dimens.space2, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "$glyph $cat",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) TextPrimary else palette.textSecondary,
                                        fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        IconButton(onClick = { annotationsDrawerCategory = null }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close Drawer", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(LocalLockedInPalette.current.primaryDim.copy(alpha = 0.65f))
                                .border(1.dp, LocalLockedInPalette.current.primaryBright.copy(alpha = 0.5f), RoundedCornerShape(Dimens.radiusSm))
                                .hapticClickable {
                                    val lecMin = lectureElapsedSec / 60
                                    val lecSec = lectureElapsedSec % 60
                                    pendingTextInput = "[%02d:%02d] %s %s: ".format(lecMin, lecSec, activeGlyph, activeCat)
                                    pendingTextNorm = NormalizedPoint(0.10f, (0.18f + (wbState.personalStrokes.count { it.shape == "text" } % 6) * 0.11f).coerceAtMost(0.86f))
                                    showTextDialog = true
                                }
                                .padding(vertical = Motion.SPACE_8),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(stringResource(R.string.nb_add_category, activeCat), style = MaterialTheme.typography.labelSmall, color = LocalLockedInPalette.current.primaryBright, fontWeight = FontWeight.Bold)
                        }
                        if (taggedItems.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(Dimens.radiusSm))
                                    .background(AmberDim.copy(alpha = 0.5f))
                                    .border(1.dp, AmberStreak.copy(alpha = 0.5f), RoundedCornerShape(Dimens.radiusSm))
                                    .hapticClickable {
                                        val deckBuilt = RevisionDeckStore.createFlashcardsFromNotebookElements(
                                            context = context,
                                            subject = uiState.selectedFolder,
                                            elements = taggedItems,
                                            sourceNoteId = uiState.activeDeck?.id,
                                            sourcePageId = uiState.activeDeck?.activePage?.pageId
                                        )
                                        loopSealRefreshTick++
                                        onLaunchFlashcards(deckBuilt)
                                    }
                                    .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_8),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(stringResource(R.string.nb_flashcards), style = MaterialTheme.typography.labelSmall, color = AmberStreak, fontWeight = FontWeight.Bold)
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
                            verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
                        ) {
                            items(
                                items = taggedItems,
                                key = { it.id },
                                contentType = { "tagged_item" }
                            ) { item ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(Dimens.radiusSm))
                                        .background(palette.elevated)
                                        .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                                        .hapticClickable {
                                            selectedStrokeId = item.id
                                            annotationsDrawerCategory = null
                                        }
                                        .padding(Dimens.space2),
                                    verticalArrangement = Arrangement.spacedBy(Dimens.space1)
                                ) {
                                    Text(
                                        text = item.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                                        Text(
                                            text = "Pin to Strip",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LocalLockedInPalette.current.primaryBright,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.hapticClickable {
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
                                            modifier = Modifier.hapticClickable {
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
                    .padding(Dimens.space2)
            ) {
                selectedPhotoStroke?.let { photo ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.surface.copy(alpha = 0.94f))
                            .border(1.dp, EmeraldFocus.copy(alpha = 0.7f), RoundedCornerShape(50))
                            .hapticClickable { attachedVm?.recognizeDppImageOcr(photo.imageUri) }
                            .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4)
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
                    .padding(Motion.SPACE_8)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.surface.copy(alpha = 0.96f))
                        .border(1.2.dp, palette.primaryBright.copy(alpha = 0.75f), RoundedCornerShape(50))
                        .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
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
                        modifier = Modifier.hapticClickable {
                            onUpdateZoomViewfinder(WhiteboardModel.advanceZoomViewfinderNextLine(zoomViewfinder, unrestricted = isInfiniteBoard))
                        }
                    )
                    Text(
                        text = "Expand ▴",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldFocus,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.hapticClickable { attachedVm?.toggleZoomWindowMinimized() }
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Zoom Window",
                        tint = palette.textSecondary,
                        modifier = Modifier
                            .size(15.dp)
                            .hapticClickable { onToggleZoomWindow() }
                    )
                }
            }

            // v3.5.14 G0.5 rec 1 / G1: Loop Seal bottom-right of canvasComposable, hidden when
            // minimap or minimized floating zoom window pill occupies Alignment.BottomEnd.
            val zoomPillVisible = showTabletOnlyTools && zoomWindowEnabled && zoomWindowMinimized
            val showLoopSeal = uiState.activeDeck != null && !showMinimapOverlay && !zoomPillVisible
            if (showLoopSeal && loopSealExpanded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(13f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { loopSealExpanded = false }
                )
            }
            if (showLoopSeal) {
                var loopSealTargeted by remember { mutableStateOf(false) }
                var flashcardLiftVisible by remember { mutableStateOf(false) }
                var previousCreatedCount by remember(loopSealDeckId, loopSealPageId) { mutableStateOf<Int?>(null) }
                val liftHaptics = rememberLockedInHaptics()
                LaunchedEffect(loopSealState.createdCount, loopSealRefreshTick) {
                    val current = loopSealState.createdCount
                    if (app.omkar.lockedin.nativeui.ui.notebook.FlashcardLiftLogic.shouldTriggerLift(
                            previousCreatedCount = previousCreatedCount,
                            currentCreatedCount = current,
                            refreshTick = loopSealRefreshTick
                        )
                    ) {
                        flashcardLiftVisible = true
                    }
                    previousCreatedCount = current
                }
                FlashcardLiftOverlay(
                    visible = flashcardLiftVisible,
                    startXFraction = pendingLiftOrigin.first,
                    startYFraction = pendingLiftOrigin.second,
                    onTargetApproach = { loopSealTargeted = true },
                    onArrived = {
                        flashcardLiftVisible = false
                        loopSealTargeted = false
                        pendingLiftOrigin =
                            app.omkar.lockedin.nativeui.ui.notebook.FlashcardLiftLogic.DEFAULT_START_X_FRACTION to
                                app.omkar.lockedin.nativeui.ui.notebook.FlashcardLiftLogic.DEFAULT_START_Y_FRACTION
                        runCatching { liftHaptics.snap() }
                    },
                    modifier = Modifier.fillMaxSize().zIndex(15f)
                )
                LoopSeal(
                    state = loopSealState,
                    expanded = loopSealExpanded,
                    onExpandedChange = { loopSealExpanded = it },
                    onReviewNow = onLaunchFlashcards,
                    isTargeted = loopSealTargeted,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 16.dp, bottom = 16.dp)
                        .zIndex(14f)
                )
            }

            // Subtle Multi-Finger Undo/Redo & Hold-to-Snap Gesture Pill
            AnimatedVisibility(
                visible = gestureToastText != null,
                enter = fadeIn() + scaleIn(initialScale = 0.9f),
                exit = fadeOut() + scaleOut(targetScale = 0.9f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = Motion.SPACE_8)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(LockedInColors.TranslucentBlue9006)
                        .border(1.dp, palette.primaryBright.copy(alpha = 0.65f), RoundedCornerShape(50))
                        .padding(horizontal = Dimens.space3, vertical = Motion.SPACE_4)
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
                    .padding(Dimens.space2)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
                ) {
                    if (showLassoMistakePicker) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.surface.copy(alpha = 0.96f))
                                .border(1.dp, AmberStreak.copy(alpha = 0.7f), RoundedCornerShape(50))
                                .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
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
                                        .hapticClickable {
                                            commitLassoOverlayToModel(true)
                                            val targets = wbState.personalStrokes.filter { it.id in lassoSelectedIds }
                                            onFlagLassoMistake(errClass, targets)
                                            showLassoMistakePicker = false
                                            lassoSelectedIds = emptySet()
                                            gestureToastText = "Flagged ${errClass.label} → Flashcard"
                                        }
                                        .padding(horizontal = Dimens.space2, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = errClass.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberStreak,
                                        fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.surface.copy(alpha = 0.94f))
                            .border(1.dp, palette.primaryBright.copy(alpha = 0.6f), RoundedCornerShape(50))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
                    ) {
                        Text(
                            text = "${lassoSelectedIds.size} sel",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.surface1)
                                .border(1.dp, palette.border, RoundedCornerShape(50))
                                .hapticClickable {
                                    selectionMode = if (selectionMode == app.omkar.lockedin.nativeui.ink.SelectionMode.LASSO) {
                                        app.omkar.lockedin.nativeui.ink.SelectionMode.RECTANGLE
                                    } else {
                                        app.omkar.lockedin.nativeui.ink.SelectionMode.LASSO
                                    }
                                }
                                .padding(horizontal = Dimens.space2, vertical = 3.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    if (selectionMode == app.omkar.lockedin.nativeui.ink.SelectionMode.LASSO) R.string.notes_select_lasso
                                    else R.string.notes_select_rect
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textPrimary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(SlateElevated)
                                .border(1.dp, palette.border, RoundedCornerShape(50))
                                .hapticClickable {
                                    commitLassoOverlayToModel(true)
                                    val cloned = attachedVm?.duplicateWhiteboardStrokeGroup(lassoSelectedIds).orEmpty()
                                    if (cloned.isNotEmpty()) lassoSelectedIds = cloned
                                    gestureToastText = "Duplicated ${cloned.size} item(s)"
                                }
                                .padding(horizontal = Dimens.space2, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Duplicate",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.16f))
                                .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f), RoundedCornerShape(50))
                                .hapticClickable {
                                    attachedVm?.deleteWhiteboardStrokeGroup(lassoSelectedIds)
                                    lassoSelectedIds = emptySet()
                                    lassoPreviewColorArgb = null
                                }
                                .padding(horizontal = Dimens.space2, vertical = 3.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.notes_select_delete),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        paletteColors.forEach { argb ->
                            val swatchSelected = lassoPreviewColorArgb == argb
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(if (swatchSelected) 2.dp else 1.dp, if (swatchSelected) LocalLockedInPalette.current.primaryBright else palette.border, CircleShape)
                                    .hapticClickable {
                                        lassoPreviewColorArgb = argb
                                        lassoOverlayTick++
                                    }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(LocalLockedInPalette.current.primaryDim.copy(alpha = 0.7f))
                                .border(1.dp, LocalLockedInPalette.current.primaryBright.copy(alpha = 0.65f), RoundedCornerShape(50))
                                .hapticClickable {
                                    commitLassoOverlayToModel(true)
                                    val ids = lassoSelectedIds
                                    if (attachedVm != null) {
                                        attachedVm.recognizeInkToText(canvasSize.width.toFloat(), canvasSize.height.toFloat(), ids)
                                    } else {
                                        onRecognizeInk(canvasSize.width.toFloat(), canvasSize.height.toFloat())
                                    }
                                    lassoSelectedIds = emptySet()
                                }
                                .padding(horizontal = Dimens.space2, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Ink → Text",
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalLockedInPalette.current.primaryBright,
                                fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.primaryDim.copy(alpha = 0.22f))
                                .border(1.dp, palette.primary.copy(alpha = 0.7f), RoundedCornerShape(50))
                                .hapticClickable {
                                    commitLassoOverlayToModel(true)
                                    val targets = wbState.personalStrokes.filter { it.id in lassoSelectedIds }
                                    val activePageId = uiState.activeDeck?.activePage?.pageId
                                    if (targets.isNotEmpty() && activePageId != null) {
                                        gestureToastText = context.getString(R.string.ocr_recognizing)
                                        DigitalInkAndShapeHelper.recognizeInkWithMetadata(
                                            strokes = targets,
                                            canvasWidthPx = canvasSize.width.toFloat().coerceAtLeast(1f),
                                            canvasHeightPx = canvasSize.height.toFloat().coerceAtLeast(1f),
                                            onStatus = { },
                                            onRecognized = { recognized, _, bounds ->
                                                val clean = recognized.trim()
                                                if (clean.isEmpty()) {
                                                    Toast.makeText(context, context.getString(R.string.ocr_no_text_found), Toast.LENGTH_SHORT).show()
                                                } else {
                                                    // Keep original strokes intact; place TextBlock below them.
                                                    val created = attachedVm?.addTextBlock(
                                                        pageId = activePageId,
                                                        x = bounds.left.coerceIn(0.04f, 0.72f),
                                                        y = (bounds.bottom + 0.02f).coerceIn(0.05f, 0.85f),
                                                        content = clean,
                                                        colorHex = (palette.textPrimary.value shr 32).toLong()
                                                    )
                                                    selectedExtraBlockId = created?.id
                                                }
                                            }
                                        )
                                    }
                                    lassoSelectedIds = emptySet()
                                }
                                .padding(horizontal = Dimens.space2, vertical = 3.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.notes_convert_to_text),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primaryBright,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (showLassoMistakePicker) AmberDim else SlateElevated)
                                .border(1.dp, AmberStreak.copy(alpha = 0.65f), RoundedCornerShape(50))
                                .hapticClickable { showLassoMistakePicker = !showLassoMistakePicker }
                                .padding(horizontal = Dimens.space2, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Flag Mistake",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberStreak,
                                fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(EmeraldFocus.copy(alpha = 0.18f))
                                .border(1.dp, EmeraldFocus.copy(alpha = 0.7f), RoundedCornerShape(50))
                                .hapticClickable {
                                    commitLassoOverlayToModel(true)
                                    val targets = wbState.personalStrokes.filter { it.id in lassoSelectedIds }
                                    val ids = targets.map { it.id }
                                    val inlineText = targets
                                        .mapNotNull { it.text.trim().takeIf(String::isNotBlank) }
                                        .joinToString(" ")
                                    if (inlineText.isNotBlank()) {
                                        lassoCardDraftStrokeIds = ids
                                        lassoCardDraftFront = inlineText
                                        lassoCardDraftBack = ""
                                        lassoCardIsTextNote = true
                                        showLassoCardDialog = true
                                        lassoSelectedIds = emptySet()
                                    } else {
                                        lassoCardDraftStrokeIds = ids
                                        lassoCardDraftFront = LassoCardLogic.fallbackFrontText(ids.size)
                                        lassoCardDraftBack = ""
                                        lassoCardIsTextNote = false
                                        gestureToastText = "Reading ink…"
                                        DigitalInkAndShapeHelper.recognizeInkWithMetadata(
                                            strokes = targets,
                                            canvasWidthPx = canvasSize.width.toFloat().coerceAtLeast(1f),
                                            canvasHeightPx = canvasSize.height.toFloat().coerceAtLeast(1f),
                                            onStatus = { },
                                            onRecognized = { recognized, _, _ ->
                                                lassoCardDraftFront = recognized.trim()
                                                    .ifBlank { LassoCardLogic.fallbackFrontText(ids.size) }
                                                showLassoCardDialog = true
                                            }
                                        )
                                        showLassoCardDialog = true
                                        lassoSelectedIds = emptySet()
                                    }
                                }
                                .padding(horizontal = Dimens.space2, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Flashcard",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldFocus,
                                fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(LocalLockedInPalette.current.primary.copy(alpha = 0.22f))
                                .border(1.dp, LocalLockedInPalette.current.primaryBright.copy(alpha = 0.7f), RoundedCornerShape(50))
                                .hapticClickable {
                                    val targets = wbState.personalStrokes.filter { it.id in lassoSelectedIds }
                                    val inlineText = targets
                                        .mapNotNull { it.text.trim().takeIf(String::isNotBlank) }
                                        .joinToString(" ")
                                    if (inlineText.isNotBlank()) {
                                        studyAidSourceText = inlineText
                                        showStudyAidSheet = true
                                        studyAidVm.askAi(inlineText)
                                    } else {
                                        studyAidSourceText = LassoCardLogic.fallbackFrontText(targets.size)
                                        showStudyAidSheet = true
                                        DigitalInkAndShapeHelper.recognizeInkWithMetadata(
                                            strokes = targets,
                                            canvasWidthPx = canvasSize.width.toFloat().coerceAtLeast(1f),
                                            canvasHeightPx = canvasSize.height.toFloat().coerceAtLeast(1f),
                                            onStatus = { },
                                            onRecognized = { recognized, _, _ ->
                                                val text = recognized.trim().ifBlank { studyAidSourceText }
                                                studyAidSourceText = text
                                                studyAidVm.askAi(text)
                                            }
                                        )
                                    }
                                }
                                .padding(horizontal = Dimens.space2, vertical = 3.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.notebook_ask_ai),
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalLockedInPalette.current.primaryBright,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(LocalLockedInPalette.current.primaryDim.copy(alpha = 0.25f))
                                .border(1.dp, LocalLockedInPalette.current.primaryBright.copy(alpha = 0.7f), RoundedCornerShape(50))
                                .hapticClickable { showDiagramBrowser = true }
                                .padding(horizontal = Dimens.space2, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Insert Diagram",
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalLockedInPalette.current.primaryBright,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(AmberStreak.copy(alpha = 0.18f))
                                .border(1.dp, AmberStreak.copy(alpha = 0.7f), RoundedCornerShape(50))
                                .hapticClickable {
                                    commitLassoOverlayToModel(true)
                                    val targets = wbState.personalStrokes.filter { it.id in lassoSelectedIds }
                                    val inlineText = targets
                                        .mapNotNull { it.text.trim().takeIf(String::isNotBlank) }
                                        .joinToString(" ")
                                    if (inlineText.isNotBlank()) {
                                        runCheckStep(inlineText)
                                    } else {
                                        DigitalInkAndShapeHelper.recognizeInkWithMetadata(
                                            strokes = targets,
                                            canvasWidthPx = canvasSize.width.toFloat().coerceAtLeast(1f),
                                            canvasHeightPx = canvasSize.height.toFloat().coerceAtLeast(1f),
                                            onStatus = { },
                                            onRecognized = { recognized, _, _ ->
                                                runCheckStep(recognized)
                                            }
                                        )
                                    }
                                    lassoSelectedIds = emptySet()
                                }
                                .padding(horizontal = Dimens.space2, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Check Step",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberStreak,
                                fontWeight = FontWeight.Bold)
                        }
                        // Milestone E7: Whiteboard Lasso -> Fill-in-the-Blanks chip.
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(palette.primary.copy(alpha = 0.16f))
                                .border(1.dp, palette.primaryBright.copy(alpha = 0.55f), RoundedCornerShape(Dimens.radiusSm))
                                .hapticClickable {
                                    commitLassoOverlayToModel(true)
                                    val targets = wbState.personalStrokes.filter { it.id in lassoSelectedIds }
                                    val inlineText = targets
                                        .mapNotNull { it.text.trim().takeIf(String::isNotBlank) }
                                        .joinToString(" ")
                                    val runMakeBlanks: (String) -> Unit = { recognized ->
                                        val clean = recognized.trim()
                                        checkStepTitle = "Fill-in-the-Blanks"
                                        if (!CheckStepLogic.isUsableOcr(clean)) {
                                            checkStepBody = app.omkar.lockedin.nativeui.data.MakeBlanksLogic.FALLBACK_OCR
                                            checkStepLoading = false
                                        } else {
                                            checkStepBody = null
                                            checkStepLoading = true
                                            ioScope.launch {
                                                val container = (context.applicationContext as? app.omkar.lockedin.Application)?.getContainer()
                                                val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                    container?.byokClient?.callMakeBlanks(clean)
                                                }
                                                checkStepLoading = false
                                                val raw = res?.getOrNull()
                                                if (raw.isNullOrBlank()) {
                                                    checkStepBody = res?.exceptionOrNull()?.message
                                                        ?: app.omkar.lockedin.nativeui.data.MakeBlanksLogic.FALLBACK_OCR
                                                } else {
                                                    val parsed = app.omkar.lockedin.nativeui.data.MakeBlanksLogic.parseResponse(raw)
                                                    checkStepBody = raw
                                                    if (parsed.isNotEmpty()) {
                                                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                            val existing = app.omkar.lockedin.nativeui.data.RevisionDeckStore.loadDeck(
                                                                context,
                                                                app.omkar.lockedin.nativeui.data.MakeBlanksLogic.DECK_ID
                                                            ) ?: app.omkar.lockedin.nativeui.data.RevisionDeck(
                                                                deckId = app.omkar.lockedin.nativeui.data.MakeBlanksLogic.DECK_ID,
                                                                title = "Fill-in-the-Blanks",
                                                                subject = "Mixed"
                                                            )
                                                            val added = parsed.map { q ->
                                                                app.omkar.lockedin.nativeui.data.FlashcardItem(
                                                                    deckId = existing.deckId,
                                                                    subject = "Mixed",
                                                                    front = q.stem,
                                                                    back = "Answer: ${q.answer}\n${q.options.joinToString(" | ")}",
                                                                    sourceTag = "Blanks",
                                                                    sourceType = app.omkar.lockedin.nativeui.data.MakeBlanksLogic.SOURCE_TYPE
                                                                )
                                                            }
                                                            app.omkar.lockedin.nativeui.data.RevisionDeckStore.saveDeck(
                                                                context,
                                                                existing.copy(cards = existing.cards + added)
                                                            )
                                                        }
                                                        loopSealRefreshTick++
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (inlineText.isNotBlank()) {
                                        runMakeBlanks(inlineText)
                                    } else if (targets.isNotEmpty()) {
                                        DigitalInkAndShapeHelper.recognizeInkWithMetadata(
                                            strokes = targets,
                                            canvasWidthPx = canvasSize.width.toFloat().coerceAtLeast(1f),
                                            canvasHeightPx = canvasSize.height.toFloat().coerceAtLeast(1f),
                                            onStatus = { },
                                            onRecognized = { recognized, _, _ ->
                                                runMakeBlanks(recognized)
                                            }
                                        )
                                    }
                                    lassoSelectedIds = emptySet()
                                }
                                .padding(horizontal = Dimens.space2, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Make Blanks",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primaryBright,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primaryBright,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .hapticClickable {
                                    commitLassoOverlayToModel(true)
                                    lassoSelectedIds = emptySet()
                                    showLassoMistakePicker = false
                                }
                                .padding(horizontal = Dimens.space1)
                        )
                    }
                }
            }

            if (showDiagramBrowser) {
                Dialog(
                    onDismissRequest = { showDiagramBrowser = false },
                    properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    app.omkar.lockedin.nativeui.ui.stem.DiagramBrowserScreen(
                        onSelectDiagram = { diagram ->
                            showDiagramBrowser = false
                            insertedDiagramAssetPath = diagram.assetPath
                            diagramCtx.getSharedPreferences("lockedin_notebook_diagrams_v1", android.content.Context.MODE_PRIVATE)
                                .edit().putString("diag_$diagramKey", diagram.assetPath).apply()
                            android.widget.Toast.makeText(
                                context,
                                "Inserted diagram: ${diagram.title}",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        },
                        onDismiss = { showDiagramBrowser = false }
                    )
                }
            }
            insertedDiagramAssetPath?.takeIf { it.isNotBlank() }?.let { assetPath ->
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 72.dp, end = 12.dp)
                        .size(width = 180.dp, height = 116.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xE60F172A))
                        .border(1.dp, LocalLockedInPalette.current.primaryBright.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                ) {
                    coil.compose.AsyncImage(
                        model = coil.request.ImageRequest.Builder(context)
                            .data("file:///android_asset/$assetPath")
                            .decoderFactory(coil.decode.SvgDecoder.Factory())
                            .build(),
                        contentDescription = "Inserted diagram",
                        modifier = Modifier.fillMaxSize().padding(Motion.SPACE_4)
                    )
                    Text(
                        text = "×",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .hapticClickable {
                                insertedDiagramAssetPath = null
                                diagramCtx.getSharedPreferences("lockedin_notebook_diagrams_v1", android.content.Context.MODE_PRIVATE)
                                    .edit().remove("diag_$diagramKey").apply()
                            }
                    )
                }
            }
            if (showLassoCardDialog) {
                GlassAlertDialog(
                    onDismissRequest = { showLassoCardDialog = false },
                    title = { Text("Make Flashcard") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = lassoCardDraftFront,
                                onValueChange = { lassoCardDraftFront = it },
                                label = { Text("Front") },
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = lassoCardDraftBack,
                                onValueChange = { lassoCardDraftBack = it },
                                label = { Text("Back (optional)") },
                                placeholder = { Text(LassoCardLogic.BACK_PLACEHOLDER) },
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            val sourceNoteId = uiState.activeDeck?.id ?: "board"
                            val sourcePageId = uiState.activeDeck?.activePage?.pageId
                            val noteId = "${sourceNoteId}_p${uiState.activeDeck?.safePageIndex ?: 0}"
                            val noteTitle = uiState.activeDeck?.title ?: "Notebook"
                            val subject = uiState.selectedFolder.ifBlank { "General" }
                            val card = if (lassoCardIsTextNote) {
                                NoteToQuestionLogic.buildCard(
                                    noteId = noteId,
                                    subject = subject,
                                    selectedText = lassoCardDraftFront,
                                    backText = lassoCardDraftBack,
                                    strokeIds = lassoCardDraftStrokeIds,
                                    noteTitle = noteTitle,
                                    sourceNoteId = sourceNoteId,
                                    sourcePageId = sourcePageId
                                )
                            } else {
                                LassoCardLogic.buildDraftCard(
                                    noteId = noteId,
                                    subject = subject,
                                    extractedText = lassoCardDraftFront,
                                    backText = lassoCardDraftBack,
                                    strokeIds = lassoCardDraftStrokeIds,
                                    noteTitle = noteTitle,
                                    sourceNoteId = sourceNoteId,
                                    sourcePageId = sourcePageId
                                )
                            }
                            showLassoCardDialog = false
                            ioScope.launch(Dispatchers.IO) {
                                val added = RevisionDeckStore.addAutoCard(
                                    context = context,
                                    deckId = LassoCardLogic.LASSO_DECK_ID,
                                    card = card,
                                    deckTitle = LassoCardLogic.LASSO_DECK_TITLE
                                )
                                withContext(Dispatchers.Main) {
                                    if (added) loopSealRefreshTick++
                                    gestureToastText = if (added) {
                                        "Saved to ${LassoCardLogic.LASSO_DECK_TITLE}"
                                    } else {
                                        "Already saved as flashcard"
                                    }
                                }
                            }
                        }) { Text("Save") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showLassoCardDialog = false }) { Text("Cancel") }
                    }
                )
            }

            StudyAidFloatingActionButton(
                visible = lassoSelectedIds.isNotEmpty() && !showStudyAidSheet,
                onClick = {
                    val targets = wbState.personalStrokes.filter { it.id in lassoSelectedIds }
                    val inlineText = targets
                        .mapNotNull { it.text.trim().takeIf(String::isNotBlank) }
                        .joinToString(" ")
                    if (inlineText.isNotBlank()) {
                        studyAidSourceText = inlineText
                        showStudyAidSheet = true
                        studyAidVm.askAi(inlineText)
                    } else {
                        studyAidSourceText = LassoCardLogic.fallbackFrontText(targets.size)
                        showStudyAidSheet = true
                        DigitalInkAndShapeHelper.recognizeInkWithMetadata(
                            strokes = targets,
                            canvasWidthPx = canvasSize.width.toFloat().coerceAtLeast(1f),
                            canvasHeightPx = canvasSize.height.toFloat().coerceAtLeast(1f),
                            onStatus = { },
                            onRecognized = { recognized, _, _ ->
                                val text = recognized.trim().ifBlank { studyAidSourceText }
                                studyAidSourceText = text
                                studyAidVm.askAi(text)
                            }
                        )
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 88.dp)
            )

            if (showStudyAidSheet) {
                NotebookStudyAidBottomSheet(
                    uiState = studyAidState,
                    initialSourceText = studyAidSourceText,
                    onAskAi = { text, q -> studyAidVm.askAi(text, q) },
                    onGenerateMcqs = { text -> studyAidVm.generateFlashcards(text, count = 3) },
                    onSaveMcq = { item ->
                        studyAidVm.saveMcqAsFlashcard(
                            context = context,
                            deckId = LassoCardLogic.LASSO_DECK_ID,
                            deckTitle = LassoCardLogic.LASSO_DECK_TITLE,
                            subject = uiState.selectedFolder.ifBlank { "General" },
                            item = item
                        ) { added ->
                            if (added) loopSealRefreshTick++
                            gestureToastText = if (added) {
                                "Saved to ${LassoCardLogic.LASSO_DECK_TITLE}"
                            } else {
                                "Already saved as flashcard"
                            }
                        }
                    },
                    onDismiss = { showStudyAidSheet = false }
                )
            }

            if (checkStepTitle != null) {
                GlassAlertDialog(
                    onDismissRequest = {
                        checkStepTitle = null
                        checkStepBody = null
                        checkStepLoading = false
                    },
                    title = { Text(checkStepTitle!!) },
                    text = {
                        if (checkStepLoading) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("Checking your step…")
                            }
                        } else {
                            Text(checkStepBody.orEmpty())
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            checkStepTitle = null
                            checkStepBody = null
                            checkStepLoading = false
                        }) { Text("Close") }
                    }
                )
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
                .clip(RoundedCornerShape(Dimens.radiusMd))
                .background(palette.surface)
                .border(1.dp, palette.primaryBright.copy(alpha = 0.55f), RoundedCornerShape(Dimens.radiusMd))
                .padding(Motion.SPACE_4),
            verticalArrangement = Arrangement.spacedBy(Dimens.space1)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
                ) {
                    Text(
                        text = if (zoomDockScale == 2.5f) "Zoom Box 2.5×" else "Zoom Box ${String.format(Locale.US, "%.1f×", zoomDockScale)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primaryBright,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.primaryDim.copy(alpha = 0.6f))
                            .hapticClickable {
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
                            .padding(horizontal = Motion.SPACE_8, vertical = 2.dp)
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = "Nudge viewfinder left",
                        tint = palette.textSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .hapticClickable {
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
                            .hapticClickable {
                                onUpdateZoomViewfinder(
                                    WhiteboardModel.transformZoomViewfinderByHandle(
                                        zoomViewfinder, WhiteboardModel.SelectionHandle.CENTER, 0.08f, 0f
                                    )
                                )
                            }
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (zoomAutoAdvance) palette.secondaryDim else palette.elevated)
                            .border(1.dp, if (zoomAutoAdvance) palette.secondary else palette.border, RoundedCornerShape(50))
                            .hapticClickable { onToggleZoomAutoAdvance() }
                            .padding(horizontal = Motion.SPACE_8, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (zoomAutoAdvance) "Auto → ON" else "Auto →",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (zoomAutoAdvance) palette.secondary else palette.textSecondary)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.primaryDim)
                            .border(1.dp, palette.primaryBright.copy(alpha = 0.5f), RoundedCornerShape(50))
                            .hapticClickable {
                                onUpdateZoomViewfinder(WhiteboardModel.advanceZoomViewfinderNextLine(zoomViewfinder, unrestricted = isInfiniteBoard))
                            }
                            .padding(horizontal = Dimens.space2, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Next Line ↵",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primaryBright,
                            fontWeight = FontWeight.SemiBold)
                    }
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = "Minimize Zoom Window",
                        tint = palette.textSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .hapticClickable { attachedVm?.toggleZoomWindowMinimized() }
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Zoom Window",
                        tint = palette.textSecondary,
                        modifier = Modifier
                            .size(16.dp)
                            .hapticClickable { onToggleZoomWindow() }
                    )
                }
            }
            @OptIn(ExperimentalComposeUiApi::class)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .clipToBounds()
                    .background(paperBgColor)
                    .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                    .onSizeChanged { zoomDockSize = it }
                    .motionEventSpy { ev ->
                        when (ev.actionMasked) {
                            MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> {
                                if ((0 until ev.pointerCount).any { isStylusToolType(ev.getToolType(it)) }) {
                                    dockPointerState.stylusHoverActive = true
                                    dockPointerState.lastStylusActivityMs = ev.eventTime
                                    dockPointerState.lastPenEventNs = System.nanoTime()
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
                                    dockPointerState.lastPenEventNs = System.nanoTime()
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
                        val isFlagCanceled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            (event.flags and MotionEvent.FLAG_CANCELED) != 0

                        fun isDockPalm(ev: MotionEvent, pIdx: Int): Boolean {
                            val tt = ev.getToolType(pIdx)
                            if (isStylusToolType(tt) || tt == MotionEvent.TOOL_TYPE_MOUSE) return false
                            if (dockPointerState.stylusHoverActive || dockPointerState.stylusTouching) return true
                            if (app.omkar.lockedin.nativeui.ink.PalmRejectionPolicy.shouldRejectFingerTouch(
                                    isStylus = false,
                                    isMouse = false,
                                    isPanOrZoomTool = false,
                                    nowNs = System.nanoTime(),
                                    lastPenEventNs = dockPointerState.lastPenEventNs
                                )
                            ) {
                                return true
                            }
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
                    val guideColor = if (isLightPaper) LockedInColors.Slate700.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.12f)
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
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(horizontal = Dimens.space2, vertical = 4.dp)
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
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(palette.surface.copy(alpha = 0.92f))
                    .border(1.dp, palette.border.copy(alpha = 0.75f), RoundedCornerShape(Dimens.radiusSm))
                    .padding(horizontal = Motion.SPACE_4, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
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
                                .hapticClickable {
                                    if (!isActive) switchToNotebookTab(tabDeck)
                                }
                                .padding(horizontal = Dimens.space2, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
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
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (tabDeck.isInfiniteCanvas) "∞" else "P${tabDeck.safePageIndex + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isActive) accent else TextMuted,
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
                                        .hapticClickable {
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
                            .background(LocalLockedInPalette.current.primaryDim.copy(alpha = 0.65f))
                            .border(1.dp, LocalLockedInPalette.current.primaryBright.copy(alpha = 0.55f), CircleShape)
                            .hapticClickable { showTabPickerMenu = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Open notebook tab",
                            tint = LocalLockedInPalette.current.primaryBright,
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
                                text = { Text(stringResource(R.string.nb_no_notebooks_found), color = palette.textSecondary) },
                                onClick = { showTabPickerMenu = false }
                            )
                        } else {
                            pickable.forEach { d ->
                                val alreadyOpen = openNotebookTabs.any { it.id == d.id }
                                androidx.compose.material3.DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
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
                                                    color = palette.textSecondary)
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

    val formatTimestamp: (Long) -> String = remember {
        { ms ->
            if (ms <= 0L) "New"
            else SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(ms))
        }
    }

    val shelfReducedMotion = LocalReducedMotion.current
    SharedTransitionLayout(modifier = modifier.fillMaxSize()) {
    AnimatedContent(
        targetState = uiState.notesShelfLevel,
        transitionSpec = {
            val forward = targetState.ordinal >= initialState.ordinal
            Motion.sharedAxisX(forward = forward, reducedMotion = shelfReducedMotion)
        },
        modifier = Modifier.fillMaxSize(),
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
                val summaries = remember(uiState.folderSummaries, uiState.folders) {
                    uiState.folderSummaries.ifEmpty {
                        uiState.folders.map { SubjectFolderSummary(it, 1, 0L) }
                    }
                }
                var isResumeCardVisible by remember(resumeDeck?.id) { mutableStateOf(false) }
                DocumentShelfFoldersContent(
                    isLandscape = isLandscape,
                    resumeDeck = resumeDeck,
                    summaries = summaries,
                    paletteColors = paletteColors,
                    formatTimestamp = formatTimestamp,
                    onNewFolderClick = { showNewFolderDialog = true },
                    onResumeDeck = { target ->
                        val resolved = if (uiState.activeDeck?.id == target.id) {
                            uiState.activeDeck
                        } else {
                            target
                        }
                        onOpenNotebookDeck(resolved)
                    },
                    onOpenFolder = onOpenFolderInShelf,
                    resumeCardModifier = if (resumeDeck != null) {
                        Modifier
                            .onVisibilityChanged { isVisible -> isResumeCardVisible = isVisible }
                            .then(
                                if (isResumeCardVisible) {
                                    Modifier.sharedBounds(
                                        sharedContentState = rememberSharedContentState(key = "note_card_${resumeDeck.id}"),
                                        animatedVisibilityScope = this@AnimatedContent,
                                        enter = fadeIn(),
                                        exit = fadeOut(),
                                        resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds()
                                    )
                                } else {
                                    Modifier
                                }
                            )
                    } else {
                        Modifier
                    }
                )
            }

            NotesShelfLevel.NOTEBOOKS -> {
                // R2 Step 2: library UX state (selection, trash view, covers, drag-reorder).
                var librarySelectionMode by remember { mutableStateOf(false) }
                var librarySelectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
                var showTrashView by remember { mutableStateOf(false) }
                // R3 Step 2: handwriting search field in the library.
                var showSearchPanel by remember { mutableStateOf(false) }
                var showDeleteForeverConfirm by remember { mutableStateOf(false) }
                val libraryColumns = if (isLandscape) 3 else 2
                val visibleDecks = remember(uiState.decks, uiState.trashedDecks, uiState.librarySortMode, showTrashView) {
                    if (showTrashView) uiState.trashedDecks
                    else NotesStorage.sortDecksForLibrary(uiState.decks, uiState.librarySortMode)
                }
                fun exitLibrarySelection() {
                    librarySelectionMode = false
                    librarySelectedIds = emptySet()
                }

                if (showDeleteForeverConfirm) {
                    GlassAlertDialog(
                        onDismissRequest = { showDeleteForeverConfirm = false },
                        title = { Text(stringResource(R.string.nb_delete_forever_q)) },
                        text = { Text(stringResource(R.string.nb_delete_forever_msg, librarySelectedIds.size)) },
                        confirmButton = {
                            TextButton(onClick = {
                                showDeleteForeverConfirm = false
                                attachedVm?.deleteDecksForever(librarySelectedIds)
                                exitLibrarySelection()
                            }) { Text(stringResource(R.string.nb_delete_forever), color = CrimsonAlert) }
                        },
                        dismissButton = {
                            TextButton(onClick = { showDeleteForeverConfirm = false }) { Text(stringResource(R.string.nb_cancel)) }
                        }
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.bg)
                        .padding(horizontal = Motion.SPACE_12, vertical = Dimens.space3),
                    verticalArrangement = Arrangement.spacedBy(Dimens.space3)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (isLandscape) Modifier.statusBarsPadding().displayCutoutPadding() else Modifier),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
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
                                    text = if (showTrashView) "Trash" else uiState.selectedFolder,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (showTrashView) "${visibleDecks.size} deleted • 30-day restore" else "${visibleDecks.size} Chapter Notebooks",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space2), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { showSearchPanel = !showSearchPanel },
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(palette.surface)
                                    .border(1.dp, palette.border, CircleShape)
                            ) {
                                Text(stringResource(R.string.nb_find), style = MaterialTheme.typography.labelSmall, color = palette.textPrimary, fontWeight = FontWeight.Bold)
                            }
                            if (!showTrashView) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(Dimens.radiusSm))
                                        .background(palette.surface)
                                        .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                                        .hapticClickable {
                                            showTrashView = true
                                            exitLibrarySelection()
                                        }
                                        .padding(horizontal = Dimens.space2, vertical = Dimens.space1)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space1)) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Trash", tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                                        Text(stringResource(R.string.nb_trash_count, uiState.trashedDecks.size), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(Dimens.radiusSm))
                                        .background(palette.surface)
                                        .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                                        .hapticClickable {
                                            showTrashView = false
                                            exitLibrarySelection()
                                        }
                                        .padding(horizontal = Dimens.space2, vertical = Dimens.space1)
                                ) {
                                    Text(stringResource(R.string.nb_notebooks_title), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (isLandscape) {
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
                        }
                    }

                    // R3 Step 2 — handwriting search with matching page thumbnails.
                    AnimatedVisibility(showSearchPanel) {
                        NotesSearchPanel(
                            decks = uiState.decks,
                            onOpenHit = { deckId, pageIndex ->
                                showSearchPanel = false
                                if (attachedVm != null) {
                                    attachedVm.openNotebookDeckAtPage(deckId, pageIndex)
                                } else {
                                    pendingSearchDeckJump = DeckJumpCoordinator.DeckJumpTarget(deckId, pageIndex)
                                    onOpenDeckAtPage(deckId, pageIndex)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 340.dp)
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(palette.surface)
                        )
                    }

                    if (!librarySelectionMode && !showTrashView) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_8)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(Dimens.radiusMd))
                                    .background(LocalLockedInPalette.current.primaryDim.copy(alpha = 0.65f))
                                    .border(1.dp, LocalLockedInPalette.current.primaryBright.copy(alpha = 0.6f), RoundedCornerShape(Dimens.radiusMd))
                                    .hapticClickable { showCreateNotebookDialog = true }
                                    .padding(horizontal = Dimens.space3, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = LocalLockedInPalette.current.primaryBright, modifier = Modifier.size(18.dp)) // decorative
                                Spacer(Modifier.width(Motion.SPACE_4))
                                Text(stringResource(R.string.nb_new_notebook_btn), style = MaterialTheme.typography.labelMedium, color = LocalLockedInPalette.current.primaryBright, fontWeight = FontWeight.Bold)
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(Dimens.radiusMd))
                                    .background(AmberDim.copy(alpha = 0.45f))
                                    .border(1.dp, AmberStreak.copy(alpha = 0.6f), RoundedCornerShape(Dimens.radiusMd))
                                    .hapticClickable {
                                        uiState.decks.firstOrNull()?.let { onOpenNotebookDeck(it) }
                                        pdfPicker.launch(arrayOf("application/pdf"))
                                    }
                                    .padding(horizontal = Dimens.space3, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = AmberStreak, modifier = Modifier.size(18.dp)) // decorative
                                Spacer(Modifier.width(Motion.SPACE_4))
                                Text(stringResource(R.string.nb_import_dpp_pdf), style = MaterialTheme.typography.labelMedium, color = AmberStreak, fontWeight = FontWeight.Bold)
                            }
                        }

                        // Sort chips + explicit Select entry (long-press also enters selection).
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LibrarySortMode.entries.forEach { mode ->
                                val active = uiState.librarySortMode == mode
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(Dimens.radiusPill))
                                        .background(if (active) LocalLockedInPalette.current.primary else palette.surface)
                                        .border(1.dp, if (active) LocalLockedInPalette.current.primaryBright else palette.border, RoundedCornerShape(Dimens.radiusPill))
                                        .hapticClickable { attachedVm?.setLibrarySortMode(mode) }
                                        .padding(horizontal = Dimens.space3, vertical = Dimens.space1)
                                ) {
                                    Text(
                                        text = when (mode) {
                                            LibrarySortMode.RECENT -> "Recent"
                                            LibrarySortMode.NAME -> "Name"
                                            LibrarySortMode.SIZE -> "Size"
                                            LibrarySortMode.CUSTOM -> "Custom"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) Color.White else palette.textSecondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = {
                                librarySelectionMode = true
                                librarySelectedIds = emptySet()
                            }) { Text(stringResource(R.string.nb_select), color = LocalLockedInPalette.current.primaryBright) }
                        }
                    }

                    if (librarySelectionMode) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(Dimens.radiusMd))
                                .background(palette.surface)
                                .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
                                .padding(horizontal = Dimens.space3, vertical = Dimens.space2),
                            horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${librarySelectedIds.size} selected",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.weight(1f))
                            if (!showTrashView) {
                                TextButton(
                                    onClick = {
                                        val targetFav = librarySelectedIds.any { id ->
                                            visibleDecks.firstOrNull { it.id == id }?.isFavourite != true
                                        }
                                        librarySelectedIds.forEach { id ->
                                            val deck = visibleDecks.firstOrNull { it.id == id }
                                            if (deck != null && deck.isFavourite != targetFav) {
                                                attachedVm?.toggleFavourite(id)
                                            }
                                        }
                                    },
                                    enabled = librarySelectedIds.isNotEmpty()
                                ) { Text(stringResource(R.string.nb_favourite)) }
                                TextButton(
                                    onClick = {
                                        attachedVm?.trashDecks(librarySelectedIds)
                                        exitLibrarySelection()
                                    },
                                    enabled = librarySelectedIds.isNotEmpty()
                                ) { Text(stringResource(R.string.nb_trash), color = CrimsonAlert) }
                            } else {
                                TextButton(
                                    onClick = {
                                        attachedVm?.restoreDecks(librarySelectedIds)
                                        exitLibrarySelection()
                                    },
                                    enabled = librarySelectedIds.isNotEmpty()
                                ) { Text(stringResource(R.string.nb_restore)) }
                                TextButton(
                                    onClick = { showDeleteForeverConfirm = true },
                                    enabled = librarySelectedIds.isNotEmpty()
                                ) { Text(stringResource(R.string.nb_delete_forever), color = CrimsonAlert) }
                            }
                            TextButton(onClick = { exitLibrarySelection() }) { Text(stringResource(R.string.nb_done)) }
                        }
                    }

                    if (visibleDecks.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            ActionableEmptyState(
                                title = stringResource(
                                    if (showTrashView) R.string.nb_trash_empty_title
                                    else R.string.nb_library_empty_title
                                ),
                                body = stringResource(
                                    if (showTrashView) R.string.nb_trash_empty_body
                                    else R.string.nb_library_empty_body
                                ),
                                actionLabel = stringResource(
                                    if (showTrashView) R.string.nb_trash_empty_cta
                                    else R.string.nb_create_notebook
                                ),
                                onAction = {
                                    if (showTrashView) showTrashView = false
                                    else showCreateNotebookDialog = true
                                }
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(libraryColumns),
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.space3),
                            verticalArrangement = Arrangement.spacedBy(Dimens.space3)
                        ) {
                            gridItemsIndexed(
                                items = visibleDecks,
                                key = { _, d -> d.id },
                                contentType = { _, d -> if (d.isLocked) "locked_deck" else "deck" }
                            ) { index, itemDeck ->
                                val accent = Color(itemDeck.coverAccentArgb)
                                val isSelected = itemDeck.id in librarySelectedIds
                                var cardSizePx by remember(itemDeck.id) { mutableStateOf(IntSize(1, 1)) }
                                var dragOffset by remember(itemDeck.id) { mutableStateOf(Offset.Zero) }
                                var coverBitmap by remember(itemDeck.id, itemDeck.updatedAtMs, itemDeck.isLocked) { mutableStateOf<ImageBitmap?>(null) }
                                LaunchedEffect(itemDeck.id, itemDeck.updatedAtMs, itemDeck.isLocked) {
                                    coverBitmap = if (LockedNoteArtifactPolicy.shouldGenerateThumbnail(itemDeck)) {
                                        withContext(Dispatchers.IO) {
                                            generateDeckCover(context, itemDeck)
                                        }
                                    } else {
                                        DeckCoverCache.evictDeck(itemDeck.id)
                                        null
                                    }
                                }
                                val displayDeckTitle = LockedNoteArtifactPolicy.displayTitle(itemDeck)
                                var isCardVisible by remember(itemDeck.id) { mutableStateOf(false) }
                                LockedInCard(
                                    modifier = Modifier
                                        .onVisibilityChanged { isVisible -> isCardVisible = isVisible }
                                        .then(
                                            if (isCardVisible) {
                                                Modifier.sharedBounds(
                                                    sharedContentState = rememberSharedContentState(key = "note_card_${itemDeck.id}"),
                                                    animatedVisibilityScope = this@AnimatedContent,
                                                    enter = fadeIn(),
                                                    exit = fadeOut(),
                                                    resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds()
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .onSizeChanged { cardSizePx = it }
                                        .offset { IntOffset(dragOffset.x.roundToInt(), dragOffset.y.roundToInt()) }
                                        .zIndex(if (dragOffset != Offset.Zero) 1f else 0f),
                                    radius = Dimens.radiusMd,
                                    borderColor = if (isSelected) palette.primaryBright else accent.copy(alpha = 0.55f)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .pointerInput(itemDeck.id, librarySelectionMode, showTrashView) {
                                                detectTapGestures(
                                                    onTap = {
                                                        if (librarySelectionMode) {
                                                            librarySelectedIds = if (isSelected) {
                                                                librarySelectedIds - itemDeck.id
                                                            } else {
                                                                librarySelectedIds + itemDeck.id
                                                            }
                                                        } else if (!showTrashView) {
                                                            onOpenNotebookDeck(itemDeck)
                                                        }
                                                    },
                                                    onLongPress = {
                                                        librarySelectionMode = true
                                                        librarySelectedIds = setOf(itemDeck.id)
                                                    }
                                                )
                                            }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(10.dp)
                                                .height(168.dp)
                                                .background(accent)
                                        )
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(Dimens.space3),
                                            verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
                                        ) {
                                            // R2 Step 2: generated page-1 cover (fallback: accent icon tile).
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(52.dp)
                                                    .clip(RoundedCornerShape(Dimens.radiusSm))
                                                    .background(accent.copy(alpha = 0.12f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                val bmp = coverBitmap
                                                if (itemDeck.isLocked) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.Lock,
                                                            contentDescription = "Locked note encrypted",
                                                            tint = accent,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Text(
                                                            text = LockedNoteArtifactPolicy.ENCRYPTED_BADGE,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = accent,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    }
                                                } else if (bmp != null) {
                                                    Image(
                                                        bitmap = bmp,
                                                        contentDescription = "Cover of ${itemDeck.title}",
                                                        modifier = Modifier.fillMaxSize(),
                                                        contentScale = ContentScale.Crop
                                                    )
                                                } else {
                                                    Icon(
                                                        if (itemDeck.isInfiniteCanvas) Icons.Rounded.AllInclusive else Icons.Rounded.Book,
                                                        contentDescription = null, // decorative
                                                        tint = accent,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                }
                                                if (uiState.librarySortMode == LibrarySortMode.CUSTOM && !librarySelectionMode && !showTrashView) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.TopStart)
                                                            .padding(Dimens.space1)
                                                            .size(28.dp)
                                                            .clip(CircleShape)
                                                            .background(Color.Black.copy(alpha = 0.45f))
                                                            .pointerInput(itemDeck.id) {
                                                                detectDragGestures(
                                                                    onDragStart = { dragOffset = Offset.Zero },
                                                                    onDragEnd = {
                                                                        val cols = libraryColumns
                                                                        val cellW = (cardSizePx.width + 12.dp.roundToPx()).coerceAtLeast(1)
                                                                        val cellH = (cardSizePx.height + 12.dp.roundToPx()).coerceAtLeast(1)
                                                                        val dCol = (dragOffset.x / cellW).roundToInt()
                                                                        val dRow = (dragOffset.y / cellH).roundToInt()
                                                                        val target = (index + dRow * cols + dCol).coerceIn(0, visibleDecks.lastIndex)
                                                                        if (target != index) {
                                                                            val reordered = visibleDecks.toMutableList().apply {
                                                                                val moved = removeAt(index)
                                                                                add(target, moved)
                                                                            }
                                                                            attachedVm?.reorderDecks(reordered.map { it.id })
                                                                        }
                                                                        dragOffset = Offset.Zero
                                                                    },
                                                                    onDragCancel = { dragOffset = Offset.Zero },
                                                                    onDrag = { change, dragAmount ->
                                                                        change.consume()
                                                                        dragOffset += dragAmount
                                                                    }
                                                                )
                                                            },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(Icons.Rounded.MoreVert, contentDescription = "Drag to reorder", tint = Color.White, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                                if (isSelected) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .padding(Dimens.space1)
                                                            .size(20.dp)
                                                            .clip(CircleShape)
                                                            .background(LocalLockedInPalette.current.primary),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(14.dp))
                                                    }
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    if (itemDeck.isInfiniteCanvas) Icons.Rounded.AllInclusive else Icons.Rounded.Book,
                                                    contentDescription = null, // decorative
                                                    tint = accent,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(CircleShape)
                                                            .hapticClickable { attachedVm?.toggleFavourite(itemDeck.id) }
                                                            .padding(2.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.PushPin,
                                                            contentDescription = if (itemDeck.isFavourite) "Favourited" else "Pin as favourite",
                                                            tint = if (itemDeck.isFavourite) AmberStreak else palette.textSecondary.copy(alpha = 0.45f),
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = if (itemDeck.isInfiniteCanvas) "∞ Board" else "${itemDeck.pages.size} pg",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = accent,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                            Text(
                                                text = displayDeckTitle,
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
                                                text = if (showTrashView) {
                                                    "Trashed ${formatTimestamp(itemDeck.trashedAtMs)}"
                                                } else {
                                                    formatTimestamp(itemDeck.updatedAtMs)
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textSecondary.copy(alpha = 0.75f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            NotesShelfLevel.CANVAS -> {
                // R3 Steps 3/5/6/8 — power-feature dialogs, opened from the header bar.
                var showPresentation by remember { mutableStateOf(false) }
                var showVersionHistory by remember { mutableStateOf(false) }
                var showAudioPanel by remember { mutableStateOf(false) }
                var showSplitView by remember { mutableStateOf(false) }
                var showDocScan by remember { mutableStateOf(false) }
                val powerDeck = uiState.activeDeck
                if (showPresentation && powerDeck != null) {
                    NotesPresentationDialog(powerDeck, onExit = { showPresentation = false })
                }
                if (showVersionHistory && attachedVm != null) {
                    Dialog(
                        onDismissRequest = { showVersionHistory = false },
                        properties = DialogProperties(usePlatformDefaultWidth = false)
                    ) {
                        Box(Modifier.fillMaxWidth(0.9f).clip(RoundedCornerShape(Dimens.radiusMd)).background(palette.surface).padding(Dimens.space1)) {
                            NotesVersionHistoryPanel(attachedVm, onDismiss = { showVersionHistory = false })
                        }
                    }
                }
                if (showAudioPanel && powerDeck != null) {
                    Dialog(
                        onDismissRequest = { showAudioPanel = false },
                        properties = DialogProperties(usePlatformDefaultWidth = false)
                    ) {
                        Box(Modifier.fillMaxWidth(0.9f).clip(RoundedCornerShape(Dimens.radiusMd)).background(palette.surface).padding(Dimens.space3)) {
                            PageAudioStrip(
                                pageId = powerDeck.activePage.pageId,
                                audioPath = powerDeck.activePage.audioPath,
                                audioDurationMs = powerDeck.activePage.audioDurationMs,
                                onAttach = { path, duration -> attachedVm?.attachAudioToActivePage(path, duration) },
                                onClear = { attachedVm?.clearActivePageAudio() },
                                isLocked = powerDeck.isLocked
                            )
                        }
                    }
                }
                if (showSplitView && powerDeck != null && isLandscape) {
                    Dialog(
                        onDismissRequest = { showSplitView = false },
                        properties = DialogProperties(usePlatformDefaultWidth = false)
                    ) {
                        Box(Modifier.fillMaxSize(0.94f).clip(RoundedCornerShape(Dimens.radiusMd)).background(palette.bg)) {
                            NotesSplitViewPanel(powerDeck, onDismiss = { showSplitView = false })
                        }
                    }
                }
                if (showDocScan && powerDeck != null) {
                    app.omkar.lockedin.nativeui.ocr.DocumentImportSheet(
                        purpose = app.omkar.lockedin.nativeui.ocr.DocumentImportPurpose.STUDENT_REFERENCE,
                        defaultSubject = powerDeck.folderName.ifBlank { "Physics" },
                        onDismiss = { showDocScan = false },
                        onSendToAiTutor = { q, _ ->
                            attachedVm?.setOcrExtractedText(q)
                        }
                    )
                }
                val smartInkEnabled = uiState.activeDeck?.smartInkRefinement
                    ?: uiState.notebookPreferences.smartInkRefinement
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (powerDeck != null) {
                                Modifier.sharedBounds(
                                    sharedContentState = rememberSharedContentState(key = "note_card_${powerDeck.id}"),
                                    animatedVisibilityScope = this@AnimatedContent,
                                    enter = fadeIn(),
                                    exit = fadeOut(),
                                    resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds()
                                )
                            } else {
                                Modifier
                            }
                        )
                ) {
                val focusModeReducedMotion = LocalReducedMotion.current
                val toolbarAlpha by animateFloatAsState(
                    targetValue = SpatialGpuPolicy.focusModeTargetAlpha(
                        isFocusMode = isImmersiveFullscreen,
                        dimmedAlpha = 0f
                    ),
                    animationSpec = Motion.respectReducedMotion(
                        spring(stiffness = Spring.StiffnessMediumLow),
                        focusModeReducedMotion
                    ),
                    label = "notebook_focus_toolbar_alpha"
                )
                val toolbarInteractive = SpatialGpuPolicy.isChromeInteractive(toolbarAlpha)
                val hideToolbarA11y = SpatialGpuPolicy.shouldHideChromeFromAccessibility(toolbarAlpha)
                val isHighTierGpu = rememberIsHighTierGpu()
                LaunchedEffect(isImmersiveFullscreen) {
                    if (isImmersiveFullscreen) {
                        activeDockFlyout = EditorFlyout.NONE
                        formulaStripExpanded = false
                        showSizeSliderPopover = false
                    }
                }
                if (isLandscape) {
                    // v3.5.12 G1 + v3.6.15 G2: Unified Landscape Studio Mode with non-destructive Focus Mode.
                    // Canvas stays mounted at full size; Top Bar & Tool Rail fade via graphicsLayer alpha.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(if (isImmersiveFullscreen) stageBgColor else palette.bg)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (isImmersiveFullscreen) Modifier else Modifier.displayCutoutPadding())
                        ) {
                            canvasComposable(Modifier.fillMaxSize())
                            if (activeDockFlyout != EditorFlyout.NONE && toolbarInteractive) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) { activeDockFlyout = EditorFlyout.NONE }
                                )
                            }
                            AnimatedVisibility(
                                visible = showTabletOnlyTools && zoomWindowEnabled && !zoomWindowMinimized,
                                enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)) + expandVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)),
                                exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) + shrinkVertically(spring(stiffness = Spring.StiffnessMedium)),
                                modifier = Modifier.align(Alignment.BottomCenter)
                            ) {
                                zoomDockComposable(
                                    Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(0.28f)
                                        .padding(horizontal = Dimens.space2, vertical = Motion.SPACE_4)
                                )
                            }
                        }
                        CompositionLocalProvider(
                            LocalFocusChromeInteractive provides toolbarInteractive,
                            LocalIsHighTierGpu provides isHighTierGpu
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .displayCutoutPadding()
                                    .padding(horizontal = Dimens.space2, vertical = 4.dp)
                                    .graphicsLayer { alpha = toolbarAlpha }
                                    .semantics {
                                        if (hideToolbarA11y) {
                                            hideFromAccessibility()
                                        }
                                    },
                                verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
                            ) {
                                CompactEditorTopBar(
                                    chromeEnabled = toolbarInteractive,
                                    title = uiState.activeDeck?.title ?: uiState.selectedFolder,
                            pageNum = pageNum,
                            pageCount = pageCount,
                            isInfiniteBoard = isInfiniteBoard,
                            zoomScale = wbState.zoomScale,
                            canUndo = wbState.canUndo || lassoPreviewColorArgb != null,
                            canRedo = wbState.canRedo,
                            syncStatusLabel = NotesPowerSync.statusLabel(uiState.syncStatus),
                            palmGuardEnabled = palmGuardEnabled,
                            gridModeLabel = wbState.gridMode.label,
                            showTabStrip = showTabStrip,
                            showResetZoom = wbState.zoomScale != 1f || wbState.panOffsetX != 0f || wbState.panOffsetY != 0f,
                            isExportingPdf = isExportingPdf,
                            applyStatusBarsPadding = false,
                            onBack = onNavigateBackInShelf,
                            onRenameClick = { showRenameNotebookDialog = true },
                            onToggleTabs = { showTabStrip = !showTabStrip },
                            onOpenPageGrid = { showPageGridDialog = true },
                            onPrevPage = onPrevPage,
                            onNextPage = onNextPage,
                            onAddPage = onAddPage,
                            onResetZoom = onResetZoom,
                            onFitPage = onResetZoom,
                            onSummarizeNote = handleSummarizeNote,
                            onInsertFormula = { showNewFormulaDialog = true },
                            onInsertDiagram = { showDiagramBrowser = true },
                            onUndo = handleStudioUndo,
                            onUndoToLastSave = handleStudioUndoToLastSave,
                            onRedo = handleStudioRedo,
                            onPresent = { showPresentation = true },
                            onVersionHistory = {
                                versionHistorySnapshots = attachedVm?.getActivePageSnapshots().orEmpty()
                                previewSnapshot = null
                                showVersionHistoryDialog = true
                            },
                            onAudio = { showAudioPanel = true },
                            onScan = { showDocScan = true },
                            onMergeCloud = { attachedVm?.retrySyncNow() },
                            onTogglePalmGuard = onTogglePalmGuard,
                            onToggleRoughSheet = { showRoughSheetDrawer = !showRoughSheetDrawer },
                            onEnterFullscreen = { onToggleImmersiveFullscreen(true) },
                            onOpenSettings = { setNotebookSettingsVisible(true) },
                            onSearchNotes = {
                                noteSearchQuery = ""
                                showNoteSearchDialog = true
                            },
                            onImportPdf = { pdfPicker.launch(arrayOf("application/pdf")) },
                            onExportPdf = { exportCurrentNotePdf() },
                            onSharePdf = { exportAndSharePdf() },
                            onAddToSheet = { showEditPinnedFormulaDialog = true },
                            onAddToSensei = {
                                onNavigateRoute("study", uiState.activeDeck?.title ?: uiState.selectedFolder, uiState.activeDeck?.id)
                            },
                            onOcrExtract = {
                                val photoUri = wbState.personalStrokes.lastOrNull { it.shape == "photo" && it.imageUri.isNotBlank() }?.imageUri
                                if (photoUri != null) {
                                    attachedVm?.recognizeDppImageOcr(photoUri)
                                } else {
                                    Toast.makeText(context, "Import a DPP PDF or photo first", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onPlotFunction = { showPlotterDialog = true },
                            onMindMap = {
                                val existingTexts = wbState.personalStrokes.filter { it.shape == "text" && it.text.isNotBlank() }.map { it.text }
                                if (mindMapHubInput.isBlank()) mindMapHubInput = uiState.selectedFolder
                                if (mindMapBranchesInput.isBlank() && existingTexts.isNotEmpty()) {
                                    mindMapBranchesInput = existingTexts.take(6).joinToString("\n")
                                }
                                showMindMapDialog = true
                            },
                            onToggleRecallView = onToggleRecallView,
                            recallViewEnabled = recallViewEnabled,
                            onFlashcards = handleGenerateFlashcards,
                            onAddTextBox = { showTextDialog = true },
                            onAttachPhoto = { photoPicker.launch("image/*") },
                            onInsertImageOrOcr = { showPhotoOcrSourceDialog = true },
                            savePulseCount = uiState.savePulseCount,
                            onSnapShape = onSnapShape,
                            onInkToText = { onRecognizeInk(canvasSize.width.toFloat(), canvasSize.height.toFloat()) },
                            onOpenPaperGrid = { showPaperGridDialog = true },
                            onClearPage = {
                                selectedStrokeId = null
                                lassoSelectedIds = emptySet()
                                lassoPreviewColorArgb = null
                                showLassoMistakePicker = false
                                onClear()
                            }
                        )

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
                            horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                        ) {
                            // Unified left-edge tool rail (5 tools: Pen, Highlighter, Eraser, Lasso, Insert)
                            UnifiedLandscapeToolRail(
                                activeTool = wbState.tool,
                                selectedColorArgb = wbState.selectedColorArgb,
                                activeFlyout = activeDockFlyout,
                                onSetFlyout = { activeDockFlyout = it },
                                onSelectTool = onSelectTool,
                                chromeEnabled = toolbarInteractive
                            )

                            // v3.4.1.8 G4: Landscape 2-pane page thumbnail rail (Medium/Expanded >=600dp).
                            // Renders beside the existing InkRenderer canvas without repositioning wet-ink or culling.
                            val activeDeckPages = uiState.activeDeck?.pages.orEmpty()
                            val activePageIdx = uiState.activeDeck?.safePageIndex ?: 0
                            if (windowSize.supportsTwoPane && activeDeckPages.isNotEmpty()) {
                                val nbRoles = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current
                                val nbSpacing = app.omkar.lockedin.nativeui.ui.theme.LocalSpacing.current
                                val nbRadius = app.omkar.lockedin.nativeui.ui.theme.LocalRadius.current
                                val railView = LocalView.current
                                val thumbRailWidth = if (windowSize.isExpanded) 104.dp else 76.dp
                                LazyColumn(
                                    modifier = Modifier
                                        .width(thumbRailWidth)
                                        .fillMaxHeight()
                                        .padding(end = nbSpacing.xs)
                                        .clip(RoundedCornerShape(nbRadius.m))
                                        .background(nbRoles.surfaceVariant)
                                        .border(1.dp, nbRoles.outlineVariant, RoundedCornerShape(nbRadius.m))
                                        .padding(nbSpacing.xs),
                                    verticalArrangement = Arrangement.spacedBy(nbSpacing.xs)
                                ) {
                                    items(
                                        count = activeDeckPages.size,
                                        key = { idx -> activeDeckPages[idx].pageId },
                                        contentType = { "page_thumb" }
                                    ) { idx ->
                                        val pg = activeDeckPages[idx]
                                        val isCurrent = idx == activePageIdx
                                        val itemShape = RoundedCornerShape(nbRadius.s)
                                        val onSelectPage = remember(pg.pageId, idx) {
                                            {
                                                runCatching { app.omkar.lockedin.nativeui.haptics.Haptics.select(railView) }
                                                onJumpToPage(idx)
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(if (windowSize.isExpanded) 68.dp else 54.dp)
                                                .clip(itemShape)
                                                .background(if (isCurrent) nbRoles.primaryDim else nbRoles.surface)
                                                .border(
                                                    width = if (isCurrent) 1.5.dp else 1.dp,
                                                    color = if (isCurrent) nbRoles.primary else nbRoles.outline,
                                                    shape = itemShape
                                                )
                                                .hapticClickable(enabled = toolbarInteractive, onClick = onSelectPage)
                                                .padding(nbSpacing.xs)
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxSize(),
                                                verticalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "P${idx + 1}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isCurrent) nbRoles.primary else nbRoles.onSurface
                                                )
                                                val itemCount = pg.strokes.size + pg.extraBlocks.size
                                                Text(
                                                    text = if (itemCount == 0) "Blank" else "$itemCount",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = nbRoles.onSurfaceMuted,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                    item(key = "rail_add_page") {
                                        val addShape = RoundedCornerShape(nbRadius.s)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(34.dp)
                                                .clip(addShape)
                                                .background(nbRoles.surface)
                                                .border(1.dp, nbRoles.outline, addShape)
                                                .hapticClickable(enabled = toolbarInteractive) {
                                                    runCatching { app.omkar.lockedin.nativeui.haptics.Haptics.select(railView) }
                                                    onInsertPageAfter(activePageIdx)
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = "Add page",
                                                tint = nbRoles.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                EditorToolFlyoutWing(
                                    activeTool = wbState.tool,
                                    penStyle = wbState.penStyle,
                                    eraserMode = wbState.eraserMode,
                                    selectedColorArgb = wbState.selectedColorArgb,
                                    paletteColors = paletteColors,
                                    customSwatches = wbState.customColorSwatches,
                                    strokeThickness = wbState.strokeThickness,
                                    smartInkEnabled = smartInkEnabled,
                                    activeFlyout = activeDockFlyout,
                                    onSetFlyout = { activeDockFlyout = it },
                                    onSelectTool = onSelectTool,
                                    onSelectColor = onSelectColor,
                                    onOpenCustomColor = { showCustomColorDialog = true },
                                    onSelectPenStyle = { style -> attachedVm?.setPenStyle(style) },
                                    onSelectEraserMode = { mode -> attachedVm?.setEraserMode(mode) },
                                    onChangeThickness = { t ->
                                        if (attachedVm != null) attachedVm.setStrokeThickness(t) else onCycleThickness()
                                    },
                                    onOpenSizeSlider = { showSizeSliderPopover = !showSizeSliderPopover },
                                    onToggleSmartInk = { enabled ->
                                        onUpdateNotebookPreferences(uiState.notebookPreferences.copy(smartInkRefinement = enabled))
                                    },
                                    onInsertFormula = { showNewFormulaDialog = true },
                                    onInsertText = { showTextDialog = true },
                                    onInsertImageOrOcr = { showPhotoOcrSourceDialog = true },
                                    onInsertAudio = { showAudioPanel = true },
                                    onInsertPdf = { pdfPicker.launch(arrayOf("application/pdf")) },
                                    onInsertScratchpad = { showRoughSheetDrawer = true },
                                    onInsertDiagram = { showDiagramBrowser = true },
                                    onInsertPlot = { showPlotterDialog = true },
                                    onOpenPaperDialog = { showPaperGridDialog = true },
                                    onInsertMindMap = {
                                        val existingTexts = wbState.personalStrokes.filter { it.shape == "text" && it.text.isNotBlank() }.map { it.text }
                                        if (mindMapHubInput.isBlank()) mindMapHubInput = uiState.selectedFolder
                                        if (mindMapBranchesInput.isBlank() && existingTexts.isNotEmpty()) {
                                            mindMapBranchesInput = existingTexts.take(6).joinToString("\n")
                                        }
                                        showMindMapDialog = true
                                    },
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(top = Dimens.space1, start = Motion.SPACE_4)
                                )
                            }
                        }
                    }
                    }
                    }
                } else {
        val defaultFormula = when (uiState.selectedFolder) {
            "Physics" -> "τ = Iα • L = Iω • KE_rot = ½Iω² • g = 9.8 m/s²"
            "Chemistry" -> "pH = pKa + log([A⁻]/[HA]) • ΔG° = -RT ln K"
            "Maths" -> "∫u dv = uv - ∫v du • sin²θ + cos²θ = 1"
            else -> "SELECT * FROM table WHERE cond ORDER BY col DESC;"
        }
        val stripText = uiState.pinnedFormulaText ?: defaultFormula

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isImmersiveFullscreen) stageBgColor else palette.bg)
        ) {
            // Canvas stays mounted at full size across Focus Mode toggles (zero relayout).
            canvasComposable(Modifier.fillMaxSize())
            if (USE_DOCKABLE_TOOL_MENU) {
                // v3.6.10 G4 + v3.6.15 G2: Non-destructive Focus Mode fades chrome via graphicsLayer alpha
                // (zero relayout jank on 60Hz Vivo Y33s; leaf-scoped state).
                CanvasFocusChrome(
                    isStrokeActive = isImmersiveFullscreen || activeSingleDragId != null,
                    dimmedAlpha = if (isImmersiveFullscreen) 0f else 0.08f,
                    modifier = Modifier.fillMaxSize()
                ) {
                    val quickToolsInteractive = LocalFocusChromeInteractive.current
                    DockableActiveToolMenu(
                        modifier = Modifier.fillMaxSize(),
                        initialEdge = DockEdge.BOTTOM,
                        isHighTierGpu = isHighTierGpu
                    ) {
                        val quickTools = listOf(
                            WhiteboardTool.PEN to "Pen",
                            WhiteboardTool.HIGHLIGHTER to "Hi",
                            WhiteboardTool.TAPE to "Tape",
                            WhiteboardTool.LASSO to "Sel",
                            WhiteboardTool.ERASER to "Era"
                        )
                        quickTools.forEach { (tool, label) ->
                            val selected = wbState.tool == tool
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) palette.primaryDim else palette.surface1,
                                border = BorderStroke(1.dp, if (selected) palette.primaryBright else palette.border),
                                modifier = Modifier.clickable(enabled = quickToolsInteractive) { onSelectTool(tool) }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) palette.primaryBright else palette.textSecondary,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
            if ((formulaStripExpanded || activeDockFlyout != EditorFlyout.NONE) && toolbarInteractive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            formulaStripExpanded = false
                            activeDockFlyout = EditorFlyout.NONE
                        }
                )
            }
            CompositionLocalProvider(
                LocalFocusChromeInteractive provides toolbarInteractive,
                LocalIsHighTierGpu provides isHighTierGpu
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = Motion.SPACE_4, vertical = Dimens.space1)
                        .graphicsLayer { alpha = toolbarAlpha }
                        .semantics {
                            if (hideToolbarA11y) {
                                hideFromAccessibility()
                            }
                        },
                    verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
                ) {
                    // G1.2 — Single compact ~48dp editor top bar (replaces global topbar + stacked page nav card + power bar)
                    CompactEditorTopBar(
                        chromeEnabled = toolbarInteractive,
                        title = uiState.activeDeck?.title ?: uiState.selectedFolder,
                pageNum = pageNum,
                pageCount = pageCount,
                isInfiniteBoard = isInfiniteBoard,
                zoomScale = wbState.zoomScale,
                canUndo = wbState.canUndo || lassoPreviewColorArgb != null,
                canRedo = wbState.canRedo,
                syncStatusLabel = NotesPowerSync.statusLabel(uiState.syncStatus),
                palmGuardEnabled = palmGuardEnabled,
                gridModeLabel = wbState.gridMode.label,
                showTabStrip = showTabStrip,
                showResetZoom = wbState.zoomScale != 1f || wbState.panOffsetX != 0f || wbState.panOffsetY != 0f,
                isExportingPdf = isExportingPdf,
                applyStatusBarsPadding = !isLandscape,
                onBack = onNavigateBackInShelf,
                onRenameClick = { showRenameNotebookDialog = true },
                onToggleTabs = { showTabStrip = !showTabStrip },
                onOpenPageGrid = { showPageGridDialog = true },
                onPrevPage = onPrevPage,
                onNextPage = onNextPage,
                onAddPage = onAddPage,
                onResetZoom = onResetZoom,
                onFitPage = onResetZoom,
                onSummarizeNote = handleSummarizeNote,
                onInsertFormula = { showNewFormulaDialog = true },
                onInsertDiagram = { showDiagramBrowser = true },
                onUndo = handleStudioUndo,
                onUndoToLastSave = handleStudioUndoToLastSave,
                onRedo = handleStudioRedo,
                onPresent = { showPresentation = true },
                onVersionHistory = {
                    versionHistorySnapshots = attachedVm?.getActivePageSnapshots().orEmpty()
                    previewSnapshot = null
                    showVersionHistoryDialog = true
                },
                onAudio = { showAudioPanel = true },
                onScan = { showDocScan = true },
                onMergeCloud = { attachedVm?.retrySyncNow() },
                onTogglePalmGuard = onTogglePalmGuard,
                onToggleRoughSheet = { showRoughSheetDrawer = !showRoughSheetDrawer },
                onEnterFullscreen = { onToggleImmersiveFullscreen(true) },
                onOpenSettings = { setNotebookSettingsVisible(true) },
                onSearchNotes = {
                    noteSearchQuery = ""
                    showNoteSearchDialog = true
                },
                onImportPdf = { pdfPicker.launch(arrayOf("application/pdf")) },
                onExportPdf = { exportCurrentNotePdf() },
                onSharePdf = { exportAndSharePdf() },
                onAddToSheet = { showEditPinnedFormulaDialog = true },
                onAddToSensei = {
                    onNavigateRoute("study", uiState.activeDeck?.title ?: uiState.selectedFolder, uiState.activeDeck?.id)
                },
                onOcrExtract = {
                    val photoUri = wbState.personalStrokes.lastOrNull { it.shape == "photo" && it.imageUri.isNotBlank() }?.imageUri
                    if (photoUri != null) {
                        attachedVm?.recognizeDppImageOcr(photoUri)
                    } else {
                        Toast.makeText(context, "Import a DPP PDF or photo first", Toast.LENGTH_SHORT).show()
                    }
                },
                onPlotFunction = { showPlotterDialog = true },
                onMindMap = {
                    val existingTexts = wbState.personalStrokes.filter { it.shape == "text" && it.text.isNotBlank() }.map { it.text }
                    if (mindMapHubInput.isBlank()) mindMapHubInput = uiState.selectedFolder
                    if (mindMapBranchesInput.isBlank() && existingTexts.isNotEmpty()) {
                        mindMapBranchesInput = existingTexts.take(6).joinToString("\n")
                    }
                    showMindMapDialog = true
                },
                onToggleRecallView = onToggleRecallView,
                recallViewEnabled = recallViewEnabled,
                onFlashcards = handleGenerateFlashcards,
                onAddTextBox = { showTextDialog = true },
                onAttachPhoto = { photoPicker.launch("image/*") },
                onInsertImageOrOcr = { showPhotoOcrSourceDialog = true },
                savePulseCount = uiState.savePulseCount,
                onSnapShape = onSnapShape,
                onInkToText = { onRecognizeInk(canvasSize.width.toFloat(), canvasSize.height.toFloat()) },
                onOpenPaperGrid = { showPaperGridDialog = true },
                onClearPage = {
                    selectedStrokeId = null
                    lassoSelectedIds = emptySet()
                    lassoPreviewColorArgb = null
                    showLassoMistakePicker = false
                    onClear()
                }
            )

            notebookTabStripComposable()

            // G1.3 — Unified icon-first tool dock with flyouts above dock (Palm Guard & Dot Grid moved out of permanent row)
            UnifiedEditorToolDock(
                chromeEnabled = toolbarInteractive,
                activeTool = wbState.tool,
                penStyle = wbState.penStyle,
                eraserMode = wbState.eraserMode,
                selectedColorArgb = wbState.selectedColorArgb,
                paletteColors = paletteColors,
                customSwatches = wbState.customColorSwatches,
                strokeThickness = wbState.strokeThickness,
                smartInkEnabled = smartInkEnabled,
                gridMode = wbState.gridMode,
                paperBgColor = paperBgColor,
                activeFlyout = activeDockFlyout,
                onSetFlyout = { activeDockFlyout = it },
                onSelectTool = onSelectTool,
                onSelectColor = onSelectColor,
                onOpenCustomColor = { showCustomColorDialog = true },
                onSelectPenStyle = { style -> attachedVm?.setPenStyle(style) },
                onSelectEraserMode = { mode -> attachedVm?.setEraserMode(mode) },
                onChangeThickness = { t ->
                    if (attachedVm != null) attachedVm.setStrokeThickness(t) else onCycleThickness()
                },
                onOpenSizeSlider = { showSizeSliderPopover = !showSizeSliderPopover },
                onToggleSmartInk = { enabled ->
                    onUpdateNotebookPreferences(uiState.notebookPreferences.copy(smartInkRefinement = enabled))
                },
                onOpenPaperDialog = { showPaperGridDialog = true },
                onInsertFormula = { showNewFormulaDialog = true },
                onInsertText = { showTextDialog = true },
                onInsertImageOrOcr = { showPhotoOcrSourceDialog = true },
                onInsertAudio = { showAudioPanel = true },
                onInsertPdf = { pdfPicker.launch(arrayOf("application/pdf")) },
                onInsertScratchpad = { showRoughSheetDrawer = true },
                onInsertDiagram = { showDiagramBrowser = true },
                onInsertPlot = { showPlotterDialog = true },
                onInsertMindMap = {
                    val existingTexts = wbState.personalStrokes.filter { it.shape == "text" && it.text.isNotBlank() }.map { it.text }
                    if (mindMapHubInput.isBlank()) mindMapHubInput = uiState.selectedFolder
                    if (mindMapBranchesInput.isBlank() && existingTexts.isNotEmpty()) {
                        mindMapBranchesInput = existingTexts.take(6).joinToString("\n")
                    }
                    showMindMapDialog = true
                }
            )

            ContinuousStrokeWidthPopover(
                visible = showSizeSliderPopover,
                thickness = wbState.strokeThickness,
                colorArgb = wbState.selectedColorArgb,
                penStyle = wbState.penStyle,
                onThicknessChange = { attachedVm?.setStrokeThickness(it) },
                onDismiss = { showSizeSliderPopover = false }
            )

            // G2.1 — Sleek collapsible formula capsule (tap expands, tap outside collapses)
            CollapsibleFormulaCapsule(
                formulaText = stripText,
                expanded = formulaStripExpanded,
                onToggleExpanded = { formulaStripExpanded = !formulaStripExpanded },
                onCollapse = { formulaStripExpanded = false },
                onEdit = { showEditPinnedFormulaDialog = true },
                chromeEnabled = toolbarInteractive
            )
                }
            }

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
                            .padding(Motion.SPACE_4)
                            .clip(RoundedCornerShape(Dimens.radiusMd))
                            .background(palette.surface.copy(alpha = 0.96f))
                            .border(1.5.dp, AmberStreak.copy(alpha = 0.65f), RoundedCornerShape(Dimens.radiusMd))
                            .padding(Dimens.space2),
                        verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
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
                            Row(horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CrimsonAlert,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(Dimens.radiusXs))
                                        .hapticClickable {
                                            roughSheetStrokes.clear()
                                            roughSheetActivePts.clear()
                                        }
                                        .padding(horizontal = Motion.SPACE_4, vertical = 2.dp)
                                )
                                IconButton(onClick = { showRoughSheetDrawer = false }, modifier = Modifier.size(24.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close Rough Sheet", tint = palette.textSecondary, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                        val scratchpadColors = (paletteColors + listOf(0xFF38BDF8L, 0xFFFF6B6BL, 0xFFFFD166L, 0xFF34D399L)).distinct().take(4)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.nb_ink_label), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            scratchpadColors.forEach { argb ->
                                val selected = roughSheetColor == argb
                                Box(
                                    modifier = Modifier
                                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .hapticClickable { roughSheetColor = argb },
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
                                .clip(RoundedCornerShape(Dimens.radiusSm))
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
            AnimatedVisibility(
                visible = showTabletOnlyTools && zoomWindowEnabled && !zoomWindowMinimized,
                enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)) + expandVertically(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)),
                exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) + shrinkVertically(spring(stiffness = Spring.StiffnessMedium)),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                zoomDockComposable(Modifier.fillMaxWidth().fillMaxHeight(0.28f))
            }
        }
    }
            }
            }
        }
    }
    }

    AnimatedVisibility(
        visible = uiState.isDeckSwitching,
        enter = fadeIn(animationSpec = tween(if (shelfReducedMotion) 0 else Motion.FAST_MS)),
        exit = fadeOut(animationSpec = tween(if (shelfReducedMotion) 0 else Motion.FAST_MS))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                .semantics {
                    liveRegion = LiveRegionMode.Polite
                    stateDescription = "Loading notebook"
                },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(Dimens.radiusLg),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = uiState.switchingDeckTitle?.let { "Opening $it…" } ?: "Opening notebook…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }

    if (showNoteSearchDialog) {
        var searchKindFilter by remember { mutableStateOf<String?>(null) }
        var searchTagFilter by remember { mutableStateOf<String?>(null) }
        var filteredResults by remember(noteSearchResults) { mutableStateOf(noteSearchResults) }
        val allSearchTags = remember(uiState.decks) { TagFilterLogic.collectAllTags(uiState.decks) }
        LaunchedEffect(noteSearchResults, noteSearchQuery, noteSearchCurrentOnly, searchKindFilter, searchTagFilter, uiState.activeDeck?.id) {
            val f = app.omkar.lockedin.nativeui.ink.NoteSearchFilters(
                tag = searchTagFilter,
                kind = searchKindFilter
            )
            val vm = attachedVm
            if ((searchKindFilter != null || searchTagFilter != null) && vm != null) {
                val deckId = uiState.activeDeck?.id
                filteredResults = vm.searchNotes(
                    query = noteSearchQuery,
                    deckId = if (noteSearchCurrentOnly) deckId else null,
                    filters = f
                )
                noteSearchIndexVersion = vm.searchIndexVersion()
            } else {
                filteredResults = noteSearchResults
            }
        }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showNoteSearchDialog = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.notes_search_title))
                    Text(
                        text = "idx v$noteSearchIndexVersion",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val hasDeck = uiState.activeDeck != null
                        if (hasDeck) {
                            FilterChip(
                                selected = noteSearchCurrentOnly,
                                onClick = { noteSearchCurrentOnly = true },
                                label = { Text("This notebook", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        FilterChip(
                            selected = !noteSearchCurrentOnly || !hasDeck,
                            onClick = { noteSearchCurrentOnly = false },
                            label = { Text("All notebooks", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            null to "All",
                            "body" to "Body",
                            "transcript" to "Transcript",
                            "pdf" to "PDF",
                            "hwr" to "HWR",
                            "tag" to "Tag"
                        ).forEach { (kindVal, label) ->
                            FilterChip(
                                selected = searchKindFilter == kindVal,
                                onClick = { searchKindFilter = kindVal },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    if (allSearchTags.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            allSearchTags.take(8).forEach { tag ->
                                FilterChip(
                                    selected = searchTagFilter == tag,
                                    onClick = { searchTagFilter = if (searchTagFilter == tag) null else tag },
                                    label = { Text("#$tag", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = noteSearchQuery,
                        onValueChange = { noteSearchQuery = it },
                        placeholder = { Text(stringResource(R.string.notes_search_placeholder)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (uiState.isSearchIndexing) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.semantics {
                                liveRegion = LiveRegionMode.Polite
                            }
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Indexing notes...",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                    if (filteredResults.isEmpty()) {
                        val hasActiveQueryOrFilter = noteSearchQuery.isNotBlank() || searchKindFilter != null || searchTagFilter != null
                        ActionableEmptyState(
                            title = if (hasActiveQueryOrFilter) "No matching notes found" else "Ready to search your notes",
                            body = if (hasActiveQueryOrFilter) {
                                "No indexed pages matched \"${noteSearchQuery.ifBlank { "the selected filters" }}\". Try fewer keywords or clear active filters to search all unlocked notebooks."
                            } else {
                                "Type a keyword, formula, or tag to search unlocked pages instantaneously offline."
                            },
                            actionLabel = if (hasActiveQueryOrFilter) "Clear Filters" else "Search all notebooks",
                            onAction = {
                                if (hasActiveQueryOrFilter) {
                                    noteSearchQuery = ""
                                    searchKindFilter = null
                                    searchTagFilter = null
                                    noteSearchCurrentOnly = false
                                } else {
                                    noteSearchCurrentOnly = false
                                }
                            }
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            filteredResults.take(8).forEach { result ->
                                Surface(
                                    onClick = {
                                        showNoteSearchDialog = false
                                        if (attachedVm != null) {
                                            attachedVm.openNotebookDeckAtPage(result.deckId, result.pageIndex)
                                        } else {
                                            pendingSearchDeckJump = DeckJumpCoordinator.DeckJumpTarget(result.deckId, result.pageIndex)
                                            onOpenDeckAtPage(result.deckId, result.pageIndex)
                                        }
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = palette.surface1,
                                    border = BorderStroke(1.dp, palette.border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .semantics {
                                            role = Role.Button
                                            contentDescription = if (result.isLocked) {
                                                "Open locked note, page ${result.pageNumber}"
                                            } else {
                                                "Open ${result.title.ifBlank { "Untitled" }}, page ${result.pageNumber}"
                                            }
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text(
                                            text = if (result.isLocked) {
                                                "Locked note • Page ${result.pageNumber}"
                                            } else {
                                                "${result.title.ifBlank { "Untitled" }} • Page ${result.pageNumber} (${result.matchedField})"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.textPrimary
                                        )
                                        val displaySnippet = result.contextSnippet.ifBlank { result.snippet }
                                        if (!result.isLocked && displaySnippet.isNotBlank()) {
                                            val marked = app.omkar.lockedin.data.search.NoteSearchFts5Store.highlightSnippet(displaySnippet, noteSearchQuery)
                                            val annotated = buildAnnotatedString {
                                                var cursor = 0
                                                val markRegex = Regex("""<mark>(.*?)</mark>""")
                                                for (m in markRegex.findAll(marked)) {
                                                    if (m.range.first > cursor) append(marked.substring(cursor, m.range.first))
                                                    withStyle(SpanStyle(color = palette.primaryBright, fontWeight = FontWeight.Bold)) {
                                                        append(m.groupValues[1])
                                                    }
                                                    cursor = m.range.last + 1
                                                }
                                                if (cursor < marked.length) append(marked.substring(cursor))
                                            }
                                            Text(
                                                text = annotated,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNoteSearchDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }

    if (showVersionHistoryDialog) {
        val dateFormat = remember { java.text.SimpleDateFormat("MMM d, HH:mm:ss", java.util.Locale.getDefault()) }
        val selectedSnap = previewSnapshot
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {
                previewSnapshot = null
                showVersionHistoryDialog = false
            },
            title = {
                Text(
                    stringResource(
                        if (selectedSnap == null) R.string.notes_version_history
                        else R.string.notes_restore_confirm_title
                    )
                )
            },
            text = {
                if (selectedSnap == null) {
                    if (versionHistorySnapshots.isEmpty()) {
                        Text(stringResource(R.string.notes_version_history_empty))
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            versionHistorySnapshots.forEach { snap ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.surface1,
                                    border = BorderStroke(1.dp, palette.border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .hapticClickable { previewSnapshot = snap }
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = dateFormat.format(java.util.Date(snap.timestampMs)),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = snap.previewText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary,
                                            maxLines = 2
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = dateFormat.format(java.util.Date(selectedSnap.timestampMs)),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = palette.surface1,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = selectedSnap.previewText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.notes_restore_confirm_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            },
            confirmButton = {
                if (selectedSnap != null) {
                    TextButton(onClick = {
                        val restored = attachedVm?.restoreActivePageSnapshot(selectedSnap.timestampMs) == true
                        previewSnapshot = null
                        showVersionHistoryDialog = false
                        if (restored) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.notes_version_restored),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }) {
                        Text(stringResource(R.string.notes_restore_action))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    if (selectedSnap != null) previewSnapshot = null
                    else showVersionHistoryDialog = false
                }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }

    if (showCreateNotebookDialog) {
        val defaultPrimaryArgb = palette.primary.toArgb().toLong() and 0xFFFFFFFFL
        val defaultBrightArgb = palette.primaryBright.toArgb().toLong() and 0xFFFFFFFFL
        val defaultDimArgb = palette.primaryDim.toArgb().toLong() and 0xFFFFFFFFL
        var nbTitle by remember { mutableStateOf("") }
        var nbAccent by remember { mutableLongStateOf(defaultPrimaryArgb) }
        var nbFormat by remember { mutableStateOf(NotebookCanvasFormat.A4_PORTRAIT) }
        var nbGrid by remember { mutableStateOf(uiState.notebookPreferences.defaultGridMode) }
        var nbSmartInk by remember { mutableStateOf(uiState.notebookPreferences.smartInkRefinement) }
        val accentChoices = remember(defaultPrimaryArgb, defaultBrightArgb, defaultDimArgb) {
            app.omkar.lockedin.nativeui.ink.AccentChoices.defaultsFromPalette(
                primaryArgb = defaultPrimaryArgb,
                primaryBrightArgb = defaultBrightArgb,
                primaryDimArgb = defaultDimArgb
            )
        }
        GlassAlertDialog(
            onDismissRequest = { showCreateNotebookDialog = false },
            containerColor = palette.surface,
            title = { Text(stringResource(R.string.nb_new_chapter_notebook), color = palette.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Motion.SPACE_8)
                ) {
                    OutlinedTextField(
                        value = nbTitle,
                        onValueChange = { nbTitle = it.take(48) },
                        label = { Text(stringResource(R.string.nb_title_placeholder)) },
                        singleLine = true,
                        colors = roomFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(stringResource(R.string.nb_cover_accent), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                        accentChoices.forEach { argb ->
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(if (nbAccent == argb) 2.5.dp else 1.dp, if (nbAccent == argb) Color.White else palette.border, CircleShape)
                                    .hapticClickable { nbAccent = argb }
                            )
                        }
                    }
                    Text(stringResource(R.string.nb_canvas_format), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4), verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
                        NotebookCanvasFormat.entries.forEach { fmt ->
                            val active = nbFormat == fmt
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(Dimens.radiusXs))
                                    .background(if (active) LocalLockedInPalette.current.primaryDim else SlateElevated)
                                    .border(1.dp, if (active) LocalLockedInPalette.current.primaryBright else SlateBorder, RoundedCornerShape(Dimens.radiusXs))
                                    .hapticClickable { nbFormat = fmt }
                                    .padding(horizontal = Dimens.space2, vertical = Motion.SPACE_4)
                            ) {
                                Text(fmt.label, style = MaterialTheme.typography.labelSmall, color = if (active) LocalLockedInPalette.current.primaryBright else palette.textPrimary)
                            }
                        }
                    }
                    Text(stringResource(R.string.nb_paper_template), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4), verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
                        WhiteboardGridMode.entries.forEach { gm ->
                            val active = nbGrid == gm
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(Dimens.radiusXs))
                                    .background(if (active) EmeraldDim else SlateElevated)
                                    .border(1.dp, if (active) EmeraldFocus else SlateBorder, RoundedCornerShape(Dimens.radiusXs))
                                    .hapticClickable { nbGrid = gm }
                                    .padding(horizontal = Dimens.space2, vertical = Motion.SPACE_4)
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
                        Text(stringResource(R.string.nb_smart_ink), style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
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
                    Text(stringResource(R.string.nb_create))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateNotebookDialog = false }) { Text(stringResource(R.string.nb_cancel)) }
            }
        )
    }

    if (showNotebookSettingsDialog) {
        var prefSmartInk by remember(uiState.notebookPreferences) { mutableStateOf(uiState.notebookPreferences.smartInkRefinement) }
        var prefAutoConvertShapes by remember(uiState.notebookPreferences) { mutableStateOf(uiState.notebookPreferences.autoConvertShapes) }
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
        var settingsSection by rememberSaveable { mutableStateOf("Paper") }

        GlassAlertDialog(
            onDismissRequest = { setNotebookSettingsVisible(false) },
            containerColor = palette.surface,
            title = { Text(stringResource(R.string.nb_settings_title), color = palette.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Motion.SPACE_8)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.space1)) {
                        listOf("Paper", "Pen", "Export").forEach { section ->
                            TextButton(
                                modifier = Modifier.weight(1f),
                                onClick = { settingsSection = section },
                                contentPadding = PaddingValues(horizontal = 3.dp, vertical = 4.dp)
                            ) {
                                Text(section, color = if (settingsSection == section) palette.primaryBright else palette.textSecondary, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                    if (settingsSection == "Pen") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.nb_smart_ink), style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                        Switch(checked = prefSmartInk, onCheckedChange = { prefSmartInk = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = Dimens.space2)) {
                            Text(stringResource(R.string.nb_auto_convert_shapes), style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                            Text(stringResource(R.string.nb_auto_convert_shapes_hint), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                        Switch(checked = prefAutoConvertShapes, onCheckedChange = { prefAutoConvertShapes = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = Dimens.space2)) {
                            Text(stringResource(R.string.nb_auto_solve_math), style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                            Text(stringResource(R.string.nb_auto_solve_hint), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                        Switch(checked = prefAutoSolveMath, onCheckedChange = { prefAutoSolveMath = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.nb_default_palm_guard), style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                        Switch(checked = prefPalmGuard, onCheckedChange = { prefPalmGuard = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = Dimens.space2)) {
                            Text(stringResource(R.string.nb_hands_scroll_only), style = MaterialTheme.typography.bodySmall, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                            Text(stringResource(R.string.nb_hands_scroll_hint), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                        Switch(checked = prefHandsScrollPanOnly, onCheckedChange = { prefHandsScrollPanOnly = it })
                    }
                    // v3.6.4 G1/G2: Spatial Memory Ghost Overlays, Constellation 2D, Smudge & Laser variants
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = Dimens.space2)) {
                            Text("Spatial Ghost Overlays", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                            Text("Show faded related strokes beneath ink", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                        Switch(checked = ghostOverlayEnabled, onCheckedChange = { ghostOverlayEnabled = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = Dimens.space2)) {
                            Text("Smudge tool (non-destructive)", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                            Text("Displace wet ink visually without altering raw strokes", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                        Switch(checked = smudgeModeEnabled, onCheckedChange = { smudgeModeEnabled = it })
                    }
                    Text("Laser pointer style (~900ms fade)", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
                        app.omkar.lockedin.nativeui.ink.LaserVariant.entries.forEach { variant ->
                            val active = laserVariant == variant
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(Dimens.radiusXs))
                                    .background(if (active) LocalLockedInPalette.current.primaryDim else SlateElevated)
                                    .hapticClickable { laserVariant = variant }
                                    .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4)
                            ) {
                                Text(variant.label, style = MaterialTheme.typography.labelSmall, color = if (active) LocalLockedInPalette.current.primaryBright else palette.textPrimary)
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                setNotebookSettingsVisible(false)
                                showConstellation2dDialog = true
                            }
                        ) {
                            Text("Constellation 2D", style = MaterialTheme.typography.labelSmall)
                        }
                        if (smudgeDisplacements.isNotEmpty()) {
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                onClick = { smudgeDisplacements = emptyList() }
                            ) {
                                Text("Clear Smudge", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Text(stringResource(R.string.nb_stylus_primary), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4), verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
                        listOf("Eraser", "Lasso", "Laser", "Pen ↔ Eraser", "Undo").forEach { opt ->
                            val active = prefBarrelPrimary == opt
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(Dimens.radiusXs))
                                    .background(if (active) LocalLockedInPalette.current.primaryDim else SlateElevated)
                                    .hapticClickable { prefBarrelPrimary = opt }
                                    .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4)
                            ) {
                                Text(opt, style = MaterialTheme.typography.labelSmall, color = if (active) LocalLockedInPalette.current.primaryBright else palette.textPrimary)
                            }
                        }
                    }
                    Text(stringResource(R.string.nb_stylus_hold), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4), verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
                        listOf("Lasso", "Eraser", "Laser", "Snap Shape", "None").forEach { opt ->
                            val active = prefBarrelHold == opt
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(Dimens.radiusXs))
                                    .background(if (active) LocalLockedInPalette.current.primaryDim else SlateElevated)
                                    .hapticClickable { prefBarrelHold = opt }
                                    .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4)
                            ) {
                                Text(opt, style = MaterialTheme.typography.labelSmall, color = if (active) LocalLockedInPalette.current.primaryBright else palette.textPrimary)
                            }
                        }
                    }
                    Text(stringResource(R.string.nb_stylus_secondary), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4), verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
                        listOf("Pen ↔ Eraser", "Undo", "Redo", "Eraser", "Lasso").forEach { opt ->
                            val active = prefBarrelSecondary == opt
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(Dimens.radiusXs))
                                    .background(if (active) LocalLockedInPalette.current.primaryDim else SlateElevated)
                                    .hapticClickable { prefBarrelSecondary = opt }
                                    .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4)
                            ) {
                                Text(opt, style = MaterialTheme.typography.labelSmall, color = if (active) LocalLockedInPalette.current.primaryBright else palette.textPrimary)
                            }
                        }
                    }
                    Text(stringResource(R.string.nb_stylus_double_tap), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4), verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
                        listOf("Pen ↔ Eraser", "Undo", "Redo", "Eraser", "Lasso").forEach { opt ->
                            val active = prefBarrelDoubleTap == opt
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(Dimens.radiusXs))
                                    .background(if (active) LocalLockedInPalette.current.primaryDim else SlateElevated)
                                    .hapticClickable { prefBarrelDoubleTap = opt }
                                    .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4)
                            ) {
                                Text(opt, style = MaterialTheme.typography.labelSmall, color = if (active) LocalLockedInPalette.current.primaryBright else palette.textPrimary)
                            }
                        }
                    }
                    Text(stringResource(R.string.nb_stylus_extra), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4), verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
                        listOf("Undo", "Redo", "Zoom Window", "Ink → Text", "Pen ↔ Eraser").forEach { opt ->
                            val active = prefBarrelExtra == opt
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(Dimens.radiusXs))
                                    .background(if (active) LocalLockedInPalette.current.primaryDim else SlateElevated)
                                    .hapticClickable { prefBarrelExtra = opt }
                                    .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4)
                            ) {
                                Text(opt, style = MaterialTheme.typography.labelSmall, color = if (active) LocalLockedInPalette.current.primaryBright else palette.textPrimary)
                            }
                        }
                    }
                    Text(stringResource(R.string.nb_default_stroke_thickness, prefThickness.roundToInt()), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Slider(value = prefThickness, onValueChange = { prefThickness = it.coerceIn(1f, 24f) }, valueRange = 1f..24f)
                    }
                    if (settingsSection == "Paper") {
                    Text(stringResource(R.string.nb_curated_templates), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4), verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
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
                                    .clip(RoundedCornerShape(Dimens.radiusXs))
                                    .background(if (active) LocalLockedInPalette.current.primaryDim else SlateElevated)
                                    .hapticClickable {
                                        prefGrid = tmplGrid
                                        prefPaperBg = tmplColor
                                    }
                                    .padding(horizontal = Dimens.space2, vertical = Motion.SPACE_4)
                            ) {
                                Text(lbl, style = MaterialTheme.typography.labelSmall, color = if (active) LocalLockedInPalette.current.primaryBright else palette.textPrimary)
                            }
                        }
                    }
                    Text(stringResource(R.string.nb_default_grid_mode), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4), verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
                        WhiteboardGridMode.entries.forEach { gm ->
                            val active = prefGrid == gm
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(Dimens.radiusXs))
                                    .background(if (active) EmeraldDim else SlateElevated)
                                    .hapticClickable { prefGrid = gm }
                                    .padding(horizontal = Dimens.space2, vertical = Motion.SPACE_4)
                            ) {
                                Text(gm.label, style = MaterialTheme.typography.labelSmall, color = if (active) EmeraldFocus else palette.textPrimary)
                            }
                        }
                    }
                    Text(stringResource(R.string.nb_default_paper_color), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4), verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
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
                                    .clip(RoundedCornerShape(Dimens.radiusXs))
                                    .background(if (active) LocalLockedInPalette.current.primaryDim else SlateElevated)
                                    .hapticClickable { prefPaperBg = argb }
                                    .padding(horizontal = Dimens.space2, vertical = Motion.SPACE_4)
                            ) {
                                Text(lbl, style = MaterialTheme.typography.labelSmall, color = if (active) LocalLockedInPalette.current.primaryBright else palette.textPrimary)
                            }
                        }
                    }
                    var customPaperHex by remember(prefPaperBg) {
                        mutableStateOf(
                            if (prefPaperBg == 0L) "" else String.format("#%06X", (prefPaperBg and 0xFFFFFFL).toInt())
                        )
                    }
                    val hexClean = customPaperHex.trim().removePrefix("#")
                    val isHexValid = hexClean.isEmpty() || (hexClean.length == 6 && hexClean.toLongOrNull(16) != null)
                    val parsedHexRgb = if (hexClean.length == 6) hexClean.toLongOrNull(16) else null
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(
                                    if (parsedHexRgb != null) Color(0xFF000000L or parsedHexRgb)
                                    else resolvePaperColor(prefPaperBg, palette.surface)
                                )
                                .border(
                                    width = if (!isHexValid) 2.dp else 1.dp,
                                    color = if (!isHexValid) Color(0xFFEF4444) else palette.border,
                                    shape = CircleShape
                                )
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
                            label = { Text(stringResource(R.string.nb_custom_paper_hex), style = LockedInTypography.labelSmall) },
                            placeholder = { Text("e.g. #1a1a2e", style = LockedInTypography.labelSmall) },
                            isError = !isHexValid,
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    }
                    if (settingsSection == "Export") {
                        Text("Note Lock (AES-256-GCM auto-lock)", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        var selectedAutoLock by remember {
                            mutableStateOf(
                                attachedVm?.getNoteAutoLockTimeout()
                                    ?: app.omkar.lockedin.nativeui.security.AutoLockTimeout.FIVE_MIN
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
                            app.omkar.lockedin.nativeui.security.AutoLockTimeout.entries.forEach { t ->
                                val active = selectedAutoLock == t
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(Dimens.radiusXs))
                                        .background(if (active) LocalLockedInPalette.current.primaryDim else SlateElevated)
                                        .hapticClickable {
                                            selectedAutoLock = t
                                            attachedVm?.setNoteAutoLockTimeout(t)
                                        }
                                        .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4)
                                ) {
                                    Text(t.label, style = MaterialTheme.typography.labelSmall, color = if (active) LocalLockedInPalette.current.primaryBright else palette.textPrimary)
                                }
                            }
                        }
                        uiState.activeDeck?.let { currentDeck ->
                            OutlinedButton(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { attachedVm?.setDeckLocked(currentDeck.id, !currentDeck.isLocked) }
                            ) {
                                Text(if (currentDeck.isLocked) "Unlock this note" else "Lock this note (hide from search)")
                            }
                        }
                        Text(stringResource(R.string.nb_export_actions_note), style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                            OutlinedButton(modifier = Modifier.weight(1f), onClick = { pdfPicker.launch(arrayOf("application/pdf")) }) { Text(stringResource(R.string.nb_import_pdf)) }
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
                            autoConvertShapes = prefAutoConvertShapes,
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
                    Text(stringResource(R.string.nb_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { setNotebookSettingsVisible(false) }) { Text(stringResource(R.string.nb_cancel)) }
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
            currentCanvasFormat = uiState.activeDeck?.canvasFormat,
            onSelectCanvasFormat = { fmt ->
                if (attachedVm != null) attachedVm.setCanvasFormat(fmt) else onSetCanvasFormat(fmt)
            },
            onDismiss = { showPaperGridDialog = false }
        )
    }

    if (showRenameNotebookDialog) {
        var renameInput by remember(uiState.activeDeck?.id, uiState.activeDeck?.title) {
            mutableStateOf(uiState.activeDeck?.title.orEmpty())
        }
        GlassAlertDialog(
            onDismissRequest = { showRenameNotebookDialog = false },
            containerColor = palette.surface,
            title = { Text("Rename notebook", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("Title") },
                    singleLine = true,
                    colors = roomFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    attachedVm?.renameActiveDeck(renameInput)
                    showRenameNotebookDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameNotebookDialog = false }) { Text("Cancel") }
            }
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
        GlassAlertDialog(
            onDismissRequest = { showEditPinnedFormulaDialog = false },
            containerColor = palette.surface,
            title = { Text(stringResource(R.string.nb_pin_formula_title), color = palette.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    OutlinedTextField(
                        value = formulaInput,
                        onValueChange = { formulaInput = it },
                        label = { Text(stringResource(R.string.nb_pin_formula_hint)) },
                        minLines = 2,
                        colors = roomFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(stringResource(R.string.nb_quick_presets, uiState.selectedFolder), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    subjectPresets.forEach { preset ->
                        Text(
                            text = preset,
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalLockedInPalette.current.primaryBright,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(Dimens.radiusXs))
                                .background(SlateElevated)
                                .hapticClickable { formulaInput = preset }
                                .padding(horizontal = Dimens.space2, vertical = Motion.SPACE_4)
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
                    Text(stringResource(R.string.nb_pin))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    onSetPinnedFormula(null)
                    showEditPinnedFormulaDialog = false
                }) { Text(stringResource(R.string.nb_reset_default)) }
            }
        )
    }

    val ocrText = uiState.ocrExtractedText
    if (ocrText != null) {
        var editableOcr by remember(ocrText) { mutableStateOf(ocrText) }
        GlassAlertDialog(
            onDismissRequest = { attachedVm?.clearOcrExtractedText() },
            containerColor = palette.surface,
            title = { Text(stringResource(R.string.nb_ocr_result_title), color = palette.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    OutlinedTextField(
                        value = editableOcr,
                        onValueChange = { editableOcr = it },
                        minLines = 4,
                        maxLines = 8,
                        colors = roomFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                        TextButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.nb_ocr_text_label), editableOcr))
                            Toast.makeText(context, "Copied OCR text", Toast.LENGTH_SHORT).show()
                        }) { Text(stringResource(R.string.nb_copy)) }
                        TextButton(onClick = {
                            val md = app.omkar.lockedin.nativeui.ink.MultiLangOcrEngine.formatAsMarkdownSection(editableOcr)
                            onCommitText(0.08f, 0.16f, md)
                            attachedVm?.clearOcrExtractedText()
                        }) { Text("OCR → notes") }
                        TextButton(onClick = {
                            onSetPinnedFormula(editableOcr.replace('\n', ' ').take(140))
                            formulaStripExpanded = true
                            attachedVm?.clearOcrExtractedText()
                        }) { Text(stringResource(R.string.nb_pin_to_strip)) }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCommitText(0.08f, 0.16f, editableOcr)
                    attachedVm?.clearOcrExtractedText()
                }) {
                    Text(stringResource(R.string.nb_place_on_page))
                }
            },
            dismissButton = {
                TextButton(onClick = { attachedVm?.clearOcrExtractedText() }) { Text(stringResource(R.string.nb_close)) }
            }
        )
    }


    if (showSenseiModelDialog) {
        app.omkar.lockedin.nativeui.ui.settings.SenseiModelSettingsDialog(
            palette = palette,
            onDismiss = { showSenseiModelDialog = false }
        )
    }
    if (showOfflineSummaryDialog) {
        val loadPresetForKey: (String) -> Unit = { key ->
            activeStudioPresetKey = key
            val activePage = uiState.activeDeck?.activePage
            val noteText = NotebookEditorChromeLogic.extractNoteTextForSummary(activePage)
            val noteTitle = uiState.activeDeck?.title ?: uiState.selectedFolder
            if (key == "summary") {
                isStudioPresetOutdated = false
                offlineSummaryText = runCatching {
                    app.omkar.lockedin.nativeui.study.OfflineStudyEngine.localSummary(noteText)
                }.getOrDefault(noteText.ifBlank { "Add some writing or a text block to summarize." })
            } else {
                val kind = app.omkar.lockedin.nativeui.study.StudioPresetKind.fromKey(key)
                    ?: app.omkar.lockedin.nativeui.study.StudioPresetKind.STRUCTURED
                val currentHash = app.omkar.lockedin.nativeui.study.StudioPresetsEngine.computeSourceHash(noteText)
                val existing = activePage?.studioOutputs?.get(kind.key)
                if (existing != null) {
                    offlineSummaryText = existing.markdown
                    isStudioPresetOutdated = existing.isOutdated(currentHash)
                } else {
                    val generated = app.omkar.lockedin.nativeui.study.StudioPresetsEngine.generateOffline(
                        kind = kind,
                        sourceText = noteText,
                        title = noteTitle
                    )
                    offlineSummaryText = generated.markdown
                    isStudioPresetOutdated = false
                    attachedVm?.saveStudioPresetOutput(generated)
                }
            }
        }
        val activeStoredPreset = uiState.activeDeck?.activePage?.studioOutputs?.get(activeStudioPresetKey)
        OfflineSummaryDialog(
            summaryMarkdown = offlineSummaryText,
            hasByok = offlineSummaryHasByok,
            activePresetKey = activeStudioPresetKey,
            isPresetOutdated = isStudioPresetOutdated,
            canRevertPreset = activeStoredPreset?.canRevert == true,
            onRevertPreset = activeStoredPreset?.takeIf { it.canRevert }?.let { prev ->
                {
                    val reverted = prev.revertToPrevious()
                    offlineSummaryText = reverted.markdown
                    val noteText = NotebookEditorChromeLogic.extractNoteTextForSummary(uiState.activeDeck?.activePage)
                    isStudioPresetOutdated = reverted.isOutdated(
                        app.omkar.lockedin.nativeui.study.StudioPresetsEngine.computeSourceHash(noteText)
                    )
                    attachedVm?.saveStudioPresetOutput(reverted)
                }
            },
            onSelectPreset = loadPresetForKey,
            onCopy = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Summary", offlineSummaryText))
                Toast.makeText(context, "Copied summary", Toast.LENGTH_SHORT).show()
            },
            onInsertAsTextBlock = {
                onCommitText(0.08f, 0.14f, offlineSummaryText)
                showOfflineSummaryDialog = false
                Toast.makeText(context, "Inserted onto page", Toast.LENGTH_SHORT).show()
            },
            onRegenerate = {
                val activePage = uiState.activeDeck?.activePage
                val noteText = NotebookEditorChromeLogic.extractNoteTextForSummary(activePage)
                val noteTitle = uiState.activeDeck?.title ?: uiState.selectedFolder
                if (activeStudioPresetKey == "summary") {
                    runOfflineSummary(noteText)
                    isStudioPresetOutdated = false
                } else {
                    val kind = app.omkar.lockedin.nativeui.study.StudioPresetKind.fromKey(activeStudioPresetKey)
                        ?: app.omkar.lockedin.nativeui.study.StudioPresetKind.STRUCTURED
                    val generated = app.omkar.lockedin.nativeui.study.StudioPresetsEngine.generateOffline(
                        kind = kind,
                        sourceText = noteText,
                        title = noteTitle,
                        previous = activePage?.studioOutputs?.get(kind.key)
                    )
                    offlineSummaryText = generated.markdown
                    isStudioPresetOutdated = false
                    attachedVm?.saveStudioPresetOutput(generated)
                }
            },
            onOpenAiSettings = {
                showOfflineSummaryDialog = false
                onOpenAiSettings()
            },
            onUseSensei = if (offlineSummaryHasByok && offlineSummaryPrompt.isNotBlank()) {
                {
                    showOfflineSummaryDialog = false
                    onSummarizeWithSensei(offlineSummaryPrompt)
                }
            } else null,
            onDismiss = {
                activeStudioPresetKey = "summary"
                isStudioPresetOutdated = false
                showOfflineSummaryDialog = false
            }
        )
    }

    if (showConstellation2dDialog) {
        val db = (context.applicationContext as? app.omkar.lockedin.Application)?.getContainer()?.database
        Constellation2dOverlayDialog(
            graph = constellation2dGraph,
            syllabusNodeDao = db?.syllabusNodeDao(),
            mistakeDnaDao = db?.mistakeDnaDao(),
            onOpenNote = { deckId ->
                showConstellation2dDialog = false
                val target = uiState.decks.firstOrNull { it.id == deckId }
                if (target != null) {
                    attachedVm?.openNotebookDeck(target)
                }
            },
            onDismiss = { showConstellation2dDialog = false }
        )
    }

    if (showSummarizeByokDialog) {
        GlassAlertDialog(
            onDismissRequest = { showSummarizeByokDialog = false },
            containerColor = palette.surface,
            title = {
                Text("Summarize Note", color = palette.textPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Choose Sensei (BYOK AI) for structured exam notes, or generate an instant offline extractive summary with no network.",
                    color = palette.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSummarizeByokDialog = false
                    if (offlineSummaryHasByok && offlineSummaryPrompt.isNotBlank()) {
                        onSummarizeWithSensei(offlineSummaryPrompt)
                    } else {
                        onOpenAiSettings()
                    }
                }) {
                    Text(
                        if (offlineSummaryHasByok) "Summarize with Sensei" else "Open AI Settings",
                        color = palette.primaryBright,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSummarizeByokDialog = false
                    val noteText = NotebookEditorChromeLogic.extractNoteTextForSummary(uiState.activeDeck?.activePage)
                    runOfflineSummary(noteText)
                }) {
                    Text("Use offline (no network)", color = palette.textSecondary)
                }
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
                    .clip(RoundedCornerShape(Dimens.radiusLg))
                    .background(palette.surface)
                    .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusLg))
                    .padding(Motion.SPACE_12),
                verticalArrangement = Arrangement.spacedBy(Motion.SPACE_8)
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
                    horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    uiState.folders.forEach { folder ->
                        val active = folder == uiState.selectedFolder
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (active) LocalLockedInPalette.current.primaryDim else SlateElevated)
                                .border(1.dp, if (active) LocalLockedInPalette.current.primaryBright else SlateBorder, RoundedCornerShape(50))
                                .hapticClickable { onSelectFolder(folder) }
                                .padding(horizontal = Motion.SPACE_8, vertical = Dimens.space1)
                        ) {
                            Text(
                                text = folder,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) LocalLockedInPalette.current.primaryBright else palette.textSecondary,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(EmeraldDim.copy(alpha = 0.45f))
                            .border(1.dp, EmeraldFocus.copy(alpha = 0.6f), RoundedCornerShape(50))
                            .hapticClickable {
                                showPageGridDialog = false
                                showNewFolderDialog = true
                            }
                            .padding(horizontal = Motion.SPACE_8, vertical = Dimens.space1)
                    ) {
                        Text(stringResource(R.string.nb_plus_folder), style = MaterialTheme.typography.labelSmall, color = EmeraldFocus, fontWeight = FontWeight.Bold)
                    }
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(if (isLandscape) 3 else 2),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_8),
                    verticalArrangement = Arrangement.spacedBy(Motion.SPACE_8)
                ) {
                    gridItemsIndexed(
                        items = deck.pages,
                        key = { _, p -> p.pageId },
                        contentType = { _, _ -> "page_grid_tile" }
                    ) { idx, page ->
                        val isCurrent = idx == deck.safePageIndex
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(Dimens.radiusMd))
                                .background(palette.bg)
                                .border(
                                    width = if (isCurrent) 2.dp else 1.dp,
                                    color = if (isCurrent) palette.primaryBright else palette.border,
                                    shape = RoundedCornerShape(Dimens.radiusMd)
                                )
                                .combinedClickable(
                                    onClick = {
                                        onJumpToPage(idx)
                                        showPageGridDialog = false
                                    },
                                    onLongClick = {
                                        templateTargetPageIndex = idx
                                    }
                                )
                                .padding(Dimens.space2),
                            verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(108.dp)
                                    .clip(RoundedCornerShape(Dimens.radiusXs))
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
                                    text = if (page.template != "BLANK") "P${idx + 1} · ${page.template.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }}" else "P${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isCurrent) palette.primaryBright else palette.textSecondary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(Dimens.space1)
                                        .clip(RoundedCornerShape(Dimens.radiusXs))
                                        .background(palette.surface.copy(alpha = 0.88f))
                                        .padding(horizontal = Motion.SPACE_4, vertical = 2.dp)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "◀",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (idx > 0) palette.textPrimary else TextMuted,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(Dimens.radiusXs))
                                        .clickable(enabled = idx > 0) { onMovePage(idx, idx - 1) }
                                        .padding(horizontal = 3.dp, vertical = 3.dp)
                                )
                                Text(
                                    text = "▶",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (idx < deck.pages.lastIndex) palette.textPrimary else TextMuted,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(Dimens.radiusXs))
                                        .clickable(enabled = idx < deck.pages.lastIndex) { onMovePage(idx, idx + 1) }
                                        .padding(horizontal = 3.dp, vertical = 3.dp)
                                )
                                Text(
                                    text = "Dup",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LocalLockedInPalette.current.primaryBright,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(Dimens.radiusXs))
                                        .hapticClickable { onDuplicatePage(idx) }
                                        .padding(horizontal = Motion.SPACE_4, vertical = 3.dp)
                                )
                                Text(
                                    text = "+After",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldFocus,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(Dimens.radiusXs))
                                        .hapticClickable { onInsertPageAfter(idx) }
                                        .padding(horizontal = Motion.SPACE_4, vertical = 3.dp)
                                )
                                Text(
                                    text = "Del",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (deck.pages.size > 1) CrimsonAlert else TextMuted,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(Dimens.radiusXs))
                                        .clickable(enabled = deck.pages.size > 1) {
                                            if (page.strokes.isNotEmpty() || page.extraBlocks.isNotEmpty()) {
                                                pendingDeletePageIndex = idx
                                            } else {
                                                onDeletePage(idx)
                                            }
                                        }
                                        .padding(horizontal = Motion.SPACE_4, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeletePageIndex?.let { delIdx ->
        GlassAlertDialog(
            onDismissRequest = { pendingDeletePageIndex = null },
            containerColor = palette.surface,
            title = { Text("Delete Page ${delIdx + 1}?", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("This page contains ink or blocks. Delete it permanently?", color = palette.textSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeletePageIndex = null
                    onDeletePage(delIdx)
                }) {
                    Text("Delete", color = CrimsonAlert, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePageIndex = null }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }

    templateTargetPageIndex?.let { tplIdx ->
        val currentTpl = deck?.pages?.getOrNull(tplIdx)?.template ?: "BLANK"
        GlassAlertDialog(
            onDismissRequest = { templateTargetPageIndex = null },
            containerColor = palette.surface,
            title = { Text("Change template — Page ${tplIdx + 1}", color = palette.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PageTemplate.entries.forEach { tpl ->
                        val selected = tpl.name.equals(currentTpl, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(Dimens.radiusSm),
                            color = if (selected) palette.primaryDim else palette.surface1,
                            border = BorderStroke(1.dp, if (selected) palette.primaryBright else palette.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .hapticClickable {
                                    onSetPageTemplateAt(tplIdx, tpl.name)
                                    templateTargetPageIndex = null
                                }
                        ) {
                            Text(
                                text = stringResource(tpl.labelResId),
                                color = if (selected) palette.primaryBright else palette.textPrimary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { templateTargetPageIndex = null }) {
                    Text("Close", color = palette.textSecondary)
                }
            }
        )
    }

    if (showNewFolderDialog) {
        GlassAlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text(stringResource(R.string.nb_new_subject_folder)) },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text(stringResource(R.string.nb_folder_name_hint)) },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onCreateFolder(newFolderName)
                    newFolderName = ""
                    showNewFolderDialog = false
                }) { Text(stringResource(R.string.nb_create)) }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text(stringResource(R.string.nb_cancel)) }
            }
        )
    }

    if (showTextDialog) {
        GlassAlertDialog(
            onDismissRequest = { showTextDialog = false },
            title = { Text(stringResource(R.string.nb_add_text_box)) },
            text = {
                OutlinedTextField(
                    value = pendingTextInput,
                    onValueChange = { pendingTextInput = it },
                    label = { Text(stringResource(R.string.nb_note_formula_text)) }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onCommitText(pendingTextNorm.x, pendingTextNorm.y, pendingTextInput)
                    pendingTextInput = ""
                    showTextDialog = false
                }) { Text(stringResource(R.string.nb_place)) }
            },
            dismissButton = {
                TextButton(onClick = { showTextDialog = false }) { Text(stringResource(R.string.nb_cancel)) }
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
        GlassAlertDialog(
            onDismissRequest = { showMindMapDialog = false },
            title = { Text(stringResource(R.string.nb_spider_mind_map)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                    OutlinedTextField(
                        value = mindMapHubInput,
                        onValueChange = { mindMapHubInput = it },
                        label = { Text(stringResource(R.string.nb_central_topic)) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = mindMapBranchesInput,
                        onValueChange = { mindMapBranchesInput = it },
                        label = { Text(stringResource(R.string.nb_branches_hint)) },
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
                }) { Text(stringResource(R.string.nb_generate)) }
            },
            dismissButton = {
                TextButton(onClick = { showMindMapDialog = false }) { Text(stringResource(R.string.nb_cancel)) }
            }
        )
    }

    val pdfTargetUri = pendingPdfUri
    if (pdfTargetUri != null && pendingPdfPageCount > 1) {
        val currentPick = (selectedPdfPageInput.toIntOrNull() ?: 1).coerceIn(1, pendingPdfPageCount)
        GlassAlertDialog(
            onDismissRequest = { pendingPdfUri = null },
            title = { Text(stringResource(R.string.nb_import_dpp_page)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Motion.SPACE_8)) {
                    Text(
                        text = "Select page (1 – $pendingPdfPageCount) to attach onto the current dot-grid slide:",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                    ) {
                        TextButton(
                            onClick = { selectedPdfPageInput = (currentPick - 1).coerceAtLeast(1).toString() },
                            enabled = currentPick > 1
                        ) { Text(stringResource(R.string.nb_prev)) }
                        OutlinedTextField(
                            value = selectedPdfPageInput,
                            onValueChange = { v -> selectedPdfPageInput = v.filter { it.isDigit() }.take(4) },
                            label = { Text(stringResource(R.string.nb_page)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { selectedPdfPageInput = (currentPick + 1).coerceAtMost(pendingPdfPageCount).toString() },
                            enabled = currentPick < pendingPdfPageCount
                        ) { Text(stringResource(R.string.nb_next)) }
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
                }) { Text(stringResource(R.string.nb_import_page)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingPdfUri = null }) { Text(stringResource(R.string.nb_cancel)) }
            }
        )
    }
}


@Composable
internal fun DocumentShelfFoldersContent(
    isLandscape: Boolean,
    resumeDeck: NoteDeck?,
    summaries: List<SubjectFolderSummary>,
    paletteColors: List<Long>,
    formatTimestamp: (Long) -> String,
    onNewFolderClick: () -> Unit,
    onResumeDeck: (NoteDeck) -> Unit,
    onOpenFolder: (String) -> Unit,
    @androidx.annotation.VisibleForTesting forcedParallaxRotationX: Float? = null,
    resumeCardModifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .padding(horizontal = Motion.SPACE_12, vertical = Dimens.space3),
        verticalArrangement = Arrangement.spacedBy(Dimens.space3)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isLandscape) Modifier.statusBarsPadding().displayCutoutPadding() else Modifier),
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
                    text = "Subject Notebooks",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space2), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(EmeraldDim.copy(alpha = 0.55f))
                        .border(1.dp, EmeraldFocus.copy(alpha = 0.65f), RoundedCornerShape(50))
                        .hapticClickable { onNewFolderClick() }
                        .padding(horizontal = Dimens.space3, vertical = Motion.SPACE_8)
                ) {
                    Text(stringResource(R.string.nb_new_folder_btn), style = MaterialTheme.typography.labelSmall, color = EmeraldFocus, fontWeight = FontWeight.Bold)
                }
            }
        }

        val folderGridState = rememberLazyGridState()
        val folderReducedMotion = LocalReducedMotion.current
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (isLandscape) 3 else 2),
            state = folderGridState,
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(Dimens.space3),
            verticalArrangement = Arrangement.spacedBy(Dimens.space3)
        ) {
            if (resumeDeck != null) {
                item(key = "continue_last_page_hero", span = { GridItemSpan(maxLineSpan) }) {
                    val accent = Color(resumeDeck.coverAccentArgb)
                    Row(
                        modifier = resumeCardModifier
                            .fillMaxWidth()
                            .tactilePressResistance()
                            .clip(RoundedCornerShape(Dimens.radiusLg))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        accent.copy(alpha = 0.22f),
                                        palette.surface
                                    )
                                )
                            )
                            .border(1.2.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(Dimens.radiusLg))
                            .hapticClickable { onResumeDeck(resumeDeck) }
                            .padding(horizontal = Motion.SPACE_12, vertical = Dimens.space3),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).padding(end = Motion.SPACE_8),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.space3)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(Dimens.radiusSm))
                                    .background(accent.copy(alpha = 0.18f))
                                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusSm)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (resumeDeck.isLocked) Icons.Rounded.Lock else Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = if (resumeDeck.isLocked) "Locked note encrypted" else null, // decorative
                                    tint = accent,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space1)) {
                                Text(
                                    text = if (resumeDeck.isLocked) "Continue Last Page • ${LockedNoteArtifactPolicy.ENCRYPTED_BADGE}" else "Continue Last Page",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = LockedNoteArtifactPolicy.displayTitle(resumeDeck),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
                                ) {
                                    Text(
                                        text = resumeDeck.folderName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(accent.copy(alpha = 0.14f))
                                            .padding(horizontal = Motion.SPACE_8, vertical = 2.dp)
                                    )
                                    Text(
                                        text = if (resumeDeck.isInfiniteCanvas) {
                                            "∞ Board"
                                        } else {
                                            "Page ${resumeDeck.safePageIndex + 1} / ${resumeDeck.pages.size}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                        fontWeight = FontWeight.Medium)
                                    if (resumeDeck.updatedAtMs > 0L) {
                                        Text(
                                            text = "• ${formatTimestamp(resumeDeck.updatedAtMs)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary.copy(alpha = 0.8f),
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
                                .padding(horizontal = Motion.SPACE_8, vertical = Motion.SPACE_4),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.space1)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null, // decorative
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
            gridItemsIndexed(
                items = summaries,
                key = { _, s -> s.name },
                contentType = { _, _ -> "folder_card" }
            ) { idx, summary ->
                val folderAccent = when (summary.name) {
                    "Physics" -> LockedInColors.Sky400
                    "Chemistry" -> LockedInColors.Purple500
                    "Maths" -> LockedInColors.MidnightGoldAccent2
                    "Informatics Practices" -> LockedInColors.Emerald400
                    else -> Color(paletteColors[idx % paletteColors.size])
                }
                Column(
                    modifier = Modifier
                        .graphicsLayer {
                            cameraDistance = DocumentShelfParallaxMath.CAMERA_DISTANCE_DP_FACTOR * this.density
                            if (forcedParallaxRotationX != null) {
                                rotationX = forcedParallaxRotationX
                            } else if (!folderReducedMotion) {
                                val layoutInfo = folderGridState.layoutInfo
                                val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == summary.name }
                                if (itemInfo != null) {
                                    val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) * 0.5f
                                    val itemCenter = itemInfo.offset.y + itemInfo.size.height * 0.5f
                                    rotationX = DocumentShelfParallaxMath.computeRotationX(itemCenter - viewportCenter)
                                } else {
                                    rotationX = 0f
                                }
                            }
                        }
                        .clip(RoundedCornerShape(Dimens.radiusLg))
                        .background(palette.surface)
                        .border(1.dp, folderAccent.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusLg))
                        .hapticClickable { onOpenFolder(summary.name) }
                        .padding(Motion.SPACE_12),
                    verticalArrangement = Arrangement.spacedBy(Motion.SPACE_8)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(folderAccent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Folder, contentDescription = null, tint = folderAccent, modifier = Modifier.size(24.dp)) // decorative
                        }
                        Text(
                            text = "${summary.notebookCount} ${if (summary.notebookCount == 1) "notebook" else "notebooks"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = folderAccent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(folderAccent.copy(alpha = 0.12f))
                                .padding(horizontal = Dimens.space2, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = summary.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (summary.lastEditedMs <= 0L) "empty" else NotesDateFormatter.formatEditedLabel(summary.lastEditedMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

internal enum class StudioGestureMode {
    NONE,
    RULER_ROTATE,
    RULER_DRAG,
    HANDS_PAN,
    VIEWFINDER_DRAG,
    LASSO_GROUP_DRAG,
    SINGLE_ITEM_DRAG,
    INK_DRAW,
    RADIAL_MENU,
    MULTI_TRANSFORM
}

/**
 * v3.5.37 G1: Dedicated leaf composable isolating pending wet-to-dry handoff cleanup
 * so ProNotebookStudio never touches pendingHandoffStrokes snapshot state in a SideEffect.
 */
@Composable
private fun PendingHandoffCleanupEffect(
    pendingHandoffStrokes: androidx.compose.runtime.snapshots.SnapshotStateList<app.omkar.lockedin.nativeui.ink.PendingHandoffEntry>,
    lastBakedStrokeIdsRef: java.util.concurrent.atomic.AtomicReference<Set<String>>,
    lastBakedCountRef: java.util.concurrent.atomic.AtomicInteger
) {
    SideEffect {
        val bakedIds = lastBakedStrokeIdsRef.get()
        val bakedCount = lastBakedCountRef.get()
        if (pendingHandoffStrokes.isNotEmpty()) {
            pendingHandoffStrokes.removeAll { entry ->
                !app.omkar.lockedin.nativeui.ink.PendingStrokeHandoff.shouldKeep(entry, bakedIds, bakedCount)
            }
        }
    }
}

/**
 * v3.5.36 G1: Isolated wet active-ink overlay composable.
 * Reads [readTick] and [isFrontBufferActive] strictly inside the draw phase so
 * pointer moves never recompose ProNotebookStudio, static paper/grid, or InkRenderer.
 */
@Composable
private fun WetInkOverlayCanvas(
    readTick: () -> Int,
    isFrontBufferActive: () -> Boolean,
    livePointsBuffer: List<NormalizedPoint>,
    liveWidthsBuffer: List<Float>,
    panOffsetX: Float,
    panOffsetY: Float,
    zoomScale: Float,
    tool: WhiteboardTool,
    barrelLasso: Boolean,
    selectionMode: app.omkar.lockedin.nativeui.ink.SelectionMode,
    paperBgColor: Color,
    primaryColor: Color,
    primaryBrightColor: Color,
    selectedColorArgb: Long,
    strokeThickness: Float,
    penStyleId: String,
    isInfiniteBoard: Boolean,
    predictionEnabled: Boolean,
    nativePath: android.graphics.Path,
    nativePaint: android.graphics.Paint,
    haloPaint: android.graphics.Paint,
    lassoDashEffect: android.graphics.DashPathEffect,
    strokeDashEffect: android.graphics.DashPathEffect,
    modifier: Modifier = Modifier
) {
    Spacer(
        modifier = modifier.drawWithCache {
            onDrawBehind {
                @Suppress("UNUSED_VARIABLE")
                val activeDrawTick = readTick()
                if (livePointsBuffer.isEmpty() || isFrontBufferActive()) return@onDrawBehind
                val w = size.width
                val h = size.height
                withTransform({
                    translate(left = panOffsetX, top = panOffsetY)
                    scale(scaleX = zoomScale, scaleY = zoomScale, pivot = Offset(w * 0.5f, h * 0.5f))
                }) {
                    val isLasso = tool == WhiteboardTool.LASSO || barrelLasso
                    val isRectMarquee = isLasso && selectionMode == app.omkar.lockedin.nativeui.ink.SelectionMode.RECTANGLE
                    val isHi = !isLasso && tool == WhiteboardTool.HIGHLIGHTER
                    val isEr = !isLasso && tool == WhiteboardTool.ERASER
                    val previewColor = when {
                        isLasso -> primaryBrightColor
                        isEr -> paperBgColor
                        else -> Color(selectedColorArgb)
                    }.copy(alpha = if (isHi) 0.42f else 1f)
                    val previewWidth = when {
                        isEr -> (strokeThickness * 3.0f).coerceIn(10f, 56f)
                        isHi -> (strokeThickness * 2.2f).coerceIn(6f, 48f)
                        else -> strokeThickness
                    }
                    val activeShape = when (tool) {
                        WhiteboardTool.LINE -> "line"
                        WhiteboardTool.DASHED_LINE -> "dashed_line"
                        WhiteboardTool.ARROW -> "arrow"
                        WhiteboardTool.RECTANGLE -> "rectangle"
                        WhiteboardTool.CIRCLE -> "circle"
                        WhiteboardTool.TRIANGLE -> "triangle"
                        WhiteboardTool.ELLIPSE -> "ellipse"
                        WhiteboardTool.CLOZE -> "cloze"
                        WhiteboardTool.TAPE -> "tape"
                        else -> "freehand"
                    }
                    if (isRectMarquee && livePointsBuffer.size >= 2) {
                        val p0 = livePointsBuffer.first()
                        val p1 = livePointsBuffer.last()
                        val left = minOf(p0.x, p1.x) * w
                        val top = minOf(p0.y, p1.y) * h
                        val rectW = (maxOf(p0.x, p1.x) - minOf(p0.x, p1.x)) * w
                        val rectH = (maxOf(p0.y, p1.y) - minOf(p0.y, p1.y)) * h
                        val borderW = (1.5.dp.toPx() / zoomScale.coerceIn(0.5f, 4f)).coerceAtLeast(1f)
                        drawRect(
                            color = primaryColor.copy(alpha = 0.15f),
                            topLeft = Offset(left, top),
                            size = Size(rectW, rectH)
                        )
                        drawRect(
                            color = primaryColor,
                            topLeft = Offset(left, top),
                            size = Size(rectW, rectH),
                            style = Stroke(width = borderW)
                        )
                    } else {
                        drawLiveStrokeZeroAlloc(
                            pts = livePointsBuffer,
                            widths = if (!isLasso && tool == WhiteboardTool.PEN) liveWidthsBuffer else emptyList(),
                            color = previewColor,
                            width = previewWidth,
                            shape = activeShape,
                            isDashed = tool == WhiteboardTool.DASHED_LINE,
                            penStyleId = penStyleId,
                            isLasso = isLasso,
                            canvasW = w,
                            canvasH = h,
                            nativePath = nativePath,
                            nativePaint = nativePaint,
                            haloPaint = haloPaint,
                            lassoDashEffect = lassoDashEffect,
                            strokeDashEffect = strokeDashEffect
                        )
                    }
                    if (activeShape == "freehand" && !isLasso && predictionEnabled) {
                        val predicted = WhiteboardModel.predictStrokePoints(
                            livePointsBuffer,
                            unrestricted = isInfiniteBoard
                        )
                        if (predicted.isNotEmpty()) {
                            drawLiveStrokeZeroAlloc(
                                pts = predicted,
                                widths = emptyList(),
                                color = previewColor,
                                width = previewWidth,
                                shape = "freehand",
                                isDashed = false,
                                penStyleId = penStyleId,
                                isLasso = false,
                                canvasW = w,
                                canvasH = h,
                                nativePath = nativePath,
                                nativePaint = nativePaint,
                                haloPaint = haloPaint,
                                lassoDashEffect = lassoDashEffect,
                                strokeDashEffect = strokeDashEffect
                            )
                        }
                    }
                }
            }
        }
    )
}

/**
 * v3.5.36 G1: Leaf debug overlay isolating liveStrokeTick reads from ProNotebookStudio.
 */
@Composable
private fun LatencyDebugOverlay(
    readTick: () -> Int,
    pointerState: StudioCanvasPointerState,
    modifier: Modifier = Modifier
) {
    @Suppress("UNUSED_VARIABLE")
    val tick = readTick()
    Box(
        modifier = modifier
            .padding(Dimens.space2)
            .clip(RoundedCornerShape(Dimens.radiusXs))
            .background(Color.Black.copy(alpha = 0.65f))
            .padding(horizontal = Dimens.space2, vertical = 4.dp)
    ) {
        Text(
            text = "ink age ${String.format(Locale.US, "%.1f", pointerState.inputAgeEmaMs)} ms EMA • samples ${pointerState.inputAgeSamples} • predict+front-buffer",
            color = Color.White,
            style = LockedInTypography.labelSmall,
            maxLines = 1
        )
    }
}
