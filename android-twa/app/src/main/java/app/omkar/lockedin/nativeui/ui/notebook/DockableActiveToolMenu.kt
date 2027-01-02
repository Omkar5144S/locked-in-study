package app.omkar.lockedin.nativeui.ui.notebook

import androidx.annotation.Keep
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * v3.6.8 G4: 4-edge docking targets for [DockableActiveToolMenu].
 * Defaults to [BOTTOM] for one-handed reach on tall phones.
 */
@Keep
enum class DockEdge {
    BOTTOM,
    TOP,
    LEFT,
    RIGHT
}

/**
 * Pure snap math for [DockableActiveToolMenu].
 */
@Keep
object DockableToolMenuMath {
    fun nearestEdge(
        x: Float,
        y: Float,
        containerWidth: Float,
        containerHeight: Float
    ): DockEdge {
        if (containerWidth <= 0f || containerHeight <= 0f) return DockEdge.BOTTOM
        val normX = (x / containerWidth).coerceIn(0f, 1f)
        val normY = (y / containerHeight).coerceIn(0f, 1f)
        val dTop = normY
        val dBottom = 1f - normY
        val dLeft = normX
        val dRight = 1f - normX
        return when (minOf(dBottom, dTop, dLeft, dRight)) {
            dBottom -> DockEdge.BOTTOM
            dTop -> DockEdge.TOP
            dLeft -> DockEdge.LEFT
            else -> DockEdge.RIGHT
        }
    }

    fun isHorizontal(edge: DockEdge): Boolean = edge == DockEdge.BOTTOM || edge == DockEdge.TOP
}

/**
 * v3.6.8 G4: Compact, 4-edge draggable active-tool dock that defaults to [DockEdge.BOTTOM]
 * for one-handed reach and snaps with spring physics.
 *
 * Strictly leaf-scoped ephemeral state: drag offsets and snap target live inside this
 * composable's `remember` state and are NEVER hoisted to a ViewModel.
 */
