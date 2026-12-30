package app.omkar.lockedin.nativeui.ui.notebook

import android.graphics.Paint
import android.graphics.Typeface
import androidx.annotation.Keep
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardTool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * v3.5.37 G2: Pointer-anchored radial wedge menu action types.
 */
@Keep
internal enum class RadialMenuAction {
    TOOL_PEN,
    TOOL_HIGHLIGHTER,
    TOOL_ERASER,
    TOOL_LASSO,
    UNDO,
    CYCLE_COLOR
}

@Keep
internal data class RadialMenuSlot(
    val action: RadialMenuAction,
    val label: String,
    val tool: WhiteboardTool? = null
)

/**
 * Pure-Kotlin geometry and color-cycle helpers for [PointerRadialMenuOverlay].
 */
@Keep
internal object RadialMenuGeometry {
    const val WEDGE_GAP_DEG = 3.5f
    const val INNER_RADIUS_DP = 32f
    const val OUTER_RADIUS_DP = 96f
    const val DEAD_ZONE_DP = 24f

    val DEFAULT_SLOTS: List<RadialMenuSlot> = listOf(
        RadialMenuSlot(RadialMenuAction.TOOL_PEN, "Pen", WhiteboardTool.PEN),
        RadialMenuSlot(RadialMenuAction.TOOL_HIGHLIGHTER, "Hi-lite", WhiteboardTool.HIGHLIGHTER),
        RadialMenuSlot(RadialMenuAction.TOOL_ERASER, "Erase", WhiteboardTool.ERASER),
        RadialMenuSlot(RadialMenuAction.TOOL_LASSO, "Lasso", WhiteboardTool.LASSO),
        RadialMenuSlot(RadialMenuAction.UNDO, "Undo"),
        RadialMenuSlot(RadialMenuAction.CYCLE_COLOR, "Color")
    )

    private val LIGHT_PAPER_COLORS: List<Long> = listOf(
        0xFF111827L, // Ink Black
        0xFF1D4ED8L, // Cobalt Blue
        0xFFDC2626L, // Crimson
        0xFF059669L, // Emerald
        0xFF7C3AEDL  // Violet
    )

    private val DARK_PAPER_COLORS: List<Long> = listOf(
        0xFFF8FAFCL, // Chalk White
        0xFF60A5FAL, // Sky
        0xFFF87171L, // Coral
        0xFF34D399L, // Mint
        0xFFC084FCL  // Lavender
    )

    /**
     * Maps a drag vector `(dx, dy)` relative to the menu origin to a wedge slot index.
     * Index `0` sits centered at the top (`-90°`), progressing clockwise.
     * Returns `-1` when inside the center cancel dead-zone or when [slotCount] <= 0.
     */
    fun slotIndexForVector(
        dx: Float,
        dy: Float,
        slotCount: Int = DEFAULT_SLOTS.size,
        deadZonePx: Float = 24f
    ): Int {
        if (slotCount <= 0) return -1
        val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
        if (!dist.isFinite() || dist < deadZonePx) return -1
        val sweep = 360f / slotCount.toFloat()
        // Raw angle in [0, 360) with 0 at top (-90° screen coords), clockwise positive.
        val rawDeg = (atan2(dy.toDouble(), dx.toDouble()) * (180.0 / PI)).toFloat()
        val shifted = ((rawDeg + 90f + sweep * 0.5f) % 360f + 360f) % 360f
        return (shifted / sweep).toInt().coerceIn(0, slotCount - 1)
    }

    /**
     * Returns `(startAngleDeg, sweepAngleDeg)` in Compose Canvas degrees (`0°` = 3 o'clock)
     * centered so slot `0` points straight up (`-90°`).
     */
    fun wedgeAngles(
        index: Int,
        slotCount: Int = DEFAULT_SLOTS.size,
        gapDeg: Float = WEDGE_GAP_DEG
    ): Pair<Float, Float> {
        val fullSweep = 360f / slotCount.toFloat()
        val centerDeg = -90f + index * fullSweep
        val effectiveSweep = (fullSweep - gapDeg).coerceAtLeast(1f)
        val startDeg = centerDeg - effectiveSweep * 0.5f
        return startDeg to effectiveSweep
    }

    /** Returns the center point `(x, y)` for a wedge's icon/label relative to menu center. */
    fun wedgeLabelCenter(
        index: Int,
        slotCount: Int,
        innerRadiusPx: Float,
        outerRadiusPx: Float
    ): Pair<Float, Float> {
        val fullSweep = 360f / slotCount.toFloat()
        val rad = Math.toRadians((-90.0 + index * fullSweep))
        val midR = (innerRadiusPx + outerRadiusPx) * 0.5f
        return (cos(rad) * midR).toFloat() to (sin(rad) * midR).toFloat()
    }

