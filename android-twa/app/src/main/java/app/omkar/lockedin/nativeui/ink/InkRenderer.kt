package app.omkar.lockedin.nativeui.ink

import androidx.annotation.Keep
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import app.omkar.lockedin.nativeui.haptics.rememberLockedInHaptics
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.ui.theme.PerformanceMode
import app.omkar.lockedin.nativeui.ui.rooms.InkPoint
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

/** v3.5.47 G1 (M-10): Hoisted immutable dash PathEffects to eliminate per-frame allocations. */
internal val PREDICTION_DASH_EFFECT: PathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
internal val ERASER_CURSOR_DASH_EFFECT: PathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)

/**
 * Raw sampled pointer coordinate for [InkRenderer].
 */
@Keep
data class InkPointSample(
    val x: Float,
    val y: Float,
    val pressure: Float = 1f,
    val timeMs: Long = 0L
)

/**
 * Completed or in-flight stroke rendered by [InkRenderer].
 */
@Keep
data class InkStrokeData(
    val id: String = UUID.randomUUID().toString(),
    val points: List<InkPointSample>,
    val color: Color,
    val baseWidthDp: Float,
    val pressureScale: Float = 0f,
    val opacity: Float = 1f,
    val jitterPx: Float = 0f,
    val isHighlighter: Boolean = false,
    val isFountain: Boolean = false,
    val isSnappedShape: Boolean = false
)

/**
 * Pure-Kotlin geometry helpers for Bezier path smoothing and pointer math.
 * Safe to unit-test on JVM without Robolectric.
 */
@Keep
object InkGeometry {
    /**
     * Generates smooth quadratic Bezier segments through midpoints.
     * Each segment is represented as (controlX, controlY, endX, endY).
     */
    data class QuadSegment(
        val controlX: Float,
        val controlY: Float,
        val endX: Float,
        val endY: Float
    )

    fun buildMidpointBezierSegments(points: List<InkPointSample>): List<QuadSegment> {
        if (points.size < 2) return emptyList()
        if (points.size == 2) {
            val p1 = points[1]
            return listOf(QuadSegment(p1.x, p1.y, p1.x, p1.y))
        }
        val segments = ArrayList<QuadSegment>(points.size - 1)
        for (i in 1 until points.size - 1) {
            val curr = points[i]
            val next = points[i + 1]
            val midX = (curr.x + next.x) * 0.5f
            val midY = (curr.y + next.y) * 0.5f
            segments.add(QuadSegment(curr.x, curr.y, midX, midY))
        }
        val last = points.last()
        segments.add(QuadSegment(last.x, last.y, last.x, last.y))
        return segments
    }

    /**
     * Builds a Compose [Path] using quadratic Bezier interpolation between midpoints.
     */
    fun buildSmoothPath(points: List<InkPointSample>): Path {
        val path = Path()
        if (points.isEmpty()) return path
        path.moveTo(points[0].x, points[0].y)
        if (points.size == 1) {
            path.lineTo(points[0].x + 0.01f, points[0].y + 0.01f)
            return path
        }
        val segments = buildMidpointBezierSegments(points)
        for (seg in segments) {
            path.quadraticTo(seg.controlX, seg.controlY, seg.endX, seg.endY)
        }
        return path
    }

    /**
     * Computes effective stroke width in px from base dp, density, pressure, and scale.
     */
    fun computeStrokeWidthPx(
        baseWidthDp: Float,
        density: Float,
        pressure: Float,
        pressureScale: Float
    ): Float {
        val clampedPressure = min(1f, max(0f, pressure))
        val effectiveDp = (baseWidthDp + pressureScale * clampedPressure).coerceAtLeast(0.5f)
        return effectiveDp * density
    }

    /**
     * v3.6.2 G4: Exact InkFlow pressure law width in px:
     * `width = base * (1 + sensitivity * 2.43 * (force - 0.29))`, clamped to `[base * 0.18, base * 2.6]`.
     */
    fun computeInkFlowWidthPx(
        baseWidthDp: Float,
        density: Float,
        force: Float,
        sensitivity: Float
    ): Float = OutlineInk.inkFlowWidth(
        baseWidth = (baseWidthDp * density).coerceAtLeast(0.5f),
        force = force,
        sensitivity = sensitivity
    )

    /**
     * Averages pointer pressure across a stroke for uniform-path rendering.
     */
    fun averagePressure(points: List<InkPointSample>): Float {
        if (points.isEmpty()) return 1f
        var sum = 0f
        for (pt in points) sum += pt.pressure
        return (sum / points.size).coerceIn(0f, 1f)
    }

    /**
     * Extrapolates a predicted point [horizonMs] forward from the last 2 raw samples.
     * Returns null when fewer than 2 points exist or motion delta is zero.
     */
    fun predictNextPoint(
        points: List<InkPointSample>,
        horizonMs: Float = 16f,
        maxLeadPx: Float = 64f
    ): InkPointSample? {
        if (points.size < 2 || horizonMs <= 0f) return null
        val prev = points[points.size - 2]
        val curr = points.last()
        val dt = (curr.timeMs - prev.timeMs).let { if (it > 0L) it.toFloat() else 16f }
        val vx = (curr.x - prev.x) / dt
        val vy = (curr.y - prev.y) / dt
        var dx = vx * horizonMs
        var dy = vy * horizonMs
        val mag = kotlin.math.hypot(dx, dy)
        if (mag < 0.5f) return null
        if (mag > maxLeadPx) {
            val scale = maxLeadPx / mag
            dx *= scale
            dy *= scale
        }
        return InkPointSample(
            x = curr.x + dx,
            y = curr.y + dy,
            pressure = curr.pressure,
            timeMs = curr.timeMs + horizonMs.toLong()
        )
    }

    /**
     * Converts a pure-Kotlin outline polygon into a closed Compose [Path].
     */
    fun buildOutlineComposePath(polygon: List<OutlineInk.OutlinePoint>): Path {
        val path = Path()
        if (polygon.isEmpty()) return path
        path.moveTo(polygon[0].x, polygon[0].y)
        for (i in 1 until polygon.size) {
            path.lineTo(polygon[i].x, polygon[i].y)
        }
        path.close()
        return path
    }

    /**
     * Pipeline for outline-rendered freehand strokes:
     * raw samples -> dedupe (0.08mm) -> smooth (0.5 / lerp 0.7) -> pressure radii -> polygon.
     */
    fun buildOutlinePolygonForSamples(
        points: List<InkPointSample>,
        baseWidthDp: Float,
        density: Float,
        pressureScale: Float,
        isHighlighter: Boolean = false
    ): List<OutlineInk.OutlinePoint> {
        if (points.isEmpty()) return emptyList()
        val raw = points.map { pt ->
            OutlineInk.Sample(
                x = pt.x,
                y = pt.y,
                force = if (isHighlighter) 0.5f else pt.pressure
            )
        }
        val minDistPx = OutlineInk.mmToPx(OutlineInk.DEDUPE_MIN_DIST_MM, density)
        val prepared = OutlineInk.smoothSamples(
            OutlineInk.dedupeSamples(raw, minDistPx),
            OutlineInk.DEFAULT_SMOOTHING
        )
        if (prepared.isEmpty()) return emptyList()
        val baseWidthPx = (baseWidthDp * density).coerceAtLeast(0.8f)
        val sensitivity = if (isHighlighter) 0f else pressureScale.coerceIn(0f, 1f)
        val radii = prepared.map { s -> OutlineInk.strokeRadius(baseWidthPx, s.force, sensitivity) }
        return OutlineInk.buildOutlinePolygon(prepared, radii)
    }