@Composable
fun DockableActiveToolMenu(
    modifier: Modifier = Modifier,
    initialEdge: DockEdge = DockEdge.BOTTOM,
    isHighTierGpu: Boolean = rememberIsHighTierGpu(),
    onEdgeSnapped: ((DockEdge) -> Unit)? = null,
    content: @Composable RowScope.() -> Unit
) {
    val palette = LocalLockedInPalette.current
    val interactive = LocalFocusChromeInteractive.current
    val latestInteractive by rememberUpdatedState(interactive)
    val scope = rememberCoroutineScope()
    var dockedEdge by remember(initialEdge) { mutableStateOf(initialEdge) }
    var isDragging by remember { mutableStateOf(false) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    val dragAccum = remember { FloatArray(2) }
    val offsetXAnim = remember { Animatable(0f) }
    val offsetYAnim = remember { Animatable(0f) }
    val activeSnapJobs = remember { arrayOfNulls<Job>(2) }
    val backdropAlpha = SpatialGpuPolicy.dockBackdropAlpha(isHighTierGpu)

    val alignment = when (dockedEdge) {
        DockEdge.BOTTOM -> Alignment.BottomCenter
        DockEdge.TOP -> Alignment.TopCenter
        DockEdge.LEFT -> Alignment.CenterStart
        DockEdge.RIGHT -> Alignment.CenterEnd
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .padding(12.dp)
    ) {
        val containerModifier = Modifier
            .align(alignment)
            .offset {
                IntOffset(
                    x = offsetXAnim.value.roundToInt(),
                    y = offsetYAnim.value.roundToInt()
                )
            }
            .graphicsLayer {
                scaleX = if (isDragging) 1.03f else 1f
                scaleY = if (isDragging) 1.03f else 1f
                shadowElevation = if (isDragging) 12f else 4f
            }
            .clip(RoundedCornerShape(Dimens.radiusLg))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = backdropAlpha))
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusLg))
            .semantics { contentDescription = "Dockable tool menu docked ${dockedEdge.name.lowercase()}" }
            .pointerInput(containerSize, dockedEdge) {
                var dragStartedInteractive = false
                detectDragGestures(
                    onDragStart = {
                        dragStartedInteractive = latestInteractive
                        if (dragStartedInteractive) {
                            activeSnapJobs[0]?.cancel()
                            activeSnapJobs[1]?.cancel()
                            isDragging = true
                            dragAccum[0] = offsetXAnim.value
                            dragAccum[1] = offsetYAnim.value
                        }
                    },
                    onDragCancel = {
                        if (dragStartedInteractive) {
                            dragStartedInteractive = false
                            isDragging = false
                            dragAccum[0] = 0f
                            dragAccum[1] = 0f
                            val snapSpec = spring<Float>(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                            activeSnapJobs[0] = scope.launch { offsetXAnim.animateTo(0f, animationSpec = snapSpec) }
                            activeSnapJobs[1] = scope.launch { offsetYAnim.animateTo(0f, animationSpec = snapSpec) }
                        }
                    },
                    onDragEnd = {
                        if (dragStartedInteractive) {
                            dragStartedInteractive = false
                            val w = containerSize.width.toFloat().coerceAtLeast(1f)
                            val h = containerSize.height.toFloat().coerceAtLeast(1f)
                            val anchorX = when (dockedEdge) {
                                DockEdge.LEFT -> w * 0.1f
                                DockEdge.RIGHT -> w * 0.9f
                                else -> w * 0.5f
                            }
                            val anchorY = when (dockedEdge) {
                                DockEdge.TOP -> h * 0.1f
                                DockEdge.BOTTOM -> h * 0.9f
                                else -> h * 0.5f
                            }
                            val next = DockableToolMenuMath.nearestEdge(
                                x = anchorX + dragAccum[0],
                                y = anchorY + dragAccum[1],
                                containerWidth = w,
                                containerHeight = h
                            )
                            dockedEdge = next
                            dragAccum[0] = 0f
                            dragAccum[1] = 0f
                            isDragging = false
                            val snapSpec = spring<Float>(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                            activeSnapJobs[0] = scope.launch { offsetXAnim.animateTo(0f, animationSpec = snapSpec) }
                            activeSnapJobs[1] = scope.launch { offsetYAnim.animateTo(0f, animationSpec = snapSpec) }
                            onEdgeSnapped?.invoke(next)
                        }
                    },
                    onDrag = { change, dragAmount ->
                        if (dragStartedInteractive) {
                            change.consume()
                            dragAccum[0] += dragAmount.x
                            dragAccum[1] += dragAmount.y
                            val nextX = dragAccum[0]
                            val nextY = dragAccum[1]
                            scope.launch {
                                offsetXAnim.snapTo(nextX)
                                offsetYAnim.snapTo(nextY)
                            }
                        }
                    }
                )
            }
            .padding(horizontal = 10.dp, vertical = 6.dp)

        if (DockableToolMenuMath.isHorizontal(dockedEdge)) {
            Row(
                modifier = containerModifier,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DockGripDots(tint = palette.textMuted)
                content()
            }
        } else {
            Column(
                modifier = containerModifier,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DockGripDots(tint = palette.textMuted)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = content
                )
            }
        }
    }
}

@Composable
private fun DockGripDots(tint: Color) {
    Canvas(
        modifier = Modifier
            .size(width = 10.dp, height = 16.dp)
            .semantics { contentDescription = "Drag tool menu" }
    ) {
        val r = 1.6.dp.toPx()
        val xs = floatArrayOf(size.width * 0.25f, size.width * 0.75f)
        val ys = floatArrayOf(size.height * 0.2f, size.height * 0.5f, size.height * 0.8f)
        for (x in xs) {
            for (y in ys) {
                drawCircle(color = tint, radius = r, center = Offset(x, y))
            }
        }
    }
}

/**
 * v3.6.8 G4: Zero-relayout UI chrome wrapper that fades controls via `Modifier.graphicsLayer`
 * alpha instead of adding/removing Compose elements, preventing canvas relayout mid-stroke.
 */
@Composable
fun CanvasFocusChrome(
    isStrokeActive: Boolean,
    modifier: Modifier = Modifier,
    dimmedAlpha: Float = 0.08f,
    content: @Composable BoxScope.() -> Unit
) {
    val alpha by animateFloatAsState(
        targetValue = if (isStrokeActive) dimmedAlpha.coerceIn(0f, 1f) else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "canvas_focus_chrome_alpha"
    )
    val interactive = SpatialGpuPolicy.isChromeInteractive(alpha)
    val hideA11y = SpatialGpuPolicy.shouldHideChromeFromAccessibility(alpha)
    Box(
        modifier = modifier
            .graphicsLayer { this.alpha = alpha }
            .semantics {
                contentDescription = "Canvas focus chrome"
                if (hideA11y) {
                    hideFromAccessibility()
                }
            }
    ) {
        CompositionLocalProvider(LocalFocusChromeInteractive provides interactive) {
            content()
        }
    }
}
