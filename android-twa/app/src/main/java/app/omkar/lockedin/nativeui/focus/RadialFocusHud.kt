package app.omkar.lockedin.nativeui.focus

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

val HudObsidian = Color(0xFF12141F)
val HudIndigo = Color(0xFF6366F1)
val HudCyan = Color(0xFF38BDF8)
val HudTextPrimary = Color(0xFFF8FAFC)
val HudTextSecondary = Color(0xFF94A3B8)

enum class RadialHudAction(val defaultLabel: String) {
    PAUSE_RESUME("Pause / Resume"),
    INCREMENT_QUESTION("+1 Question Lap"),
    FLAG_MISTAKE("Flag Mistake"),
    TOGGLE_SOUNDSCAPE("Soundscape"),
    OPEN_APP("Open LOCKED-IN"),
    HIDE_BUBBLE("Hide Bubble")
}

data class RadialNodeSpec(
    val action: RadialHudAction,
    val label: String,
    val icon: ImageVector?,
    val badgeText: String? = null,
    val activeAccent: Color = HudIndigo
)

fun buildRadialNodes(isRunning: Boolean, isSoundscapePlaying: Boolean): List<RadialNodeSpec> = listOf(
    RadialNodeSpec(
        action = RadialHudAction.PAUSE_RESUME,
        label = if (isRunning) "Pause Timer" else "Resume Timer",
        icon = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
        activeAccent = HudIndigo
    ),
    RadialNodeSpec(
        action = RadialHudAction.INCREMENT_QUESTION,
        label = "+1 Question Lap",
        icon = null,
        badgeText = "+1 Q",
        activeAccent = Color(0xFF10B981)
    ),
    RadialNodeSpec(
        action = RadialHudAction.FLAG_MISTAKE,
        label = "Flag Mistake",
        icon = Icons.Rounded.Flag,
        activeAccent = Color(0xFFF59E0B)
    ),
    RadialNodeSpec(
        action = RadialHudAction.TOGGLE_SOUNDSCAPE,
        label = if (isSoundscapePlaying) "Mute Soundscape" else "Play Soundscape",
        icon = Icons.Rounded.Headphones,
        activeAccent = HudCyan
    ),
    RadialNodeSpec(
        action = RadialHudAction.OPEN_APP,
        label = "Open LOCKED-IN",
        icon = Icons.Rounded.OpenInNew,
        activeAccent = HudIndigo
    ),
    RadialNodeSpec(
        action = RadialHudAction.HIDE_BUBBLE,
        label = "Hide Bubble",
        icon = Icons.Rounded.VisibilityOff,
        activeAccent = HudTextSecondary
    )
)

fun computeRadialNodeOffsets(radiusPx: Float, count: Int = 6): List<Offset> {
    if (count <= 0) return emptyList()
    return List(count) { idx ->
        val angleRad = (-90.0 + idx * (360.0 / count)) * PI / 180.0
        Offset(
            x = (cos(angleRad) * radiusPx).toFloat(),
            y = (sin(angleRad) * radiusPx).toFloat()
        )
    }
}

fun findNearestRadialNodeIndex(
    pointerFromCenter: Offset,
    nodeOffsets: List<Offset>,
    deadzonePx: Float
): Int? {
    val distFromCenter = hypot(pointerFromCenter.x, pointerFromCenter.y)
    if (distFromCenter < deadzonePx || nodeOffsets.isEmpty()) return null
    var bestIdx = 0
    var bestDist = Float.MAX_VALUE
    for (i in nodeOffsets.indices) {
        val node = nodeOffsets[i]
        val d = hypot(pointerFromCenter.x - node.x, pointerFromCenter.y - node.y)
        if (d < bestDist) {
            bestDist = d
            bestIdx = i
        }
    }
    return bestIdx
}