    /** Clamps the radial menu origin inside container bounds so no wedge clips off-screen. */
    fun clampedOrigin(
        rawX: Float,
        rawY: Float,
        containerWidthPx: Float,
        containerHeightPx: Float,
        outerRadiusPx: Float
    ): Pair<Int, Int> {
        if (containerWidthPx <= 0f || containerHeightPx <= 0f) {
            return rawX.roundToInt() to rawY.roundToInt()
        }
        val pad = outerRadiusPx + 8f
        val minX = minOf(pad, containerWidthPx * 0.5f)
        val maxX = maxOf(containerWidthPx - pad, containerWidthPx * 0.5f)
        val minY = minOf(pad, containerHeightPx * 0.5f)
        val maxY = maxOf(containerHeightPx - pad, containerHeightPx * 0.5f)
        return rawX.coerceIn(minX, maxX).roundToInt() to rawY.coerceIn(minY, maxY).roundToInt()
    }

    /** Cycles to the next quick study ink color contrasting with [isLightPaper]. */
    fun nextQuickColorArgb(currentArgb: Long, isLightPaper: Boolean): Long {
        val palette = if (isLightPaper) LIGHT_PAPER_COLORS else DARK_PAPER_COLORS
        val masked = currentArgb and 0xFFFFFFFFL
        val idx = palette.indexOfFirst { (it and 0xFFFFFFFFL) == masked }
        return palette[(idx + 1) % palette.size]
    }
}

/**
 * Strictly local state controller for [PointerRadialMenuOverlay].
 * Never read these fields in parent screen composition — read only in placement/draw lambdas.
 */
@Stable
internal class PointerRadialMenuState(
    private val scope: CoroutineScope,
    val slots: List<RadialMenuSlot> = RadialMenuGeometry.DEFAULT_SLOTS
) {
    var originX by mutableFloatStateOf(0f)
        private set
    var originY by mutableFloatStateOf(0f)
        private set
    var activeSlotIndex by mutableIntStateOf(-1)
        private set
    var isOpen by mutableStateOf(false)
        private set
    var containerWidthPx by mutableFloatStateOf(0f)
    var containerHeightPx by mutableFloatStateOf(0f)
    var outerRadiusPx by mutableFloatStateOf(240f)
    var deadZonePx by mutableFloatStateOf(64f)
    val revealProgress = Animatable(0f)
    private var animJob: Job? = null

    fun openAt(xPx: Float, yPx: Float) {
        val (cx, cy) = RadialMenuGeometry.clampedOrigin(
            rawX = xPx,
            rawY = yPx,
            containerWidthPx = containerWidthPx,
            containerHeightPx = containerHeightPx,
            outerRadiusPx = outerRadiusPx
        )
        originX = cx.toFloat()
        originY = cy.toFloat()
        activeSlotIndex = -1
        isOpen = true
        animJob?.cancel()
        animJob = scope.launch {
            revealProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessHigh
                )
            )
        }
    }

    fun updateDrag(xPx: Float, yPx: Float) {
        if (!isOpen) return
        activeSlotIndex = RadialMenuGeometry.slotIndexForVector(
            dx = xPx - originX,
            dy = yPx - originY,
            slotCount = slots.size,
            deadZonePx = deadZonePx
        )
    }

    fun commitAndClose(): RadialMenuSlot? {
        val chosen = if (isOpen && activeSlotIndex in slots.indices) slots[activeSlotIndex] else null
        closeInternal()
        return chosen
    }

    fun dismiss() {
        if (!isOpen) return
        closeInternal()
    }

    private fun closeInternal() {
        isOpen = false
        activeSlotIndex = -1
        animJob?.cancel()
        animJob = scope.launch {
            revealProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 120)
            )
        }
    }
}

@Composable
internal fun rememberPointerRadialMenuState(
    scope: CoroutineScope = rememberCoroutineScope()
): PointerRadialMenuState = remember(scope) { PointerRadialMenuState(scope) }

/**
 * v3.5.37 G2/G3: Always-mounted, zero-recomposition pointer-anchored radial wedge menu.
 * - Origin position is applied strictly in the Placement phase via `Modifier.offset { ... }`.
 * - Scale & opacity are applied strictly in the Draw phase via `Modifier.graphicsLayer { ... }`.
 * - Wedge arcs and icon/label bounds are pre-computed inside `Modifier.drawWithCache { ... }`
 *   using a single reusable [Path] reset with `Path.rewind()`.
 * - Parent screen and ink layers suffer ZERO recompositions during open, drag, and close.
 */