    /**
     * Strategy (b) expanded hit radius: keeps fast centerline hit-testing while accounting
     * for outline polygon thickness extending beyond the centerline by max stroke radius.
     */
    fun expandedHitRadiusPx(
        baseRadiusPx: Float,
        stroke: InkStrokeData,
        density: Float = 1f
    ): Float {
        val safeBase = baseRadiusPx.coerceAtLeast(0f)
        if (!OutlineInk.isOutlineApplicable(stroke)) return safeBase
        val baseWidthPx = (stroke.baseWidthDp * density).coerceAtLeast(0.8f)
        val sensitivity = if (stroke.isHighlighter) 0f else stroke.pressureScale.coerceIn(0f, 1f)
        return safeBase + OutlineInk.strokeRadius(baseWidthPx, force = 1f, sensitivity = sensitivity)
    }

    /**
     * Squared Euclidean distance from point ([px], [py]) to line segment ([ax], [ay])–([bx], [by]).
     */
    fun pointToSegmentDistanceSq(
        px: Float,
        py: Float,
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float
    ): Float {
        val abx = bx - ax
        val aby = by - ay
        val lenSq = abx * abx + aby * aby
        if (lenSq <= 1e-6f) {
            val dx = px - ax
            val dy = py - ay
            return dx * dx + dy * dy
        }
        val t = (((px - ax) * abx + (py - ay) * aby) / lenSq).coerceIn(0f, 1f)
        val cx = ax + t * abx
        val cy = ay + t * aby
        val dx = px - cx
        val dy = py - cy
        return dx * dx + dy * dy
    }

    /**
     * Returns the ID of the topmost stroke whose polyline passes within [expandedHitRadiusPx] of ([px], [py]).
     */
    fun hitTestStrokeId(
        strokes: List<InkStrokeData>,
        px: Float,
        py: Float,
        radiusPx: Float,
        density: Float = 1f
    ): String? {
        for (i in strokes.indices.reversed()) {
            val stroke = strokes[i]
            val pts = stroke.points
            if (pts.isEmpty()) continue
            val effectiveRadius = expandedHitRadiusPx(radiusPx, stroke, density)
            val radiusSq = effectiveRadius * effectiveRadius
            if (pts.size == 1) {
                val dx = pts[0].x - px
                val dy = pts[0].y - py
                if (dx * dx + dy * dy <= radiusSq) return stroke.id
                continue
            }
            for (j in 0 until pts.lastIndex) {
                val a = pts[j]
                val b = pts[j + 1]
                if (pointToSegmentDistanceSq(px, py, a.x, a.y, b.x, b.y) <= radiusSq) {
                    return stroke.id
                }
            }
        }
        return null
    }

    /**
     * Pixel-level eraser: removes points within [radiusPx] of ([px], [py]) from [stroke].
     * - If erased in the middle: splits into two strokes.
     * - If erased at start/end: shortens the stroke.
     * - If entire stroke is covered: returns empty list.
     * - If untouched: returns listOf(stroke).
     */
    fun erasePointsInRadius(
        stroke: InkStrokeData,
        px: Float,
        py: Float,
        radiusPx: Float
    ): List<InkStrokeData> {
        if (stroke.points.isEmpty()) return emptyList()
        val radiusSq = radiusPx * radiusPx
        val segments = ArrayList<MutableList<InkPointSample>>()
        var current: MutableList<InkPointSample>? = null
        var removedAny = false

        for (pt in stroke.points) {
            val dx = pt.x - px
            val dy = pt.y - py
            val hit = dx * dx + dy * dy <= radiusSq
            if (hit) {
                removedAny = true
                current = null
            } else {
                if (current == null) {
                    current = ArrayList()
                    segments.add(current)
                }
                current.add(pt)
            }
        }

        if (!removedAny) return listOf(stroke)
        if (segments.isEmpty()) return emptyList()

        return segments.mapIndexed { index, pts ->
            if (index == 0) stroke.copy(points = pts)
            else stroke.copy(id = "${stroke.id}_split_$index", points = pts)
        }
    }
}

