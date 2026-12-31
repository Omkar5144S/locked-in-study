package app.omkar.lockedin.nativeui.ui.notebook
import app.omkar.lockedin.core.design.VividTokens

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
import androidx.compose.ui.layout.ContentScale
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
import androidx.core.graphics.createBitmap


internal fun isStylusToolType(toolType: Int): Boolean =
    toolType == MotionEvent.TOOL_TYPE_STYLUS || toolType == MotionEvent.TOOL_TYPE_ERASER

internal fun gridNormalizedStep(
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

internal fun snapPointToGrid(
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

/** R2 Step 4: bounded cover cache so scrolling the library doesn't re-render covers. */
internal object DeckCoverCache {
    private const val MAX_ENTRIES = 48
    private val map = LinkedHashMap<String, ImageBitmap>(MAX_ENTRIES, 0.75f, true)

    @Synchronized
    fun get(key: String): ImageBitmap? = map[key]

    @Synchronized
    fun put(key: String, bmp: ImageBitmap) {
        map[key] = bmp
        while (map.size > MAX_ENTRIES) {
            val eldest = map.keys.first()
            map.remove(eldest)
        }
    }

    /** Clears all cached cover thumbnails for [deckId] (used when a note is locked). */
    @Synchronized
    fun evictDeck(deckId: String) {
        val prefix = "$deckId:"
        val it = map.keys.iterator()
        while (it.hasNext()) {
            if (it.next().startsWith(prefix)) it.remove()
        }
    }
}

/** R2 Step 2 + v3.6.12 G3: generated page-1 cover thumbnail (null for blank or locked notes). */
internal fun generateDeckCover(context: Context, deck: NoteDeck): ImageBitmap? {
    if (!LockedNoteArtifactPolicy.shouldGenerateThumbnail(deck)) {
        DeckCoverCache.evictDeck(deck.id)
        return null
    }
    val cacheKey = "${deck.id}:${deck.updatedAtMs}"
    DeckCoverCache.get(cacheKey)?.let { return it }
    val page = runCatching { NotesStorage.hydrateDeckPage(deck, 0).pages.firstOrNull() }.getOrNull() ?: return null
    val strokes = page.strokes.filterNot { it.isEraser }
    if (strokes.isEmpty()) return null
    val wPx = 240
    val hPx = 150
    val bmp = createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    val bg = if (deck.paperBackgroundArgb != 0L) deck.paperBackgroundArgb else 0xFF0E1420L
    canvas.drawColor(Color(bg).toArgb())
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val path = android.graphics.Path()
    for (s in strokes) {
        if (s.points.isEmpty() || s.shape == "text" || s.shape == "photo") continue
        paint.color = Color(s.colorArgb).toArgb()
        paint.alpha = (s.alpha.coerceIn(0.1f, 1f) * 255f).roundToInt()
        paint.strokeWidth = s.thickness.coerceIn(1f, 24f)
        path.rewind()
        path.moveTo(s.points.first().x * wPx, s.points.first().y * hPx)
        for (i in 1 until s.points.lastIndex) {
            val cx = s.points[i].x * wPx
            val cy = s.points[i].y * hPx
            val midX = (cx + s.points[i + 1].x * wPx) * 0.5f
            val midY = (cy + s.points[i + 1].y * hPx) * 0.5f
            path.quadTo(cx, cy, midX, midY)
        }
        path.lineTo(s.points.last().x * wPx, s.points.last().y * hPx)
        canvas.drawPath(path, paint)
    }
    val result = bmp.asImageBitmap()
    DeckCoverCache.put(cacheKey, result)
    return result
}

internal fun loadSavedNotebooksIndex(context: Context): List<NoteDeck> {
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

internal fun loadFreshNotebookDeck(context: Context, fallback: NoteDeck): NoteDeck {
    val dir = File(context.filesDir, "notebooks")
    val safeFolder = fallback.folderName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "default" }
    val safeId = fallback.id.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "default" }
    val file = File(dir, "${safeFolder}__${safeId}.json.gz")
    if (!file.exists() || !file.isFile) return fallback
    return runCatching {
        NotesStorage.deserializeDeck(NotesStorage.gzipDecompress(file.readBytes()))
    }.getOrNull() ?: fallback
}

internal fun DrawScope.drawLiveStrokeZeroAlloc(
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
        "polyline" -> {
            if (pts.size >= 2) {
                nativePaint.strokeWidth = scaledWidth
                nativePath.rewind()
                nativePath.moveTo(mx(pts[0].x), my(pts[0].y))
                for (i in 1 until pts.size) {
                    nativePath.lineTo(mx(pts[i].x), my(pts[i].y))
                }
                nc.drawPath(nativePath, nativePaint)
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
            nativePaint.color = LockedInColors.TranslucentBlue9003.toArgb()
            nc.drawRoundRect(left, top, right, bottom, 12f, 12f, nativePaint)
            nativePaint.style = android.graphics.Paint.Style.STROKE
            nativePaint.color = VividTokens.current.accentPrimary.toArgb()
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

internal fun DrawScope.drawZoomBoxGrid(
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
    val ink = if (isLight) LockedInColors.Slate8002 else Color.White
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
        WhiteboardGridMode.RULED -> {
            val stepNy = (28.dp.toPx() / refH).coerceAtLeast(0.018f)
            val c = ink.copy(alpha = if (isLight) 0.22f else 0.14f)
            var gy = (kotlin.math.ceil(viewfinder.top / stepNy) * stepNy).coerceAtLeast(stepNy)
            while (gy < viewfinder.bottom) {
                val sy = mapY(gy)
                drawLine(c, Offset(0f, sy), Offset(dw, sy), strokeWidth = 1.2f)
                gy += stepNy
            }
        }
        WhiteboardGridMode.CORNELL -> {
            val headerNy = 0.10f
            val cueNx = 0.25f
            val summaryNy = 0.85f
            val stepNy = (28.dp.toPx() / refH).coerceAtLeast(0.018f)
            val c = ink.copy(alpha = if (isLight) 0.22f else 0.14f)
            val accent = ink.copy(alpha = if (isLight) 0.36f else 0.26f)
            val headerY = mapY(headerNy)
            val cueX = mapX(cueNx)
            val summaryY = mapY(summaryNy)
            if (headerNy in viewfinder.top..viewfinder.bottom) {
                drawLine(accent, Offset(0f, headerY), Offset(dw, headerY), strokeWidth = 1.6f)
            }
            var gy = (kotlin.math.ceil(maxOf(viewfinder.top, headerNy) / stepNy) * stepNy)
                .coerceAtLeast(headerNy + stepNy)
            while (gy < minOf(viewfinder.bottom, summaryNy)) {
                val sy = mapY(gy)
                drawLine(c, Offset(maxOf(0f, cueX), sy), Offset(dw, sy), strokeWidth = 1.2f)
                gy += stepNy
            }
            if (cueNx in viewfinder.left..viewfinder.right) {
                drawLine(
                    accent,
                    Offset(cueX, headerY.coerceIn(0f, dh)),
                    Offset(cueX, summaryY.coerceIn(0f, dh)),
                    strokeWidth = 1.6f
                )
            }
            if (summaryNy in viewfinder.top..viewfinder.bottom) {
                drawLine(accent, Offset(0f, summaryY), Offset(dw, summaryY), strokeWidth = 1.6f)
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


internal fun DrawScope.renderStudioStroke(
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
    // R3 Step 4 — tape is an opaque band over whatever is underneath.
    if (shape == "tape" && pts.size >= 2) {
        val p0 = pts.first()
        val p1 = pts.last()
        val left = minOf(p0.x, p1.x) * w
        val top = minOf(p0.y, p1.y) * h
        val rw = (kotlin.math.abs(p1.x - p0.x) * w).coerceAtLeast(48f)
        val rh = (kotlin.math.abs(p1.y - p0.y) * h).coerceAtLeast(28f)
        val revealed = revealedItemIds[strokeId] == true
        if (revealed) {
            drawRoundRect(
                color = color.copy(alpha = 0.18f),
                topLeft = Offset(left, top),
                size = Size(rw, rh),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = color.copy(alpha = 0.9f),
                topLeft = Offset(left, top),
                size = Size(rw, rh),
                cornerRadius = CornerRadius(6f, 6f),
                style = Stroke(width = 1.5f)
            )
        } else {
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(rw, rh),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = LockedInColors.PureWhite2.copy(alpha = 0.55f),
                topLeft = Offset(left, top),
                size = Size(rw, rh),
                cornerRadius = CornerRadius(6f, 6f),
                style = Stroke(width = 1.5f)
            )
        }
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
                color = VividTokens.current.accentPrimary.copy(alpha = 0.20f),
                topLeft = Offset(left, top),
                size = Size(rw, rh),
                cornerRadius = CornerRadius(12f, 12f)
            )
            drawRoundRect(
                color = VividTokens.current.accentPrimary.copy(alpha = 0.7f),
                topLeft = Offset(left, top),
                size = Size(rw, rh),
                cornerRadius = CornerRadius(12f, 12f),
                style = Stroke(width = 1.5f)
            )
            val revealLabel = text.ifBlank { "Tap to hide" }
            drawContext.canvas.nativeCanvas.drawText(revealLabel, left + 10f, top + rh * 0.62f, textPaint)
        } else {
            drawRoundRect(
                color = LockedInColors.TranslucentBlue90011,
                topLeft = Offset(left, top),
                size = Size(rw, rh),
                cornerRadius = CornerRadius(12f, 12f)
            )
            drawRoundRect(
                color = VividTokens.current.accentPrimary.copy(alpha = 0.85f),
                topLeft = Offset(left, top),
                size = Size(rw, rh),
                cornerRadius = CornerRadius(12f, 12f),
                style = Stroke(width = 2f)
            )
            val pillRes = textMeasurer.measure(
                text = "Reveal",
                style = LockedInTypography.labelSmall.copy(fontWeight = FontWeight.Bold)
            )
            drawText(
                textLayoutResult = pillRes,
                color = VividTokens.current.accentPrimary,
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
        val basePillStyle = if (shape == "mindmap_hub") {
            app.omkar.lockedin.nativeui.ui.theme.LockedInTypography.labelMedium
        } else {
            app.omkar.lockedin.nativeui.ui.theme.LockedInTypography.labelSmall
        }
        val pillRes = textMeasurer.measure(
            text = display,
            style = basePillStyle.copy(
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
            color = if (hidden) LockedInColors.TranslucentBlue90010 else LockedInColors.TranslucentBlue9002,
            topLeft = Offset(bx, by),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(18f, 18f)
        )
        drawRoundRect(
            color = if (hidden) VividTokens.current.accentPrimary else color,
            topLeft = Offset(bx, by),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(18f, 18f),
            style = Stroke(width = if (shape == "mindmap_hub") 2.5f else 1.5f)
        )
        drawText(
            textLayoutResult = pillRes,
            color = if (hidden) VividTokens.current.accentPrimary else color,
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
            drawContext.canvas.nativeCanvas.drawText("IMG · $label", rx + 10f, ry + 50f, textPaint)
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
                        if (text == "both") {
                            val sx1 = p0.x + (headLen * kotlin.math.cos(angle - wing)).toFloat()
                            val sy1 = p0.y + (headLen * kotlin.math.sin(angle - wing)).toFloat()
                            val sx2 = p0.x + (headLen * kotlin.math.cos(angle + wing)).toFloat()
                            val sy2 = p0.y + (headLen * kotlin.math.sin(angle + wing)).toFloat()
                            drawLine(color, p0, Offset(sx1, sy1), strokeWidth = width, cap = StrokeCap.Round)
                            drawLine(color, p0, Offset(sx2, sy2), strokeWidth = width, cap = StrokeCap.Round)
                        }
                    }
                }
            }
            "polyline" -> {
                reusablePath.rewind()
                reusablePath.moveTo(pts[0].x * w, pts[0].y * h)
                for (i in 1 until pts.size) {
                    reusablePath.lineTo(pts[i].x * w, pts[i].y * h)
                }
                drawPath(reusablePath, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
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
                reusablePath.rewind()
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
                    reusablePath.rewind()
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
                            reusablePath.rewind()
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
                    reusablePath.rewind()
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
internal fun InfiniteCanvasMinimap(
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
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(LockedInColors.TranslucentBlue9004)
            .border(1.dp, palette.border.copy(alpha = 0.8f), RoundedCornerShape(Dimens.radiusSm))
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
                    minimapReusablePath.rewind()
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
                .clip(RoundedCornerShape(Dimens.radiusXs))
                .background(LockedInColors.TranslucentBlue90015)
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
            horizontalArrangement = Arrangement.spacedBy(Dimens.space1),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(Dimens.radiusXs))
                    .background(app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryDim.copy(alpha = 0.75f))
                    .clickable(onClick = onFitView)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "Fit View",
                    style = MaterialTheme.typography.labelSmall,
                    color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(Dimens.radiusXs))
                    .background(SlateElevated)
                    .clickable(onClick = onResetView)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "Reset",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

internal data class EquationAnswerSuggestion(
    val answer: String,
    val anchor: NormalizedPoint,
    val colorArgb: Long
)
