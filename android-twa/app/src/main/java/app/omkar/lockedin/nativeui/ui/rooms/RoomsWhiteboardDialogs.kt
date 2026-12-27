package app.omkar.lockedin.nativeui.ui.rooms

import app.omkar.lockedin.nativeui.haptics.hapticClickable
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog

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


internal fun resolvePaperColor(paperBackgroundArgb: Long, fallback: Color): Color =
    if (paperBackgroundArgb != 0L) Color(paperBackgroundArgb) else fallback

internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawNotebookGrid(
    gridMode: WhiteboardGridMode,
    paperColor: Color,
    zoomScale: Float,
    minZoom: Float,
    maxZoom: Float,
    panOffsetX: Float = 0f,
    panOffsetY: Float = 0f,
    singlePageBounds: Boolean = false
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
            val accentColor = if (isLightPaper) CrimsonAlert.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.28f)
            val ruleAlpha = if (isLightPaper) 0.22f else 0.14f
            val step = 26.dp.toPx()
            if (singlePageBounds) {
                val headerY = h * 0.10f
                val summaryY = h * 0.85f
                val cueX = w * 0.25f
                drawLine(accentColor, Offset(0f, headerY), Offset(w, headerY), strokeWidth = lineW * 1.4f)
                drawLine(accentColor, Offset(cueX, headerY), Offset(cueX, summaryY), strokeWidth = lineW * 1.4f)
                drawLine(accentColor, Offset(0f, summaryY), Offset(w, summaryY), strokeWidth = lineW * 1.4f)
                var gy = headerY + step
                while (gy < summaryY) {
                    drawLine(gridInk.copy(alpha = ruleAlpha), Offset(cueX + 6.dp.toPx(), gy), Offset(w - 8.dp.toPx(), gy), strokeWidth = lineW)
                    gy += step
                }
            } else {
                var pageLeft = firstTile(vpLeft, w)
                val pageTop = firstTile(vpTop, h)
                while (pageLeft <= vpRight) {
                    var pageTopY = pageTop
                    while (pageTopY <= vpBottom) {
                        val headerY = pageTopY + h * 0.10f
                        val summaryY = pageTopY + h * 0.85f
                        val cueX = pageLeft + w * 0.25f
                        drawLine(accentColor, Offset(pageLeft, headerY), Offset(pageLeft + w, headerY), strokeWidth = lineW * 1.4f)
                        drawLine(accentColor, Offset(cueX, headerY), Offset(cueX, summaryY), strokeWidth = lineW * 1.4f)
                        drawLine(accentColor, Offset(pageLeft, summaryY), Offset(pageLeft + w, summaryY), strokeWidth = lineW * 1.4f)
                        var gy = headerY + step
                        while (gy < summaryY) {
                            drawLine(gridInk.copy(alpha = ruleAlpha), Offset(cueX + 6.dp.toPx(), gy), Offset(pageLeft + w - 8.dp.toPx(), gy), strokeWidth = lineW)
                            gy += step
                        }
                        pageTopY += h
                    }
                    pageLeft += w
                }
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
                                .hapticClickable { onThicknessChange(preset) }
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

    GlassAlertDialog(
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
                                .hapticClickable {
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
    onDismiss: () -> Unit,
    currentCanvasFormat: NotebookCanvasFormat? = null,
    onSelectCanvasFormat: ((NotebookCanvasFormat) -> Unit)? = null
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
    GlassAlertDialog(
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
                                .background(if (active) palette.primaryDim else SlateElevated)
                                .border(1.dp, if (active) palette.primaryBright else SlateBorder, RoundedCornerShape(50))
                                .hapticClickable { onSelectPaperArgb(argb) }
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
                            Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) palette.primaryBright else TextPrimary)
                        }
                    }
                }
                if (currentCanvasFormat != null && onSelectCanvasFormat != null) {
                    Text(
                        "Page Size & Orientation (this notebook)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        fontWeight = FontWeight.Bold
                    )
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        NotebookCanvasFormat.entries.forEach { fmt ->
                            LockedInChip(
                                selected = currentCanvasFormat == fmt,
                                onClick = { onSelectCanvasFormat(fmt) },
                                label = fmt.label
                            )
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