/**
 * Two-layer ink renderer:
 * - Baked layer: all completed strokes cached in a single [ImageBitmap], regenerated
 *   only when [strokes] or canvas size changes.
 * - Wet layer: active in-flight stroke rendered as a smooth quadratic Bezier [Path].
 *
 * Uses batched pointer input reading both `event.historical` and `event.changes`.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun InkRenderer(
    strokes: List<InkStrokeData>,
    color: Color,
    baseWidthDp: Float,
    pressureScale: Float = 0f,
    opacity: Float = 1f,
    onStrokeComplete: (InkStrokeData) -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    enablePrediction: Boolean = true
) {
    if (!isEnabled) {
        Box(modifier = modifier)
        return
    }

    val reducedMotion = LocalReducedMotion.current
    val batteryThrottled by rememberBatteryThrottledState()
    val focusRunning by rememberFocusRunningState()
    var lastTouchMs by remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
    var wetFrameCounter by remember { mutableIntStateOf(0) }
    var focusFrozen by remember { mutableStateOf(false) }
    LaunchedEffect(focusRunning, lastTouchMs) {
        if (!focusRunning) {
            focusFrozen = false
            return@LaunchedEffect
        }
        focusFrozen = InkPowerPolicy.shouldFreezeWetLayer(true, System.currentTimeMillis(), lastTouchMs)
        while (!focusFrozen && focusRunning) {
            kotlinx.coroutines.delay(5_000L)
            focusFrozen = InkPowerPolicy.shouldFreezeWetLayer(true, System.currentTimeMillis(), lastTouchMs)
        }
    }
    val density = LocalDensity.current.density
    val context = LocalContext.current
    val effectiveDpr = remember(context, density) { PerformanceMode.effectiveCanvasDpr(context, density) }
    val backingScale = remember(density, effectiveDpr) {
        (effectiveDpr / density.coerceAtLeast(0.5f)).coerceIn(0.25f, 1.0f)
    }
    val haptics = rememberLockedInHaptics()
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var strokeStartCanvasSize by remember { mutableStateOf(IntSize.Zero) }
    var bakedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    val activePoints = remember { mutableStateListOf<InkPointSample>() }
    val pendingStrokes = remember { mutableStateListOf<InkStrokeData>() }
    val bakedStrokeIds = remember { HashSet<String>() }
    var activeTick by remember { mutableIntStateOf(0) }
    var bakedVersion by remember { mutableIntStateOf(0) }
    val wetCache = remember { WetOutlinePathCache() }

    val latestColor by rememberUpdatedState(color)
    val latestBaseWidthDp by rememberUpdatedState(baseWidthDp)
    val latestPressureScale by rememberUpdatedState(pressureScale)
    val latestOpacity by rememberUpdatedState(opacity)
    val latestOnStrokeComplete by rememberUpdatedState(onStrokeComplete)

    // Synchronous wet-to-dry cleanup once upstream strokes finish baking into bakedBitmap.
    SideEffect {
        if (pendingStrokes.isNotEmpty() && bakedStrokeIds.isNotEmpty()) {
            pendingStrokes.removeAll { it.id in bakedStrokeIds }
        }
    }

    // Regenerate baked layer ONLY when completed strokes list or canvas size changes.
    LaunchedEffect(strokes, canvasSize, density, effectiveDpr) {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return@LaunchedEffect
        val backingW = PerformanceMode.scaledBackingDimension(canvasSize.width, density, effectiveDpr)
        val backingH = PerformanceMode.scaledBackingDimension(canvasSize.height, density, effectiveDpr)
        val bitmap = ImageBitmap(backingW, backingH)
        val canvas = ComposeCanvas(bitmap)
        if (backingScale < 0.999f) {
            canvas.scale(backingScale, backingScale)
        }
        val fillPaint = androidx.compose.ui.graphics.Paint().apply {
            isAntiAlias = true
            style = androidx.compose.ui.graphics.PaintingStyle.Fill
        }
        val strokePaint = androidx.compose.ui.graphics.Paint().apply {
            isAntiAlias = true
            style = androidx.compose.ui.graphics.PaintingStyle.Stroke
            strokeCap = StrokeCap.Round
            strokeJoin = StrokeJoin.Round
        }
        for (stroke in strokes) {
            if (stroke.points.isEmpty()) continue
            if (stroke.isHighlighter) {
                // G3 + v3.5.9 G0.5 rec1: Shared double-stroke highlighter glow (no blur, no RenderEffect).
                val smoothPath = InkGeometry.buildSmoothPath(stroke.points)
                val baseWidthPx = InkGeometry.computeStrokeWidthPx(
                    baseWidthDp = stroke.baseWidthDp,
                    density = density,
                    pressure = 0.5f,
                    pressureScale = 0f
                )
                InkHighlighterGlow.drawHighlighterWithGlow(
                    canvas = canvas,
                    path = smoothPath,
                    baseColor = stroke.color,
                    baseWidthPx = baseWidthPx,
                    density = density,
                    paint = strokePaint
                )
                continue
            }
            val drawColor = stroke.color.copy(alpha = (stroke.color.alpha * stroke.opacity).coerceIn(0f, 1f))
            if (OutlineInk.isOutlineApplicable(stroke)) {
                val polygon = InkGeometry.buildOutlinePolygonForSamples(
                    points = stroke.points,
                    baseWidthDp = stroke.baseWidthDp,
                    density = density,
                    pressureScale = stroke.pressureScale,
                    isHighlighter = stroke.isHighlighter
                )
                if (polygon.isNotEmpty()) {
                    fillPaint.color = drawColor
                    canvas.drawPath(InkGeometry.buildOutlineComposePath(polygon), fillPaint)
                }
            } else {
                val avgPressure = InkGeometry.averagePressure(stroke.points)
                val widthPx = InkGeometry.computeStrokeWidthPx(
                    baseWidthDp = stroke.baseWidthDp,
                    density = density,
                    pressure = avgPressure,
                    pressureScale = stroke.pressureScale
                )
                strokePaint.color = drawColor
                strokePaint.strokeWidth = widthPx
                canvas.drawPath(InkGeometry.buildSmoothPath(stroke.points), strokePaint)
            }
        }
        bakedStrokeIds.clear()
        for (stroke in strokes) {
            bakedStrokeIds.add(stroke.id)
        }
        bakedBitmap = bitmap
        bakedVersion++
    }

    Spacer(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { newSize ->
                if (newSize.width > 0 && newSize.height > 0 && newSize != canvasSize) {
                    if (InkResizeGuard.shouldCancelActiveStroke(
                            hasActivePoints = activePoints.isNotEmpty(),
                            startWidth = strokeStartCanvasSize.width,
                            startHeight = strokeStartCanvasSize.height,
                            newWidth = newSize.width,
                            newHeight = newSize.height
                        )
                    ) {
                        // M-12 Option A: cancel in-flight stroke on mid-stroke resize and restore pre-stroke state.
                        activePoints.clear()
                        strokeStartCanvasSize = IntSize.Zero
                        activeTick++
                        haptics.settle()
                    }
                    canvasSize = newSize
                }
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val changes = event.changes
                        if (changes.isEmpty()) continue
                        val primary = changes.firstOrNull() ?: continue

                        if (primary.pressed) {
                            lastTouchMs = System.currentTimeMillis()
                            focusFrozen = false
                            if (activePoints.isEmpty()) {
                                strokeStartCanvasSize = canvasSize
                            }
                            // Read batched historical samples first (zero extra latency).
                            for (hist in primary.historical) {
                                activePoints.add(
                                    InkPointSample(
                                        x = hist.position.x,
                                        y = hist.position.y,
                                        pressure = primary.pressure,
                                        timeMs = hist.uptimeMillis
                                    )
                                )
                            }
                            activePoints.add(
                                InkPointSample(
                                    x = primary.position.x,
                                    y = primary.position.y,
                                    pressure = primary.pressure,
                                    timeMs = primary.uptimeMillis
                                )
                            )
                            wetFrameCounter++
                            if (!InkPowerPolicy.shouldSkipFrame(batteryThrottled, wetFrameCounter)) {
                                activeTick++
                            }
                            primary.consume()
                        } else if (activePoints.isNotEmpty()) {
                            lastTouchMs = System.currentTimeMillis()
                            focusFrozen = false
                            if (InkResizeGuard.shouldCancelActiveStroke(
                                    hasActivePoints = true,
                                    startWidth = strokeStartCanvasSize.width,
                                    startHeight = strokeStartCanvasSize.height,
                                    newWidth = canvasSize.width,
                                    newHeight = canvasSize.height
                                )
                            ) {
                                activePoints.clear()
                                strokeStartCanvasSize = IntSize.Zero
                                activeTick++
                                haptics.settle()
                            } else {
                                val completed = InkStrokeData(
                                    points = activePoints.toList(),
                                    color = latestColor,
                                    baseWidthDp = latestBaseWidthDp,
                                    pressureScale = latestPressureScale,
                                    opacity = latestOpacity
                                )
                                pendingStrokes.add(completed)
                                activePoints.clear()
                                strokeStartCanvasSize = IntSize.Zero
                                activeTick++
                                latestOnStrokeComplete(completed)
                            }
                            primary.consume()
                        }
                    }
                }
            }
            .drawWithCache {
                onDrawBehind {
                    // Layer 1: cached baked bitmap of all completed strokes (invalidates only on bake).
                    @Suppress("UNUSED_VARIABLE")
                    val versionRead = bakedVersion
                    bakedBitmap?.let { bmp ->
                        drawImage(image = bmp, dstSize = canvasSize)
                    }
                    // Synchronous wet-to-dry handoff until bakedBitmap catches up.
                    val remaining = PendingStrokeHandoff.remainingPending(pendingStrokes, bakedStrokeIds)
                    for (stroke in remaining) {
                        PendingStrokeHandoff.drawStroke(this, stroke, density, zoomScale = 1f)
                    }

                    // Layer 2: wet in-flight stroke rendered with baked parity (highlighter uses shared double-stroke glow).
                    if (!focusFrozen && activeTick >= 0 && activePoints.isNotEmpty()) {
                        val isHi = latestOpacity < 0.6f
                        val wetWidthPx = InkGeometry.computeStrokeWidthPx(
                            baseWidthDp = latestBaseWidthDp,
                            density = density,
                            pressure = if (isHi) 0.5f else InkGeometry.averagePressure(activePoints),
                            pressureScale = if (isHi) 0f else latestPressureScale
                        )
                        if (isHi) {
                            val smoothPath = InkGeometry.buildSmoothPath(activePoints)
                            InkHighlighterGlow.drawHighlighterWithGlow(
                                drawScope = this,
                                path = smoothPath,
                                baseColor = latestColor,
                                baseWidthPx = wetWidthPx,
                                density = density
                            )
                        } else {
                            val wetPath = wetCache.getOrBuild(
                                points = activePoints,
                                baseWidthDp = latestBaseWidthDp,
                                density = density,
                                pressureScale = latestPressureScale,
                                isHighlighter = false
                            )
                            if (wetPath != null) {
                                drawPath(
                                    path = wetPath,
                                    color = latestColor.copy(alpha = (latestColor.alpha * latestOpacity).coerceIn(0f, 1f)),
                                    style = Fill
                                )
                            }
                        }

                        // Layer 2b: 16ms velocity prediction ghost line (skipped under reduced motion, low battery, or disabled).
                        if (InkPowerPolicy.isPredictionEnabled(enablePrediction, reducedMotion, batteryThrottled) && activePoints.size >= 2) {
                            val predicted = InkGeometry.predictNextPoint(activePoints, horizonMs = 16f)
                            if (predicted != null) {
                                val lastPt = activePoints.last()
                                drawLine(
                                    color = latestColor.copy(alpha = (latestColor.alpha * latestOpacity * 0.45f).coerceIn(0f, 1f)),
                                    start = Offset(lastPt.x, lastPt.y),
                                    end = Offset(predicted.x, predicted.y),
                                    strokeWidth = (wetWidthPx * 0.7f).coerceAtLeast(1f),
                                    cap = StrokeCap.Round,
                                    pathEffect = PREDICTION_DASH_EFFECT
                                )
                            }
                        }
                    }
                }
            }
    )
}

/**
 * M-12 Option A guard: cancels an in-flight stroke if the canvas resizes mid-stroke
 * (e.g., device rotation or split-screen resize) so points are never committed against
 * a mismatched coordinate frame.
 */
