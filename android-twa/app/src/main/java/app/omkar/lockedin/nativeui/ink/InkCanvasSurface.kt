package app.omkar.lockedin.nativeui.ink

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix
import android.graphics.Paint as AndroidPaint
import android.graphics.Shader
import androidx.annotation.Keep
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.omkar.lockedin.nativeui.ui.theme.PerformanceMode
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * v3.6.13 G1: Ephemeral viewport & active-stroke revision state backed by primitive Compose state
 * holders to prevent Float/Int boxing allocations at 60–144 Hz. Keep local to composition; do not
 * hoist to ViewModel.
 */
@Keep
class InkViewportState(
    initialPanX: Float = 0f,
    initialPanY: Float = 0f,
    initialScale: Float = 1f,
    initialActiveStrokeRevision: Int = 0
) {
    var panX: Float by mutableFloatStateOf(initialPanX)
    var panY: Float by mutableFloatStateOf(initialPanY)
    var scale: Float by mutableFloatStateOf(initialScale.coerceAtLeast(0.1f))
    var activeStrokeRevision: Int by mutableIntStateOf(initialActiveStrokeRevision)

    fun updateTransform(panX: Float, panY: Float, scale: Float) {
        this.panX = panX
        this.panY = panY
        this.scale = scale.coerceAtLeast(0.1f)
    }

    fun bumpActiveStrokeRevision() {
        activeStrokeRevision++
    }
}

/**
 * v3.6.8 G2: Pure spec describing a pre-baked repeating dot-grid `BitmapShader` tile.
 * Zero per-frame procedural noise.
 */
@Keep
data class DotGridTileSpec(
    val spacingPx: Int,
    val dotRadiusPx: Float,
    val backgroundArgb: Int,
    val dotArgb: Int
)

/**
 * v3.6.8 G2: Primitive-array sample buffer capturing `change.historical` points at 180Hz/360Hz
 * with zero per-sample object boxing during active stylus motion.
 */
@Keep
class HistoricalSampleBuffer(initialCapacity: Int = 256) {
    private var xs = FloatArray(initialCapacity.coerceAtLeast(16))
    private var ys = FloatArray(initialCapacity.coerceAtLeast(16))
    private var pressures = FloatArray(initialCapacity.coerceAtLeast(16))
    private var times = LongArray(initialCapacity.coerceAtLeast(16))
    var size: Int = 0
        private set

    fun clear() {
        size = 0
    }

    fun append(x: Float, y: Float, pressure: Float, timeMs: Long) {
        if (size == xs.size) grow()
        val i = size
        xs[i] = x
        ys[i] = y
        pressures[i] = pressure
        times[i] = timeMs
        size = i + 1
    }

    private fun grow() {
        val nextCap = xs.size * 2
        xs = xs.copyOf(nextCap)
        ys = ys.copyOf(nextCap)
        pressures = pressures.copyOf(nextCap)
        times = times.copyOf(nextCap)
    }

    fun xAt(index: Int): Float = xs[index]
    fun yAt(index: Int): Float = ys[index]
    fun pressureAt(index: Int): Float = pressures[index]
    fun timeAt(index: Int): Long = times[index]

    /** Writes the active live stroke polyline into [outPath] with zero sample boxing. */
    fun fillPath(outPath: Path) {
        outPath.rewind()
        if (size == 0) return
        outPath.moveTo(xs[0], ys[0])
        if (size == 1) {
            outPath.lineTo(xs[0] + 0.01f, ys[0] + 0.01f)
            return
        }
        for (i in 1 until size - 1) {
            val midX = (xs[i] + xs[i + 1]) * 0.5f
            val midY = (ys[i] + ys[i + 1]) * 0.5f
            outPath.quadraticTo(xs[i], ys[i], midX, midY)
        }
        val last = size - 1
        outPath.lineTo(xs[last], ys[last])
    }