@Composable
fun DockedFocusOrb(
    snapshot: FocusSessionSnapshot,
    onDragDelta: (dx: Float, dy: Float) -> Unit,
    onDragFinished: () -> Unit,
    onExpandRequested: () -> Unit
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val touchSlopPx = with(density) { 8.dp.toPx() }

    Box(
        modifier = Modifier
            .size(72.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var totalDrag = 0f
                    var isDragging = false
                    var holdTriggered = false

                    val holdJob = scope.launch {
                        delay(260L)
                        if (!isDragging) {
                            holdTriggered = true
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            onExpandRequested()
                        }
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            holdJob.cancel()
                            if (isDragging) {
                                onDragFinished()
                            } else if (!holdTriggered) {
                                onExpandRequested()
                            }
                            break
                        }
                        val delta = change.positionChange()
                        totalDrag += hypot(delta.x, delta.y)
                        if (!holdTriggered && totalDrag > touchSlopPx) {
                            isDragging = true
                            holdJob.cancel()
                            change.consume()
                            onDragDelta(delta.x, delta.y)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(CircleShape)
                .background(HudObsidian),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 3.5.dp.toPx()
                val inset = strokeWidth / 2f + 2.dp.toPx()
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val topLeft = Offset(inset, inset)

                // Subtle outer glow
                drawCircle(
                    color = HudIndigo.copy(alpha = if (snapshot.isRunning) 0.20f else 0.10f),
                    radius = size.minDimension / 2f
                )
                // Track ring
                drawArc(
                    color = Color(0xFF252A40),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                // Active Indigo progress ring
                drawArc(
                    brush = Brush.sweepGradient(listOf(HudIndigo, HudCyan, HudIndigo)),
                    startAngle = -90f,
                    sweepAngle = (snapshot.progress * 360f).coerceIn(4f, 360f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = snapshot.formattedTime,
                    style = TextStyle(
                        color = HudTextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    maxLines = 1
                )
                if (snapshot.isPaused) {
                    Text(
                        text = "PAUSED",
                        style = TextStyle(
                            color = HudCyan,
                            fontSize = 7.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun ExpandedRadialFocusHud(
    snapshot: FocusSessionSnapshot,
    isSoundscapePlaying: Boolean,
    onExecuteAction: (RadialHudAction) -> Unit,
    onCollapse: () -> Unit
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val nodes = remember(snapshot.isRunning, isSoundscapePlaying) {
        buildRadialNodes(snapshot.isRunning, isSoundscapePlaying)
    }

    var highlightedIndex by remember { mutableStateOf<Int?>(null) }
    var previousHapticIndex by remember { mutableStateOf<Int?>(null) }

    val fanOutScale by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "radial_fan_out"
    )

    LaunchedEffect(highlightedIndex) {
        if (highlightedIndex != null && highlightedIndex != previousHapticIndex) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
        previousHapticIndex = highlightedIndex
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB807080F))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCollapse
            ),
        contentAlignment = Alignment.Center
    ) {
        val centerOffset = remember(constraints.maxWidth, constraints.maxHeight) {
            Offset(constraints.maxWidth / 2f, constraints.maxHeight / 2f)
        }
        val radiusPx = with(density) { 122.dp.toPx() } * fanOutScale
        val deadzonePx = with(density) { 30.dp.toPx() }
        val nodeOffsets = remember(radiusPx) { computeRadialNodeOffsets(radiusPx, nodes.size) }

        // Full-screen rotary & up/down hold-drag gesture layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(nodeOffsets, nodes) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val initialPointer = down.position - centerOffset
                        val initialIdx = findNearestRadialNodeIndex(initialPointer, nodeOffsets, deadzonePx)
                        if (initialIdx != null) {
                            highlightedIndex = initialIdx
                        }

                        var moved = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                val selected = highlightedIndex
                                highlightedIndex = null
                                if (selected != null) {
                                    onExecuteAction(nodes[selected].action)
                                } else if (!moved) {
                                    onCollapse()
                                }
                                break
                            }
                            val delta = change.positionChange()
                            if (hypot(delta.x, delta.y) > 2f) {
                                moved = true
                            }
                            val fromCenter = change.position - centerOffset
                            highlightedIndex = findNearestRadialNodeIndex(fromCenter, nodeOffsets, deadzonePx)
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // Vector spokes connecting center hub to each satellite node
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                nodeOffsets.forEachIndexed { idx, offset ->
                    val isHighlighted = idx == highlightedIndex
                    val nodeCenter = center + offset
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = if (isHighlighted) {
                                listOf(HudIndigo, HudCyan)
                            } else {
                                listOf(HudIndigo.copy(alpha = 0.45f), HudCyan.copy(alpha = 0.18f))
                            },
                            start = center,
                            end = nodeCenter
                        ),
                        start = center,
                        end = nodeCenter,
                        strokeWidth = if (isHighlighted) 3.dp.toPx() else 1.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // 6 Satellite Nodes
            nodes.forEachIndexed { idx, spec ->
                val offset = nodeOffsets[idx]
                val isHighlighted = idx == highlightedIndex
                val nodeScale by animateFloatAsState(
                    targetValue = if (isHighlighted) 1.18f else 1.0f,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "node_scale_$idx"
                )
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(offset.x.roundToInt(), offset.y.roundToInt())
                        }
                        .scale(nodeScale)
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(if (isHighlighted) Color(0xFF1A1F36) else HudObsidian)
                        .border(
                            width = if (isHighlighted) 2.5.dp else 1.2.dp,
                            color = if (isHighlighted) HudCyan else HudIndigo.copy(alpha = 0.55f),
                            shape = CircleShape
                        )
                        .clickable { onExecuteAction(spec.action) },
                    contentAlignment = Alignment.Center
                ) {
                    if (spec.icon != null) {
                        Icon(
                            imageVector = spec.icon,
                            contentDescription = spec.label,
                            tint = if (isHighlighted) HudCyan else HudTextPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    } else if (spec.badgeText != null) {
                        Text(
                            text = spec.badgeText,
                            style = TextStyle(
                                color = if (isHighlighted) HudCyan else spec.activeAccent,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        )
                    }
                }
            }

            // Center Timer Hub
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .background(HudObsidian)
                        .clickable { onCollapse() },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 4.dp.toPx()
                        val inset = strokeWidth / 2f + 2.dp.toPx()
                        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                        val topLeft = Offset(inset, inset)
                        drawArc(
                            color = Color(0xFF252A40),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        drawArc(
                            brush = Brush.sweepGradient(listOf(HudIndigo, HudCyan, HudIndigo)),
                            startAngle = -90f,
                            sweepAngle = (snapshot.progress * 360f).coerceIn(4f, 360f),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = snapshot.formattedTime,
                            style = TextStyle(
                                color = HudTextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            )
                        )
                        Text(
                            text = "${snapshot.sessionQuestionsSolved} Qs",
                            style = TextStyle(
                                color = HudCyan,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }

            // Highlighted Action Label below Center Hub
            val activeLabel = highlightedIndex?.let { nodes[it].label }
                ?: "Drag to select • Tap outside to dock"
            Box(
                modifier = Modifier
                    .offset { IntOffset(0, with(density) { 196.dp.roundToPx() }) }
                    .clip(RoundedCornerShape(50))
                    .background(HudObsidian.copy(alpha = 0.92f))
                    .border(
                        width = 1.dp,
                        color = if (highlightedIndex != null) HudCyan.copy(alpha = 0.7f) else HudIndigo.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(50)
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = activeLabel,
                    style = TextStyle(
                        color = if (highlightedIndex != null) HudCyan else HudTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1
                )
            }
        }
    }
}