@Keep
internal object InkResizeGuard {
    fun shouldCancelActiveStroke(
        hasActivePoints: Boolean,
        startWidth: Int,
        startHeight: Int,
        newWidth: Int,
        newHeight: Int
    ): Boolean {
        if (!hasActivePoints) return false
        if (startWidth <= 0 || startHeight <= 0) return false
        if (newWidth <= 0 || newHeight <= 0) return false
        return startWidth != newWidth || startHeight != newHeight
    }
}

/**
 * Pure-Kotlin double-stroke glow parameters for highlighter rendering (v3.5.8 G3).
 * Pure presentation: no blur, no RenderEffect, no stroke model or OIIX changes.
 */
@Keep
internal object InkHighlighterGlow {
    const val GLOW_EXTRA_DP: Float = 4f
    const val GLOW_ALPHA: Float = 0.2f
    const val CORE_ALPHA: Float = 0.34f

    fun glowWidthPx(baseWidthPx: Float, density: Float): Float =
        baseWidthPx + GLOW_EXTRA_DP * density

    fun glowColor(baseColor: Color): Color =
        baseColor.copy(alpha = (baseColor.alpha * GLOW_ALPHA).coerceIn(0f, 1f))

    fun coreColor(baseColor: Color): Color =
        baseColor.copy(alpha = (baseColor.alpha * CORE_ALPHA).coerceIn(0f, 1f))

    /** Baked-bitmap highlighter pass (shared with wet preview to prevent pen-up visual pop). */
    fun drawHighlighterWithGlow(
        canvas: ComposeCanvas,
        path: Path,
        baseColor: Color,
        baseWidthPx: Float,
        density: Float,
        paint: androidx.compose.ui.graphics.Paint
    ) {
        paint.color = glowColor(baseColor)
        paint.strokeWidth = glowWidthPx(baseWidthPx, density)
        canvas.drawPath(path, paint)
        paint.color = coreColor(baseColor)
        paint.strokeWidth = baseWidthPx
        canvas.drawPath(path, paint)
    }