    /** Materializes immutable [InkStrokeData] once on ACTION_UP (never during pointer move). */
    fun toSamplesList(): List<InkPointSample> {
        val out = ArrayList<InkPointSample>(size)
        for (i in 0 until size) {
            out.add(InkPointSample(xs[i], ys[i], pressures[i], times[i]))
        }
        return out
    }

    /**
     * Pure helper to extract historical samples + current pointer coordinates into [this] buffer.
     * Kept separate from Compose `pointerInput` so 180Hz/360Hz batch extraction is directly unit-testable.
     */
    @OptIn(ExperimentalComposeUiApi::class)
    fun ingestPointerChange(change: PointerInputChange) {
        val hist = change.historical
        for (i in 0 until hist.size) {
            val h = hist[i]
            append(h.position.x, h.position.y, change.pressure, h.uptimeMillis)
        }
        append(change.position.x, change.position.y, change.pressure, change.uptimeMillis)
    }
}

/**
 * v3.6.8 G2: Pre-baked repeating dot-grid `BitmapShader` factory.
 */
@Keep
object DotGridTileCache {
    fun buildShader(spec: DotGridTileSpec): BitmapShader {
        val sizePx = max(8, spec.spacingPx)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bitmap)
        canvas.drawColor(spec.backgroundArgb)
        val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = spec.dotArgb
            style = AndroidPaint.Style.FILL
        }
        val center = sizePx * 0.5f
        canvas.drawCircle(center, center, spec.dotRadiusPx.coerceAtLeast(0.75f), paint)
        return BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }
}

/**
 * v3.6.8 G2: Incremental backing-store policy for Layer 2 committed ink.
 * Reuses existing [ImageBitmap] and draws ONLY newly committed strokes on `ACTION_UP`;
 * performs a full re-raster only when strokes shrink (undo/erase) or canvas size/DPR changes.
 */
@Keep
object InkCanvasLayerPolicy {
    const val LOW_RAM_MIN_OVERSCAN: Float = 1.0f
    const val LOW_RAM_MAX_OVERSCAN: Float = 1.25f

    fun canRasterizeIncrementally(
        previousBakedCount: Int,
        newStrokeCount: Int,
        sameBufferSize: Boolean
    ): Boolean = sameBufferSize && newStrokeCount >= previousBakedCount && previousBakedCount > 0

    fun cappedDpr(deviceDpr: Float, totalRamBytes: Long, isLowRam: Boolean = false): Float =
        PerformanceMode.effectiveCanvasDpr(deviceDpr, totalRamBytes, isLowRam)

    fun clampOverscanFactor(
        requestedOverscan: Float,
        totalRamBytes: Long,
        isLowRam: Boolean = false
    ): Float {
        val safe = if (requestedOverscan.isFinite()) requestedOverscan.coerceAtLeast(LOW_RAM_MIN_OVERSCAN) else LOW_RAM_MIN_OVERSCAN
        return if (PerformanceMode.isLowRamForCanvasCap(totalRamBytes, isLowRam)) {
            safe.coerceIn(LOW_RAM_MIN_OVERSCAN, LOW_RAM_MAX_OVERSCAN)
        } else {
            safe
        }
    }
}

/**
 * v3.6.10 G2: Pure frame-time targets guaranteeing <16.6ms on 60Hz Vivo Y33s
 * and <6.9ms on 144Hz Realme 15X.
 */
@Keep
object InkFrameBudgetPolicy {
    const val VIVO_Y33S_REFRESH_HZ: Int = 60
    const val REALME_15X_REFRESH_HZ: Int = 144

    fun targetFrameTimeMs(refreshHz: Int): Float {
        val safeHz = refreshHz.coerceIn(30, 240)
        return 1_000f / safeHz.toFloat()
    }

    fun meetsFrameBudget(measuredFrameMs: Float, refreshHz: Int): Boolean =
        measuredFrameMs.isFinite() && measuredFrameMs >= 0f && measuredFrameMs < targetFrameTimeMs(refreshHz)
}