@Composable
internal fun PointerRadialMenuOverlay(
    state: PointerRadialMenuState,
    accentColor: Color,
    surfaceColor: Color,
    onSurfaceColor: Color,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val outerRadiusPx = with(density) { RadialMenuGeometry.OUTER_RADIUS_DP.dp.toPx() }
    val innerRadiusPx = with(density) { RadialMenuGeometry.INNER_RADIUS_DP.dp.toPx() }
    val deadZonePx = with(density) { RadialMenuGeometry.DEAD_ZONE_DP.dp.toPx() }
    val diameterDp = (RadialMenuGeometry.OUTER_RADIUS_DP * 2f + 16f).dp
    val halfDiameterPx = with(density) { (diameterDp.toPx() * 0.5f).roundToInt() }

    state.outerRadiusPx = outerRadiusPx
    state.deadZonePx = deadZonePx

    val labelPaint = remember(onSurfaceColor, density.density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 11f * density.density
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = onSurfaceColor.toArgb()
        }
    }
    val activeLabelColorArgb = remember { Color.White.toArgb() }
    val inactiveLabelColorArgb = remember(onSurfaceColor) { onSurfaceColor.toArgb() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(30f)
            .onSizeChanged { size ->
                state.containerWidthPx = size.width.toFloat()
                state.containerHeightPx = size.height.toFloat()
            }
    ) {
        Spacer(
            modifier = Modifier
                .size(diameterDp)
                .offset {
                    IntOffset(
                        x = state.originX.roundToInt() - halfDiameterPx,
                        y = state.originY.roundToInt() - halfDiameterPx
                    )
                }
                .graphicsLayer {
                    val p = state.revealProgress.value.coerceIn(0f, 1.15f)
                    val s = 0.72f + 0.28f * p
                    scaleX = s
                    scaleY = s
                    alpha = p.coerceIn(0f, 1f)
                }
                .drawWithCache {
                    val center = Offset(size.width * 0.5f, size.height * 0.5f)
                    val outerRect = Rect(center = center, radius = outerRadiusPx)
                    val innerRect = Rect(center = center, radius = innerRadiusPx)
                    val wedgePath = Path()
                    val count = state.slots.size
                    val wedgeAngles = Array(count) { idx ->
                        RadialMenuGeometry.wedgeAngles(idx, count)
                    }
                    val labelCenters = Array(count) { idx ->
                        val (lx, ly) = RadialMenuGeometry.wedgeLabelCenter(
                            index = idx,
                            slotCount = count,
                            innerRadiusPx = innerRadiusPx,
                            outerRadiusPx = outerRadiusPx
                        )
                        Offset(center.x + lx, center.y + ly)
                    }
                    val borderStroke = Stroke(
                        width = 1.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                    val textOffsetY = (labelPaint.descent() + labelPaint.ascent()) * 0.5f
                    val baseFill = surfaceColor.copy(alpha = 0.94f)
                    val activeFill = accentColor.copy(alpha = 0.96f)
                    val ringStrokeColor = onSurfaceColor.copy(alpha = 0.16f)

                    onDrawBehind {
                        if (state.revealProgress.value <= 0.005f) return@onDrawBehind
                        val activeIdx = state.activeSlotIndex

                        for (i in 0 until count) {
                            val (startDeg, sweepDeg) = wedgeAngles[i]
                            val isActive = i == activeIdx
                            wedgePath.rewind()
                            wedgePath.arcTo(outerRect, startDeg, sweepDeg, forceMoveTo = true)
                            wedgePath.arcTo(innerRect, startDeg + sweepDeg, -sweepDeg, forceMoveTo = false)
                            wedgePath.close()

                            drawPath(
                                path = wedgePath,
                                color = if (isActive) activeFill else baseFill
                            )
                            drawPath(
                                path = wedgePath,
                                color = if (isActive) Color.White.copy(alpha = 0.72f) else ringStrokeColor,
                                style = borderStroke
                            )

                            val pos = labelCenters[i]
                            labelPaint.color = if (isActive) activeLabelColorArgb else inactiveLabelColorArgb
                            drawContext.canvas.nativeCanvas.drawText(
                                state.slots[i].label,
                                pos.x,
                                pos.y - textOffsetY,
                                labelPaint
                            )
                        }

                        // Center cancel dead-zone indicator.
                        drawCircle(
                            color = if (activeIdx == -1) surfaceColor.copy(alpha = 0.92f) else surfaceColor.copy(alpha = 0.70f),
                            radius = deadZonePx,
                            center = center
                        )
                        drawCircle(
                            color = ringStrokeColor,
                            radius = deadZonePx,
                            center = center,
                            style = borderStroke
                        )
                    }
                }
        )
    }
}