    /** Wet-preview highlighter pass matching baked double-stroke glow parameters identically. */
    fun drawHighlighterWithGlow(
        drawScope: DrawScope,
        path: Path,
        baseColor: Color,
        baseWidthPx: Float,
        density: Float
    ) {
        drawScope.drawPath(
            path = path,
            color = glowColor(baseColor),
            style = Stroke(
                width = glowWidthPx(baseWidthPx, density),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
        drawScope.drawPath(
            path = path,
            color = coreColor(baseColor),
            style = Stroke(
                width = baseWidthPx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

/**
 * Pure-Kotlin viewport culling, stroke LOD, and incremental bitmap decision helpers
 * for [InkRenderer] (v3.4.1.1 G3).
 */
@Keep
data class InkBounds(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun intersects(other: InkBounds): Boolean =
        right >= other.left && left <= other.right && bottom >= other.top && top <= other.bottom
}

@Keep
object InkViewportCulling {
    const val BUFFER_DP = 100f
    const val LOD_COARSE_ZOOM = 0.5f
    const val LOD_MEDIUM_ZOOM = 0.75f

    /** Computes stroke bounding box in canvas px. */
    fun computeBounds(points: List<InkPointSample>): InkBounds? {
        if (points.isEmpty()) return null
        var minX = points[0].x
        var minY = points[0].y
        var maxX = points[0].x
        var maxY = points[0].y
        for (i in 1 until points.size) {
            val p = points[i]
            if (p.x < minX) minX = p.x
            if (p.y < minY) minY = p.y
            if (p.x > maxX) maxX = p.x
            if (p.y > maxY) maxY = p.y
        }
        return InkBounds(minX, minY, maxX, maxY)
    }

    /** Computes visible world-space rect from screen size and pan/zoom transform. */
    fun computeVisibleRect(
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        zoomScale: Float,
        panOffsetX: Float,
        panOffsetY: Float
    ): InkBounds {
        val z = zoomScale.coerceAtLeast(0.1f)
        val cx = canvasWidthPx * 0.5f
        val cy = canvasHeightPx * 0.5f
        val left = ((0f - panOffsetX - cx) / z) + cx
        val top = ((0f - panOffsetY - cy) / z) + cy
        val right = ((canvasWidthPx - panOffsetX - cx) / z) + cx
        val bottom = ((canvasHeightPx - panOffsetY - cy) / z) + cy
        return InkBounds(left, top, right, bottom)
    }

    /** Filters strokes whose cached bounding box intersects [viewport] expanded by [bufferPx]. */
    fun filterVisibleStrokes(
        strokes: List<InkStrokeData>,
        viewport: InkBounds,
        bufferPx: Float,
        boundsCache: MutableMap<String, InkBounds>
    ): List<InkStrokeData> {
        val expanded = InkBounds(
            left = viewport.left - bufferPx,
            top = viewport.top - bufferPx,
            right = viewport.right + bufferPx,
            bottom = viewport.bottom + bufferPx
        )
        val result = ArrayList<InkStrokeData>(strokes.size)
        for (stroke in strokes) {
            val cached = boundsCache[stroke.id]
            val bounds = if (cached != null) {
                cached
            } else {
                val computed = computeBounds(stroke.points) ?: continue
                boundsCache[stroke.id] = computed
                computed
            }
            if (bounds.intersects(expanded)) {
                result.add(stroke)
            }
        }
        return result
    }

    /** Returns point sampling stride for stroke LOD based on zoom level. */
    fun lodStepForZoom(zoomScale: Float): Int = when {
        zoomScale < LOD_COARSE_ZOOM -> 4
        zoomScale < LOD_MEDIUM_ZOOM -> 2
        else -> 1
    }

    /** Downsamples points according to [lodStepForZoom], preserving first and last point. */
    fun applyLod(points: List<InkPointSample>, zoomScale: Float): List<InkPointSample> {
        val step = lodStepForZoom(zoomScale)
        if (step <= 1 || points.size <= 2) return points
        val out = ArrayList<InkPointSample>((points.size / step) + 2)
        var i = 0
        while (i < points.size) {
            out.add(points[i])
            i += step
        }
        val last = points.last()
        if (out.last() !== last) {
            out.add(last)
        }
        return out
    }

    /**
     * Returns true when we can incrementally draw ONLY the newly appended stroke
     * onto the existing baked bitmap without reallocating.
     */
    fun canIncrementalAppend(
        previousCount: Int,
        previousLastId: String?,
        previousViewportKey: String,
        currentViewportKey: String,
        currentStrokes: List<InkStrokeData>,
        hasExistingBitmap: Boolean
    ): Boolean {
        if (!hasExistingBitmap) return false
        if (previousViewportKey != currentViewportKey) return false
        if (currentStrokes.size != previousCount + 1) return false
        if (previousCount > 0 && currentStrokes.getOrNull(previousCount - 1)?.id != previousLastId) return false
        val added = currentStrokes.lastOrNull() ?: return false
        return !added.isHighlighter
    }
}

/**
 * Bidirectional adapter between [SharedStroke] (normalized 0..1 coordinates)
 * and [InkStrokeData] (pixel-space samples used by [InkRenderer]).
 * Does NOT modify [SharedStroke], [InkPoint], or [NormalizedPoint].
 */
@Keep
object InkStrokeAdapter {
    fun fromSharedStroke(
        stroke: SharedStroke,
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        colorOverride: Color? = null
    ): InkStrokeData {
        val w = canvasWidthPx.coerceAtLeast(1f)
        val h = canvasHeightPx.coerceAtLeast(1f)
        val pts = if (stroke.rawPoints.size == stroke.points.size && stroke.rawPoints.isNotEmpty()) {
            stroke.rawPoints.map { rp ->
                InkPointSample(
                    x = rp.x * w,
                    y = rp.y * h,
                    pressure = rp.pressure,
                    timeMs = rp.timeMs
                )
            }
        } else {
            stroke.points.mapIndexed { i, np ->
                InkPointSample(
                    x = np.x * w,
                    y = np.y * h,
                    pressure = 1f,
                    timeMs = i.toLong() * 8L
                )
            }
        }
        val isFountain = stroke.penStyle.equals("fountain", ignoreCase = true)
        val isHighlighter = !stroke.isEraser && stroke.alpha < 0.6f
        return InkStrokeData(
            id = stroke.id,
            points = pts,
            color = colorOverride ?: Color(stroke.colorArgb),
            baseWidthDp = stroke.thickness.coerceAtLeast(0.5f),
            pressureScale = if (isFountain) 0.8f else 0f,
            opacity = stroke.alpha.coerceIn(0.05f, 1f),
            isHighlighter = isHighlighter,
            isFountain = isFountain,
            isSnappedShape = stroke.shape != "freehand"
        )
    }

    fun toNormalizedPoints(
        points: List<InkPointSample>,
        canvasWidthPx: Float,
        canvasHeightPx: Float
    ): List<NormalizedPoint> {
        val w = canvasWidthPx.coerceAtLeast(1f)
        val h = canvasHeightPx.coerceAtLeast(1f)
        return points.map { pt ->
            NormalizedPoint(
                x = (pt.x / w).takeIf { it.isFinite() } ?: 0f,
                y = (pt.y / h).takeIf { it.isFinite() } ?: 0f
            )
        }
    }

    fun toInkPoints(
        points: List<InkPointSample>,
        canvasWidthPx: Float,
        canvasHeightPx: Float
    ): List<InkPoint> {
        val w = canvasWidthPx.coerceAtLeast(1f)
        val h = canvasHeightPx.coerceAtLeast(1f)
        return points.map { pt ->
            InkPoint(
                x = (pt.x / w).takeIf { it.isFinite() } ?: 0f,
                y = (pt.y / h).takeIf { it.isFinite() } ?: 0f,
                pressure = pt.pressure.coerceIn(0f, 1f),
                timeMs = pt.timeMs
            )
        }
    }
}

/**
 * Full-featured v3.4.1.0 [InkRenderer] overload accepting [PenStyle] (6 pen types,
 * velocity-modulated Fountain taper, Pencil grain jitter, Highlighter transparency,
 * stroke-level Eraser with cursor, and reduced-motion-safe prediction).
 */
/**
 * v3.5.36 G2: Synchronous wet-to-dry handoff helpers preventing 1-frame flicker
 * between pen-up clear and asynchronous baked bitmap completion.
 */
@Keep
data class PendingHandoffEntry(
    val stroke: InkStrokeData,
    val expectedUpstreamCount: Int = Int.MAX_VALUE
)

@Keep
object PendingStrokeHandoff {
    fun shouldKeep(
        entry: PendingHandoffEntry,
        bakedIds: Set<String>,
        bakedCount: Int
    ): Boolean {
        if (entry.stroke.id in bakedIds) return false
        if (bakedCount >= entry.expectedUpstreamCount) return false
        return true
    }

    fun remainingPending(
        pending: List<InkStrokeData>,
        bakedIds: Set<String>
    ): List<InkStrokeData> {
        if (pending.isEmpty()) return emptyList()
        if (bakedIds.isEmpty()) return pending
        var anyBaked = false
        for (i in pending.indices) {
            if (pending[i].id in bakedIds) {
                anyBaked = true
                break
            }
        }
        if (!anyBaked) return pending
        val out = ArrayList<InkStrokeData>(pending.size)
        for (i in pending.indices) {
            val s = pending[i]
            if (s.id !in bakedIds) out.add(s)
        }
        return out
    }

    fun drawStroke(
        drawScope: DrawScope,
        stroke: InkStrokeData,
        density: Float,
        zoomScale: Float
    ) {
        if (stroke.points.isEmpty()) return
        val renderPoints = InkViewportCulling.applyLod(stroke.points, zoomScale)
        if (stroke.isHighlighter) {
            val smoothPath = InkGeometry.buildSmoothPath(renderPoints)
            val baseWidthPx = InkGeometry.computeStrokeWidthPx(
                baseWidthDp = stroke.baseWidthDp,
                density = density,
                pressure = 0.5f,
                pressureScale = 0f
            )
            InkHighlighterGlow.drawHighlighterWithGlow(
                drawScope = drawScope,
                path = smoothPath,
                baseColor = stroke.color,
                baseWidthPx = baseWidthPx,
                density = density
            )
            return
        }
        val drawColor = stroke.color.copy(alpha = (stroke.color.alpha * stroke.opacity).coerceIn(0f, 1f))
        if (OutlineInk.isOutlineApplicable(stroke)) {
            val polygon = InkGeometry.buildOutlinePolygonForSamples(
                points = renderPoints,
                baseWidthDp = stroke.baseWidthDp,
                density = density,
                pressureScale = stroke.pressureScale,
                isHighlighter = stroke.isHighlighter
            )
            if (polygon.isNotEmpty()) {
                drawScope.drawPath(
                    path = InkGeometry.buildOutlineComposePath(polygon),
                    color = drawColor,
                    style = Fill
                )
            }
        } else {
            val avgPressure = InkGeometry.averagePressure(renderPoints)
            val widthPx = InkGeometry.computeStrokeWidthPx(
                baseWidthDp = stroke.baseWidthDp,
                density = density,
                pressure = avgPressure,
                pressureScale = stroke.pressureScale
            )
            drawScope.drawPath(
                path = InkGeometry.buildSmoothPath(renderPoints),
                color = drawColor,
                style = Stroke(width = widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun InkRenderer(
    strokes: List<InkStrokeData>,
    penStyle: PenStyle,
    onStrokeComplete: (InkStrokeData) -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    onEraseStroke: ((String) -> Unit)? = null,
    handleInput: Boolean = true,
    zoomScale: Float = 1f,
    panOffsetX: Float = 0f,
    panOffsetY: Float = 0f,
    pageTemplate: PageTemplate = PageTemplate.BLANK,
    templateLineColor: Color = Color.Gray,
    zoomInProgress: Boolean = false,
    infiniteMode: Boolean = false,
    pendingStrokesProvider: (() -> List<PendingHandoffEntry>)? = null,
    onBakedStateChanged: ((bakedIds: Set<String>, bakedCount: Int, lastId: String?) -> Unit)? = null
) {
    if (!isEnabled) {
        Box(modifier = modifier)
        return
    }

    val reducedMotion = LocalReducedMotion.current
    val batteryThrottled by rememberBatteryThrottledState()
    val focusRunning by rememberFocusRunningState()
    var lastTouchMs by remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
    var wetFrameCounter by remember { mutableIntStateOf(0) }
    var focusFrozen by remember { mutableStateOf(false) }
    LaunchedEffect(focusRunning, lastTouchMs) {
        if (!focusRunning) {
            focusFrozen = false
            return@LaunchedEffect
        }
        focusFrozen = InkPowerPolicy.shouldFreezeWetLayer(true, System.currentTimeMillis(), lastTouchMs)
        while (!focusFrozen && focusRunning) {
            kotlinx.coroutines.delay(5_000L)
            focusFrozen = InkPowerPolicy.shouldFreezeWetLayer(true, System.currentTimeMillis(), lastTouchMs)
        }
    }
    val density = LocalDensity.current.density
    val context = LocalContext.current
    val effectiveDpr = remember(context, density) { PerformanceMode.effectiveCanvasDpr(context, density) }
    val backingScale = remember(density, effectiveDpr) {
        (effectiveDpr / density.coerceAtLeast(0.5f)).coerceIn(0.25f, 1.0f)
    }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var bakedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    val boundsCache = remember { HashMap<String, InkBounds>() }
    val bakedStrokeIds = remember { HashSet<String>() }
    var lastBakedCount by remember { mutableIntStateOf(0) }
    var lastBakedStrokeId by remember { mutableStateOf<String?>(null) }
    var lastViewportKey by remember { mutableStateOf("") }
    var bakedVersion by remember { mutableIntStateOf(0) }

    val activePoints = remember { mutableStateListOf<InkPointSample>() }
    val localPendingStrokes = remember { mutableStateListOf<InkStrokeData>() }
    var activeTick by remember { mutableIntStateOf(0) }
    val wetCache = remember { WetOutlinePathCache() }
    var eraserCursor by remember { mutableStateOf<Offset?>(null) }
    var erasedInGesture by remember { mutableStateOf(emptySet<String>()) }

    val latestPenStyle by rememberUpdatedState(penStyle)
    val latestStrokes by rememberUpdatedState(strokes)
    val latestOnStrokeComplete by rememberUpdatedState(onStrokeComplete)
    val latestOnEraseStroke by rememberUpdatedState(onEraseStroke)

    SideEffect {
        if (localPendingStrokes.isNotEmpty() && bakedStrokeIds.isNotEmpty()) {
            localPendingStrokes.removeAll { it.id in bakedStrokeIds }
        }
    }

    val lodBucket = InkViewportCulling.lodStepForZoom(zoomScale)
    val viewportKey = "$canvasSize:$pageTemplate:$lodBucket:${(panOffsetX / 32f).toInt()}:${(panOffsetY / 32f).toInt()}:${(zoomScale * 10f).toInt()}"

    LaunchedEffect(strokes, canvasSize, density, effectiveDpr, viewportKey, zoomInProgress) {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return@LaunchedEffect
        val backingW = PerformanceMode.scaledBackingDimension(canvasSize.width, density, effectiveDpr)
        val backingH = PerformanceMode.scaledBackingDimension(canvasSize.height, density, effectiveDpr)
        // v3.5.34 G1: Skip full bitmap re-bake during active pinch-zoom/pan gestures.
        // Invalidate only on stroke commit, undo/redo, zoom-end, page/template or size change.
        val strokesUnchanged = strokes.size == lastBakedCount && strokes.lastOrNull()?.id == lastBakedStrokeId
        if (zoomInProgress && bakedBitmap != null && strokesUnchanged) return@LaunchedEffect

        // Drop stale entries from bounds cache when strokes shrink (undo/clear).
        if (strokes.size < lastBakedCount) {
            val activeIds = strokes.mapTo(HashSet(strokes.size)) { it.id }
            boundsCache.keys.retainAll(activeIds)
        }

        val viewportRect = InkViewportCulling.computeVisibleRect(
            canvasWidthPx = canvasSize.width.toFloat(),
            canvasHeightPx = canvasSize.height.toFloat(),
            zoomScale = zoomScale,
            panOffsetX = panOffsetX,
            panOffsetY = panOffsetY
        )
        val bufferPx = InkViewportCulling.BUFFER_DP * density
        val existing = bakedBitmap
        val incremental = InkViewportCulling.canIncrementalAppend(
            previousCount = lastBakedCount,
            previousLastId = lastBakedStrokeId,
            previousViewportKey = lastViewportKey,
            currentViewportKey = viewportKey,
            currentStrokes = strokes,
            hasExistingBitmap = existing != null &&
                existing.width == backingW &&
                existing.height == backingH
        )

        val fillPaint = androidx.compose.ui.graphics.Paint().apply {
            isAntiAlias = true
            style = androidx.compose.ui.graphics.PaintingStyle.Fill
        }
        val strokePaint = androidx.compose.ui.graphics.Paint().apply {
            isAntiAlias = true
            style = androidx.compose.ui.graphics.PaintingStyle.Stroke
            strokeCap = StrokeCap.Round
            strokeJoin = StrokeJoin.Round
        }

        fun drawStrokeToCanvas(canvas: ComposeCanvas, stroke: InkStrokeData) {
            if (stroke.points.isEmpty()) return
            val renderPoints = InkViewportCulling.applyLod(stroke.points, zoomScale)
            if (stroke.isHighlighter) {
                // G3 + v3.5.9 G0.5 rec1: Shared double-stroke highlighter glow (no blur, no RenderEffect).
                // Presentation-only: stroke data model, UUIDs, and OIIX bindings are untouched.
                val smoothPath = InkGeometry.buildSmoothPath(renderPoints)
                val baseWidthPx = InkGeometry.computeStrokeWidthPx(
                    baseWidthDp = stroke.baseWidthDp,
                    density = density,
                    pressure = 0.5f,
                    pressureScale = 0f
                )
                InkHighlighterGlow.drawHighlighterWithGlow(
                    canvas = canvas,
                    path = smoothPath,
                    baseColor = stroke.color,
                    baseWidthPx = baseWidthPx,
                    density = density,
                    paint = strokePaint
                )
                return
            }
            val drawColor = stroke.color.copy(alpha = (stroke.color.alpha * stroke.opacity).coerceIn(0f, 1f))
            if (OutlineInk.isOutlineApplicable(stroke)) {
                val polygon = InkGeometry.buildOutlinePolygonForSamples(
                    points = renderPoints,
                    baseWidthDp = stroke.baseWidthDp,
                    density = density,
                    pressureScale = stroke.pressureScale,
                    isHighlighter = stroke.isHighlighter
                )
                if (polygon.isNotEmpty()) {
                    fillPaint.color = drawColor
                    canvas.drawPath(InkGeometry.buildOutlineComposePath(polygon), fillPaint)
                }
            } else {
                val avgPressure = InkGeometry.averagePressure(renderPoints)
                val widthPx = InkGeometry.computeStrokeWidthPx(
                    baseWidthDp = stroke.baseWidthDp,
                    density = density,
                    pressure = avgPressure,
                    pressureScale = stroke.pressureScale
                )
                strokePaint.color = drawColor
                strokePaint.strokeWidth = widthPx
                canvas.drawPath(InkGeometry.buildSmoothPath(renderPoints), strokePaint)
            }
        }

        if (incremental && existing != null) {
            // Fast path: draw ONLY the newly added stroke onto the existing bakedBitmap (zero allocation).
            val added = strokes.last()
            boundsCache[added.id] = InkViewportCulling.computeBounds(added.points)
                ?: InkBounds(0f, 0f, 0f, 0f)
            val canvas = ComposeCanvas(existing)
            if (backingScale < 0.999f) {
                canvas.save()
                canvas.scale(backingScale, backingScale)
            }
            drawStrokeToCanvas(canvas, added)
            if (backingScale < 0.999f) {
                canvas.restore()
            }
            bakedStrokeIds.add(added.id)
        } else {
            val visibleStrokes = InkViewportCulling.filterVisibleStrokes(
                strokes = strokes,
                viewport = viewportRect,
                bufferPx = bufferPx,
                boundsCache = boundsCache
            )
            val bitmap = ImageBitmap(backingW, backingH)
            val canvas = ComposeCanvas(bitmap)
            if (backingScale < 0.999f) {
                canvas.scale(backingScale, backingScale)
            }
            // Highlighters paint beneath standard ink for readability.
            val (highlighters, normalStrokes) = visibleStrokes.partition { it.isHighlighter }
            for (pass in listOf(highlighters, normalStrokes)) {
                for (stroke in pass) {
                    drawStrokeToCanvas(canvas, stroke)
                }
            }
            bakedStrokeIds.clear()
            for (stroke in strokes) {
                bakedStrokeIds.add(stroke.id)
            }
            bakedBitmap = bitmap
        }

        lastBakedCount = strokes.size
        lastBakedStrokeId = strokes.lastOrNull()?.id
        lastViewportKey = viewportKey
        bakedVersion++
        onBakedStateChanged?.invoke(bakedStrokeIds, lastBakedCount, lastBakedStrokeId)
    }

    val inputModifier = if (handleInput) {
        Modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val primary = event.changes.firstOrNull() ?: continue
                    val style = latestPenStyle
                    val isEraser = style.type == PenType.ERASER

                    if (primary.pressed) {
                        lastTouchMs = System.currentTimeMillis()
                        focusFrozen = false
                        if (isEraser) {
                            val pos = primary.position
                            eraserCursor = pos
                            val radiusPx = style.baseWidthDp * density
                            val hitId = InkGeometry.hitTestStrokeId(latestStrokes, pos.x, pos.y, radiusPx, density)
                            if (hitId != null && hitId !in erasedInGesture) {
                                erasedInGesture = erasedInGesture + hitId
                                latestOnEraseStroke?.invoke(hitId)
                            }
                            primary.consume()
                        } else {
                            for (hist in primary.historical) {
                                val raw = InkPointSample(
                                    x = hist.position.x,
                                    y = hist.position.y,
                                    pressure = primary.pressure,
                                    timeMs = hist.uptimeMillis
                                )
                                activePoints.add(style.applyJitter(raw))
                            }
                            val rawCurr = InkPointSample(
                                x = primary.position.x,
                                y = primary.position.y,
                                pressure = primary.pressure,
                                timeMs = primary.uptimeMillis
                            )
                            activePoints.add(style.applyJitter(rawCurr))
                            wetFrameCounter++
                            if (!InkPowerPolicy.shouldSkipFrame(batteryThrottled, wetFrameCounter)) {
                                activeTick++
                            }
                            primary.consume()
                        }
                    } else {
                        if (isEraser) {
                            eraserCursor = null
                            erasedInGesture = emptySet()
                        } else if (activePoints.isNotEmpty()) {
                            lastTouchMs = System.currentTimeMillis()
                            focusFrozen = false
                            val completed = style.toStrokeData(activePoints.toList())
                            localPendingStrokes.add(completed)
                            activePoints.clear()
                            activeTick++
                            latestOnStrokeComplete(completed)
                            primary.consume()
                        }
                    }
                }
            }
        }
    } else {
        Modifier
    }

    Spacer(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { newSize ->
                if (newSize.width > 0 && newSize.height > 0 && newSize != canvasSize) {
                    canvasSize = newSize
                }
            }
            .then(inputModifier)
            .drawWithCache {
                onDrawBehind {
                    withTransform({
                        translate(left = panOffsetX, top = panOffsetY)
                        scale(scaleX = zoomScale, scaleY = zoomScale, pivot = Offset(size.width * 0.5f, size.height * 0.5f))
                    }) {
                        if (pageTemplate != PageTemplate.BLANK) {
                            drawPageTemplate(
                                template = pageTemplate,
                                lineColor = templateLineColor,
                                density = density,
                                panOffsetX = panOffsetX,
                                panOffsetY = panOffsetY,
                                zoomScale = zoomScale,
                                infiniteMode = infiniteMode
                            )
                        }
                        @Suppress("UNUSED_VARIABLE")
                        val versionRead = bakedVersion
                        bakedBitmap?.let { bmp -> drawImage(image = bmp, dstSize = canvasSize) }

                        // Synchronous wet-to-dry handoff: draw committed strokes not yet baked into bakedBitmap.
                        val localRemaining = PendingStrokeHandoff.remainingPending(localPendingStrokes, bakedStrokeIds)
                        for (stroke in localRemaining) {
                            PendingStrokeHandoff.drawStroke(this, stroke, density, zoomScale)
                        }
                        val externalPending = pendingStrokesProvider?.invoke()
                        if (!externalPending.isNullOrEmpty()) {
                            for (entry in externalPending) {
                                if (PendingStrokeHandoff.shouldKeep(entry, bakedStrokeIds, lastBakedCount)) {
                                    PendingStrokeHandoff.drawStroke(this, entry.stroke, density, zoomScale)
                                }
                            }
                        }
                    }

                    if (!handleInput) return@onDrawBehind

                    val style = latestPenStyle
                    if (style.type == PenType.ERASER) {
                        eraserCursor?.let { pos ->
                            val cursorEffect = if (style.eraserMode == InkEraserMode.PIXEL) {
                                ERASER_CURSOR_DASH_EFFECT
                            } else {
                                null
                            }
                            drawCircle(
                                color = Color.Gray.copy(alpha = if (reducedMotion) 0.55f else 0.35f),
                                radius = style.baseWidthDp * density,
                                center = pos,
                                style = Stroke(width = 2f, pathEffect = cursorEffect)
                            )
                        }
                        return@onDrawBehind
                    }

                    if (!focusFrozen && activeTick >= 0 && activePoints.isNotEmpty()) {
                        val isHi = style.type == PenType.HIGHLIGHTER
                        val wetWidthPx = InkGeometry.computeStrokeWidthPx(
                            baseWidthDp = style.baseWidthDp,
                            density = density,
                            pressure = if (isHi) 0.5f else InkGeometry.averagePressure(activePoints),
                            pressureScale = if (isHi) 0f else style.pressureScale
                        )
                        if (isHi) {
                            val smoothPath = InkGeometry.buildSmoothPath(activePoints)
                            InkHighlighterGlow.drawHighlighterWithGlow(
                                drawScope = this,
                                path = smoothPath,
                                baseColor = style.color,
                                baseWidthPx = wetWidthPx,
                                density = density
                            )
                        } else {
                            val wetPath = wetCache.getOrBuild(
                                points = activePoints,
                                baseWidthDp = style.baseWidthDp,
                                density = density,
                                pressureScale = style.pressureScale,
                                isHighlighter = false
                            )
                            if (wetPath != null) {
                                drawPath(
                                    path = wetPath,
                                    color = style.color.copy(alpha = (style.color.alpha * style.opacity).coerceIn(0f, 1f)),
                                    style = Fill
                                )
                            }
                        }
                        if (InkPowerPolicy.isPredictionEnabled(style.type.supportsPrediction, reducedMotion, batteryThrottled) && activePoints.size >= 2) {
                            InkGeometry.predictNextPoint(activePoints, horizonMs = 16f)?.let { predicted ->
                                val lastPt = activePoints.last()
                                drawLine(
                                    color = style.color.copy(alpha = (style.color.alpha * style.opacity * 0.45f).coerceIn(0f, 1f)),
                                    start = Offset(lastPt.x, lastPt.y),
                                    end = Offset(predicted.x, predicted.y),
                                    strokeWidth = (wetWidthPx * 0.7f).coerceAtLeast(1f),
                                    cap = StrokeCap.Round,
                                    pathEffect = PREDICTION_DASH_EFFECT
                                )
                            }
                        }
                    }
                }
            }
    )
}

/**
 * Dirty-flag cache for the in-flight wet outline polygon so frames without new samples
 * skip polygon reconstruction on lower-end devices.
 */
@Keep
private class WetOutlinePathCache {
    private var lastCount: Int = -1
    private var lastX: Float = Float.NaN
    private var lastY: Float = Float.NaN
    private var lastPressure: Float = Float.NaN
    private var lastBaseWidthDp: Float = Float.NaN
    private var lastDensity: Float = Float.NaN
    private var lastPressureScale: Float = Float.NaN
    private var lastIsHighlighter: Boolean = false
    private var cachedPath: Path? = null

    fun getOrBuild(
        points: List<InkPointSample>,
        baseWidthDp: Float,
        density: Float,
        pressureScale: Float,
        isHighlighter: Boolean
    ): Path? {
        if (points.isEmpty()) {
            lastCount = 0
            cachedPath = null
            return null
        }
        val tail = points.last()
        val dirty = points.size != lastCount ||
            tail.x != lastX ||
            tail.y != lastY ||
            tail.pressure != lastPressure ||
            baseWidthDp != lastBaseWidthDp ||
            density != lastDensity ||
            pressureScale != lastPressureScale ||
            isHighlighter != lastIsHighlighter
        if (!dirty) return cachedPath

        val polygon = InkGeometry.buildOutlinePolygonForSamples(
            points = points,
            baseWidthDp = baseWidthDp,
            density = density,
            pressureScale = pressureScale,
            isHighlighter = isHighlighter
        )
        cachedPath = if (polygon.isEmpty()) null else InkGeometry.buildOutlineComposePath(polygon)
        lastCount = points.size
        lastX = tail.x
        lastY = tail.y
        lastPressure = tail.pressure
        lastBaseWidthDp = baseWidthDp
        lastDensity = density
        lastPressureScale = pressureScale
        lastIsHighlighter = isHighlighter
        return cachedPath
    }
}