/**
 * v3.6.8 G2: Decoupled 4-Layer Ink Canvas Surface engineered for <16ms (60Hz Vivo Y33s) and
 * <7ms (144Hz Realme 15X) frame times:
 *
 * - **Layer 1**: Pre-baked `BitmapShader` dot-grid tile (zero per-frame procedural noise).
 * - **Layer 2**: Incremental `ImageBitmap` committed ink buffer (rasterized once on ACTION_UP,
 *   DPR capped at `2.0f` on `<6 GB` RAM devices). Blitted as a single GPU textured quad.
 * - **Layer 3**: Isolated live in-progress stroke layer using primitive [HistoricalSampleBuffer]
 *   with `change.historical` extraction (180Hz/360Hz, zero boxing during drag).
 * - **Layer 4**: Sibling `Modifier.graphicsLayer` slots for Ghost overlays and tool palettes so
 *   RenderThread alpha/translation animations never invalidate the committed ink buffer.
 *
 * Hard rules enforced:
 * - Zero fast-changing viewport (`pan`/`scale`) reads inside outer `drawWithCache` builder blocks.
 * - Zero `RenderEffect.createBlurEffect`.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun InkCanvasSurface(
    strokes: List<InkStrokeData>,
    strokeColor: Color,
    baseWidthDp: Float,
    onStrokeComplete: (InkStrokeData) -> Unit,
    modifier: Modifier = Modifier,
    pressureScale: Float = 0f,
    opacity: Float = 1f,
    backgroundColor: Color = Color(0xFF0F172A),
    dotColor: Color = Color(0xFF334155),
    gridSpacingDp: Float = 24f,
    dotRadiusDp: Float = 1.25f,
    ghostAlpha: Float = 1f,
    paletteAlpha: Float = 1f,
    paletteTranslationY: Float = 0f,
    handleInput: Boolean = true,
    drawBackgroundGrid: Boolean = true,
    zoomScale: Float = 1f,
    panOffsetX: Float = 0f,
    panOffsetY: Float = 0f,
    viewportState: InkViewportState? = null,
    overscanFactor: Float = InkCanvasLayerPolicy.LOW_RAM_MIN_OVERSCAN,
    strokeIds: List<String> = emptyList(),
    onBakedStateChanged: ((Set<String>, Int, Long) -> Unit)? = null,
    ghostOverlay: @Composable BoxScope.() -> Unit = {},
    toolPalette: @Composable BoxScope.() -> Unit = {}
) {
    val context = LocalContext.current
    val densityObj = LocalDensity.current
    val density = densityObj.density
    val effectiveDpr = remember(context, density) {
        PerformanceMode.effectiveCanvasDpr(context, density)
    }
    val effectiveOverscan = remember(context, overscanFactor) {
        val am = runCatching {
            context.applicationContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        }.getOrNull()
        val lowRam = am?.isLowRamDevice == true
        val totalRam = PerformanceMode.getTotalRamBytes(context)
        InkCanvasLayerPolicy.clampOverscanFactor(overscanFactor, totalRam, lowRam)
    }
    val backingScale = remember(density, effectiveDpr) {
        (effectiveDpr / density.coerceAtLeast(0.5f)).coerceIn(0.25f, 1.0f)
    }
    val internalViewport = remember { InkViewportState(panOffsetX, panOffsetY, zoomScale) }
    val activeViewport = viewportState ?: internalViewport
    if (viewportState == null) {
        SideEffect {
            if (activeViewport.panX != panOffsetX) activeViewport.panX = panOffsetX
            if (activeViewport.panY != panOffsetY) activeViewport.panY = panOffsetY
            val clampedScale = zoomScale.coerceAtLeast(0.1f)
            if (activeViewport.scale != clampedScale) activeViewport.scale = clampedScale
        }
    }

    val tileSpec = remember(density, gridSpacingDp, dotRadiusDp, backgroundColor, dotColor) {
        DotGridTileSpec(
            spacingPx = (gridSpacingDp * density).roundToInt().coerceAtLeast(12),
            dotRadiusPx = (dotRadiusDp * density).coerceAtLeast(0.75f),
            backgroundArgb = backgroundColor.toArgb(),
            dotArgb = dotColor.toArgb()
        )
    }

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var committedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var bakedCount by remember { mutableIntStateOf(0) }
    var bakedFirstId by remember { mutableStateOf<String?>(null) }
    var bakedLastId by remember { mutableStateOf<String?>(null) }
    var bakedBufferSize by remember { mutableStateOf(IntSize.Zero) }
    var committedVersion by remember { mutableIntStateOf(0) }

    val liveBuffer = remember { HistoricalSampleBuffer(256) }
    val livePath = remember { Path() }
    val liveStrokeStyle = remember(baseWidthDp, density) {
        Stroke(
            width = (baseWidthDp * density).coerceAtLeast(0.5f),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    }

    val latestColor by rememberUpdatedState(strokeColor)
    val latestWidthDp by rememberUpdatedState(baseWidthDp)
    val latestPressureScale by rememberUpdatedState(pressureScale)
    val latestOpacity by rememberUpdatedState(opacity)
    val latestOnComplete by rememberUpdatedState(onStrokeComplete)
    val latestOnBakedStateChanged by rememberUpdatedState(onBakedStateChanged)

    // Layer 2 incremental rasterization (runs once per completed stroke on ACTION_UP).
    LaunchedEffect(strokes, strokeIds, canvasSize, density, effectiveDpr, effectiveOverscan) {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return@LaunchedEffect
        val baseW = PerformanceMode.scaledBackingDimension(canvasSize.width, density, effectiveDpr)
        val baseH = PerformanceMode.scaledBackingDimension(canvasSize.height, density, effectiveDpr)
        val backingW = (baseW * effectiveOverscan).roundToInt().coerceAtLeast(1)
        val backingH = (baseH * effectiveOverscan).roundToInt().coerceAtLeast(1)
        val targetSize = IntSize(backingW, backingH)
        val currentFirstId = strokeIds.firstOrNull()
        val currentLastId = strokeIds.lastOrNull()
        val samePagePrefix = bakedFirstId == null || currentFirstId == null ||
            (bakedFirstId == currentFirstId && (strokes.size > bakedCount || bakedLastId == currentLastId))
        val incremental = committedBitmap != null && samePagePrefix && InkCanvasLayerPolicy.canRasterizeIncrementally(
            previousBakedCount = bakedCount,
            newStrokeCount = strokes.size,
            sameBufferSize = (bakedBufferSize == targetSize)
        )
        val bitmap = if (incremental) committedBitmap!! else ImageBitmap(backingW, backingH)
        val startIdx = if (incremental) bakedCount else 0
        if (startIdx < strokes.size || !incremental) {
            val canvas = ComposeCanvas(bitmap)
            val drawScale = backingScale * effectiveOverscan
            if (abs(drawScale - 1.0f) > 0.001f) canvas.scale(drawScale, drawScale)
            val paint = Paint().apply {
                isAntiAlias = true
                style = PaintingStyle.Stroke
                strokeCap = StrokeCap.Round
                strokeJoin = StrokeJoin.Round
            }
            for (i in startIdx until strokes.size) {
                val stroke = strokes[i]
                if (stroke.points.isEmpty()) continue
                val avgP = InkGeometry.averagePressure(stroke.points)
                paint.color = stroke.color.copy(alpha = (stroke.color.alpha * stroke.opacity).coerceIn(0f, 1f))
                paint.strokeWidth = InkGeometry.computeStrokeWidthPx(
                    baseWidthDp = stroke.baseWidthDp,
                    density = density,
                    pressure = avgP,
                    pressureScale = stroke.pressureScale
                )
                canvas.drawPath(InkGeometry.buildSmoothPath(stroke.points), paint)
            }
        }
        committedBitmap = bitmap
        bakedCount = strokes.size
        bakedFirstId = currentFirstId
        bakedLastId = currentLastId
        bakedBufferSize = targetSize
        committedVersion++
        latestOnBakedStateChanged?.invoke(strokeIds.toSet(), strokes.size, committedVersion.toLong())
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { newSize ->
                if (newSize.width > 0 && newSize.height > 0 && newSize != canvasSize) {
                    canvasSize = newSize
                }
            }
    ) {
        // Layer 1: Pre-baked BitmapShader dot-grid tile (matrix shifted inside onDrawBehind only).
        if (drawBackgroundGrid) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val shader = DotGridTileCache.buildShader(tileSpec)
                        val shaderMatrix = Matrix()
                        val shaderPaint = AndroidPaint().apply {
                            this.shader = shader
                        }
                        onDrawBehind {
                            val z = activeViewport.scale.coerceAtLeast(0.1f)
                            val cx = size.width * 0.5f
                            val cy = size.height * 0.5f
                            shaderMatrix.reset()
                            shaderMatrix.setScale(z, z, cx, cy)
                            shaderMatrix.postTranslate(activeViewport.panX, activeViewport.panY)
                            shader.setLocalMatrix(shaderMatrix)
                            drawIntoCanvas { canvas ->
                                canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, shaderPaint)
                            }
                        }
                    }
            )
        }

        // Layer 2: Committed ink buffer blitted as a single GPU textured quad.
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = 1f
                    scaleX = activeViewport.scale
                    scaleY = activeViewport.scale
                    translationX = activeViewport.panX
                    translationY = activeViewport.panY
                }
                .drawWithCache {
                    onDrawBehind {
                        @Suppress("UNUSED_VARIABLE")
                        val v = committedVersion
                        val bmp = committedBitmap ?: return@onDrawBehind
                        drawImage(
                            image = bmp,
                            srcOffset = IntOffset.Zero,
                            srcSize = IntSize(bmp.width, bmp.height),
                            dstOffset = IntOffset.Zero,
                            dstSize = IntSize(size.width.toInt(), size.height.toInt())
                        )
                    }
                }
        )

        // Layer 3: Isolated live stroke layer on sibling drawBehind with 180Hz/360Hz change.historical extraction.
        if (handleInput) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(activeViewport) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val primary = event.changes.firstOrNull() ?: continue
                                if (primary.pressed) {
                                    liveBuffer.ingestPointerChange(primary)
                                    activeViewport.bumpActiveStrokeRevision()
                                    primary.consume()
                                } else if (liveBuffer.size > 0) {
                                    val completed = InkStrokeData(
                                        points = liveBuffer.toSamplesList(),
                                        color = latestColor,
                                        baseWidthDp = latestWidthDp,
                                        pressureScale = latestPressureScale,
                                        opacity = latestOpacity
                                    )
                                    liveBuffer.clear()
                                    activeViewport.bumpActiveStrokeRevision()
                                    latestOnComplete(completed)
                                    primary.consume()
                                }
                            }
                        }
                    }
                    .drawBehind {
                        @Suppress("UNUSED_VARIABLE")
                        val rev = activeViewport.activeStrokeRevision
                        if (liveBuffer.size <= 0) return@drawBehind
                        liveBuffer.fillPath(livePath)
                        drawPath(
                            path = livePath,
                            color = latestColor.copy(alpha = (latestColor.alpha * latestOpacity).coerceIn(0f, 1f)),
                            style = liveStrokeStyle
                        )
                    }
            )
        }

        // Layer 4: Ghost overlays (selection lassos, snap guides, AI ghost completions) and tool palette
        // isolated on sibling graphicsLayer slots so RenderThread animations never invalidate Layer 2.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = ghostAlpha.coerceIn(0f, 1f) },
            content = ghostOverlay
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = paletteAlpha.coerceIn(0f, 1f)
                    translationY = paletteTranslationY
                },
            content = toolPalette
        )
    }
}
