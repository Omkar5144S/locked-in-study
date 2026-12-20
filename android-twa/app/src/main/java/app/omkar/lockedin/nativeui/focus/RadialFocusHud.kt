package app.omkar.lockedin.nativeui.focus
import app.omkar.lockedin.nativeui.ui.theme.Dimens

import android.view.HapticFeedbackConstants
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
private fun rememberReducedMotionFlag(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}

// Cyberpunk Tactical HUD palette
// K11: Intentional per-feature Radial Focus HUD high-contrast dark palette.
val HudObsidian = Color(0xFF070911)
val HudGlassNode = Color(0xFF0B0E1A)
val HudBezel = Color(0xFF1E293B)
val HudCyan = Color(0xFF00F5D4)
val HudCyanElectric = Color(0xFF00E5FF)
val HudIceBlue = Color(0xFF38BDF8)
val HudGold = Color(0xFFFACC15)
val HudCrimson = Color(0xFFFF2A85)
val HudViolet = Color(0xFFA855F7)
val HudAmber = Color(0xFFF59E0B)
val HudTextPrimary = Color(0xFFE6FFFA)
val HudTextSecondary = Color(0xFF94A3B8)

enum class RadialHudAction(val defaultLabel: String) {
    PAUSE_RESUME("Pause / Resume"),
    INCREMENT_QUESTION("+1 Question Lap"),
    FLAG_MISTAKE("Flag Mistake"),
    TOGGLE_SOUNDSCAPE("Soundscape"),
    OPEN_NOTES("Notes / Scratchpad"),
    OPEN_APP("Open LOCKED-IN"),
    HIDE_BUBBLE("Hide Bubble")
}

data class RadialNodeSpec(
    val action: RadialHudAction,
    val label: String,
    val icon: ImageVector?,
    val badgeText: String? = null,
    val activeAccent: Color = HudCyan
)

fun buildRadialNodes(isRunning: Boolean, isSoundscapePlaying: Boolean): List<RadialNodeSpec> = listOf(
    RadialNodeSpec(
        action = RadialHudAction.PAUSE_RESUME,
        label = if (isRunning) "Pause Timer" else "Resume Timer",
        icon = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
        activeAccent = HudGold
    ),
    RadialNodeSpec(
        action = RadialHudAction.INCREMENT_QUESTION,
        label = "+1 Question Lap",
        icon = null,
        badgeText = "+1 Q",
        activeAccent = HudCyan
    ),
    RadialNodeSpec(
        action = RadialHudAction.FLAG_MISTAKE,
        label = "Flag Mistake",
        icon = Icons.Rounded.Flag,
        activeAccent = HudCrimson
    ),
    RadialNodeSpec(
        action = RadialHudAction.TOGGLE_SOUNDSCAPE,
        label = if (isSoundscapePlaying) "Mute Soundscape" else "Play Soundscape",
        icon = Icons.Rounded.Headphones,
        activeAccent = HudViolet
    ),
    RadialNodeSpec(
        action = RadialHudAction.OPEN_NOTES,
        label = "Notes / Scratchpad",
        icon = Icons.Rounded.MenuBook,
        activeAccent = HudCyanElectric
    ),
    RadialNodeSpec(
        action = RadialHudAction.OPEN_APP,
        label = "Open LOCKED-IN",
        icon = Icons.Rounded.OpenInNew,
        activeAccent = HudIceBlue
    ),
    RadialNodeSpec(
        action = RadialHudAction.HIDE_BUBBLE,
        label = "Hide Bubble",
        icon = Icons.Rounded.VisibilityOff,
        activeAccent = HudAmber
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

private fun DrawScope.drawSegmentedProgressArc(
    progress: Float,
    insetPx: Float,
    strokeWidthPx: Float,
    segmentCount: Int = 24,
    gapDegrees: Float = 4f,
    isRunning: Boolean = true
) {
    val arcSize = Size(size.width - insetPx * 2f, size.height - insetPx * 2f)
    val topLeft = Offset(insetPx, insetPx)
    val step = 360f / segmentCount
    val segSweep = (step - gapDegrees).coerceAtLeast(2f)
    val activeSweep = (progress * 360f).coerceIn(segSweep, 360f)

    for (i in 0 until segmentCount) {
        val startAngle = -90f + i * step + gapDegrees / 2f
        val relAngle = i * step
        val isLit = relAngle < activeSweep

        // Inactive track segment
        drawArc(
            color = HudBezel.copy(alpha = 0.75f),
            startAngle = startAngle,
            sweepAngle = segSweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidthPx, cap = StrokeCap.Butt)
        )

        if (isLit) {
            // Subtle outer bloom behind lit segment
            drawArc(
                color = HudCyanElectric.copy(alpha = if (isRunning) 0.24f else 0.12f),
                startAngle = startAngle,
                sweepAngle = segSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidthPx * 2.2f, cap = StrokeCap.Butt)
            )
            // Crisp surgical cyan segment
            drawArc(
                brush = Brush.sweepGradient(listOf(HudCyan, HudCyanElectric, HudCyan)),
                startAngle = startAngle,
                sweepAngle = segSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidthPx, cap = StrokeCap.Butt)
            )
        }
    }
}

@Composable
private fun subjectColorForTag(subjectTag: String): Color {
    val s = subjectTag.lowercase()
    return when {
        s.contains("phys") -> HudIceBlue
        s.contains("chem") -> HudViolet
        s.contains("math") -> HudGold
        s.contains("inf") || s.contains("cs") -> HudCyan
        else -> HudCyan
    }
}

@Composable
fun DockedFocusOrb(
    snapshot: FocusSessionSnapshot,
    onDragDelta: (dx: Float, dy: Float) -> Unit,
    onDragFinished: () -> Unit,
    onSingleTapRequested: () -> Unit,
    onLongPressRequested: () -> Unit
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val touchSlopPx = with(density) { 8.dp.toPx() }
    val subjectColor = subjectColorForTag(snapshot.subjectTag)
    val reducedMotion = rememberReducedMotionFlag()

    var breathScale: Float
    var breathAlpha: Float
    if (reducedMotion) {
        breathScale = 1f
        breathAlpha = if (snapshot.isRunning) 0.65f else 0.25f
    } else {
        val transition = rememberInfiniteTransition(label = "hud_pill_breathing")
        breathScale = transition.animateFloat(
            initialValue = 1f,
            targetValue = if (snapshot.isRunning) 1.035f else 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600),
                repeatMode = RepeatMode.Reverse
            ),
            label = "hud_breath_scale"
        ).value
        breathAlpha = transition.animateFloat(
            initialValue = 0.28f,
            targetValue = if (snapshot.isRunning) 0.65f else 0.25f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600),
                repeatMode = RepeatMode.Reverse
            ),
            label = "hud_breath_alpha"
        ).value
    }

    Box(
        modifier = Modifier
            .size(width = 124.dp, height = 52.dp)
            .graphicsLayer {
                scaleX = breathScale
                scaleY = breathScale
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var totalDrag = 0f
                    var isDragging = false
                    var holdTriggered = false

                    val holdJob = scope.launch {
                        delay(340L)
                        if (!isDragging) {
                            holdTriggered = true
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            onLongPressRequested()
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
                                onSingleTapRequested()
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
        // Translucent dark-glass HUD pill with live glowing radial progress arc + subject dot
        Row(
            modifier = Modifier
                .size(width = 118.dp, height = 44.dp)
                .clip(RoundedCornerShape(50))
                .background(HudObsidian.copy(alpha = 0.96f))
                .border(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        listOf(
                            subjectColor.copy(alpha = breathAlpha),
                            HudCyan.copy(alpha = breathAlpha * 0.7f)
                        )
                    ),
                    shape = RoundedCornerShape(50)
                )
                .padding(horizontal = Dimens.space2),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier.size(26.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 2.4.dp.toPx()
                    val inset = strokeWidth / 2f + 1.dp.toPx()
                    drawCircle(
                        color = HudBezel,
                        radius = (size.minDimension / 2f) - inset,
                        style = Stroke(width = strokeWidth)
                    )
                    drawSegmentedProgressArc(
                        progress = snapshot.progress,
                        insetPx = inset,
                        strokeWidthPx = strokeWidth,
                        segmentCount = 16,
                        gapDegrees = 4.5f,
                        isRunning = snapshot.isRunning
                    )
                }
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(subjectColor)
                )
            }

            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = snapshot.formattedTime,
                    style = TextStyle(
                        color = HudTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        fontFeatureSettings = "tnum",
                        letterSpacing = 0.4.sp,
                        shadow = Shadow(
                            color = HudCyan.copy(alpha = 0.5f),
                            blurRadius = 8f
                        )
                    ),
                    maxLines = 1
                )
                if (snapshot.isPaused) {
                    Text(
                        text = "PAUSED",
                        style = TextStyle(
                            color = HudGold,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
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
fun FloatingQuickControlCard(
    snapshot: FocusSessionSnapshot,
    dockedX: Int,
    dockedY: Int,
    screenWidthPx: Int,
    screenHeightPx: Int,
    onPauseResume: () -> Unit,
    onAddFiveMinutes: () -> Unit,
    onQuickMistakeNote: () -> Unit,
    onReturnToApp: () -> Unit,
    onDismiss: () -> Unit
) {
    val density = LocalDensity.current
    val reducedMotion = rememberReducedMotionFlag()
    val subjectColor = subjectColorForTag(snapshot.subjectTag)
    val cardW = 246.dp
    val cardWPx = with(density) { cardW.toPx() }
    val cardHPx = with(density) { 188.dp.toPx() }
    val targetX = ((dockedX.toFloat()).coerceIn(16f, (screenWidthPx - cardWPx - 16f).coerceAtLeast(16f))).roundToInt()
    val targetY = ((dockedY.toFloat()).coerceIn(64f, (screenHeightPx - cardHPx - 64f).coerceAtLeast(64f))).roundToInt()

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(150)) + scaleIn(
                initialScale = 0.86f,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
            ),
            exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(120)) + scaleOut(targetScale = 0.86f),
            modifier = Modifier.offset { IntOffset(targetX, targetY) }
        ) {
            Column(
                modifier = Modifier
                    .width(cardW)
                    .clip(RoundedCornerShape(Dimens.radiusLg))
                    .background(HudObsidian.copy(alpha = 0.96f))
                    .border(1.2.dp, subjectColor.copy(alpha = 0.55f), RoundedCornerShape(Dimens.radiusLg))
                    .pointerInput(Unit) {
                        // Consume taps on the HUD card so they do not dismiss via the scrim beneath.
                        detectTapGestures { }
                    }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(subjectColor))
                        Text(
                            text = snapshot.subjectTag.ifBlank { "Focus Session" },
                            style = TextStyle(color = HudTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        )
                    }
                    Text(
                        text = snapshot.formattedTime,
                        style = TextStyle(
                            color = HudTextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    QuickCardActionChip(
                        label = if (snapshot.isRunning) "Pause" else "Resume",
                        accent = HudGold,
                        icon = if (snapshot.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        modifier = Modifier.weight(1f),
                        onClick = onPauseResume
                    )
                    QuickCardActionChip(
                        label = "+5m",
                        accent = HudCyan,
                        icon = Icons.Rounded.Add,
                        modifier = Modifier.weight(1f),
                        onClick = onAddFiveMinutes
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    QuickCardActionChip(
                        label = "Mistake Note",
                        accent = HudCrimson,
                        icon = Icons.Rounded.Flag,
                        modifier = Modifier.weight(1f),
                        onClick = onQuickMistakeNote
                    )
                    QuickCardActionChip(
                        label = "LOCKED-IN",
                        accent = HudIceBlue,
                        icon = Icons.Rounded.OpenInNew,
                        modifier = Modifier.weight(1f),
                        onClick = onReturnToApp
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickCardActionChip(
    label: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusSm))
            .clickable(onClick = onClick)
            .padding(horizontal = Dimens.space2, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = TextStyle(color = HudTextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            maxLines = 1
        )
    }
}

@Composable
fun CenterFocusRingOverlay(
    snapshot: FocusSessionSnapshot,
    isSoundscapePlaying: Boolean,
    startOffsetX: Float,
    startOffsetY: Float,
    onToggleStrictBlocker: () -> Unit,
    onPauseResume: () -> Unit,
    onDragReleaseToEdge: (releaseScreenX: Float, releaseScreenY: Float) -> Unit,
    onCollapse: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val subjectColor = subjectColorForTag(snapshot.subjectTag)
    val reducedMotion = rememberReducedMotionFlag()
    val ringOffsetX = remember { Animatable(if (reducedMotion) 0f else startOffsetX) }
    val ringOffsetY = remember { Animatable(if (reducedMotion) 0f else startOffsetY) }
    val ringScale = remember { Animatable(if (reducedMotion) 1f else 0.55f) }
    val springSpec = remember { SpringSpec<Float>(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow) }

    LaunchedEffect(Unit) {
        if (reducedMotion) return@LaunchedEffect
        launch { ringOffsetX.animateTo(0f, springSpec) }
        launch { ringOffsetY.animateTo(0f, springSpec) }
        launch { ringScale.animateTo(1f, springSpec) }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.48f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCollapse
            ),
        contentAlignment = Alignment.Center
    ) {
        val centerScreenX = constraints.maxWidth / 2f
        val centerScreenY = constraints.maxHeight / 2f

        Box(
            modifier = Modifier
                .size(216.dp)
                .graphicsLayer {
                    translationX = ringOffsetX.value
                    translationY = ringOffsetY.value
                    scaleX = ringScale.value
                    scaleY = ringScale.value
                }
                .clip(CircleShape)
                .background(HudObsidian.copy(alpha = 0.96f))
                .border(2.dp, subjectColor.copy(alpha = 0.7f), CircleShape)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDrag = { change, dragAmount ->
                            change.consume()
                            scope.launch {
                                ringOffsetX.snapTo(ringOffsetX.value + dragAmount.x)
                                ringOffsetY.snapTo(ringOffsetY.value + dragAmount.y)
                            }
                        },
                        onDragEnd = {
                            val releaseX = centerScreenX + ringOffsetX.value
                            val releaseY = centerScreenY + ringOffsetY.value
                            if (hypot(ringOffsetX.value, ringOffsetY.value) > 110f) {
                                onDragReleaseToEdge(releaseX, releaseY)
                            } else {
                                scope.launch {
                                    launch { ringOffsetX.animateTo(0f, springSpec) }
                                    launch { ringOffsetY.animateTo(0f, springSpec) }
                                }
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 5.dp.toPx()
                val inset = strokeWidth / 2f + 8.dp.toPx()
                drawCircle(
                    color = HudBezel,
                    radius = (size.minDimension / 2f) - inset,
                    style = Stroke(width = strokeWidth)
                )
                drawSegmentedProgressArc(
                    progress = snapshot.progress,
                    insetPx = inset,
                    strokeWidthPx = strokeWidth,
                    segmentCount = 24,
                    gapDegrees = 4f,
                    isRunning = snapshot.isRunning
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Dimens.space2)
            ) {
                Text(
                    text = snapshot.formattedTime,
                    style = TextStyle(
                        color = HudTextPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        fontFeatureSettings = "tnum"
                    )
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (snapshot.isRunning) HudGold.copy(alpha = 0.18f) else HudCyan.copy(alpha = 0.18f))
                            .border(1.dp, if (snapshot.isRunning) HudGold else HudCyan, RoundedCornerShape(50))
                            .clickable(onClick = onPauseResume)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            if (snapshot.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Pause/Resume",
                            tint = if (snapshot.isRunning) HudGold else HudCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (snapshot.strictModeEnabled) HudCrimson.copy(alpha = 0.22f) else HudBezel)
                            .border(1.dp, if (snapshot.strictModeEnabled) HudCrimson else HudTextSecondary.copy(alpha = 0.4f), RoundedCornerShape(50))
                            .clickable(onClick = onToggleStrictBlocker)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space1)) {
                            Icon(
                                if (snapshot.strictModeEnabled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = "Strict Blocker",
                                tint = if (snapshot.strictModeEnabled) HudCrimson else HudTextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (snapshot.strictModeEnabled) "Strict ON" else "Strict",
                                style = TextStyle(
                                    color = if (snapshot.strictModeEnabled) HudCrimson else HudTextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
                Text(
                    text = "Drag to edge to dock",
                    style = TextStyle(color = HudTextSecondary, fontSize = 11.sp)
                )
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
    val reducedMotion = rememberReducedMotionFlag()
    val nodes = remember(snapshot.isRunning, isSoundscapePlaying) {
        buildRadialNodes(snapshot.isRunning, isSoundscapePlaying)
    }

    var highlightedIndex by remember { mutableStateOf<Int?>(null) }
    var previousHapticIndex by remember { mutableStateOf<Int?>(null) }

    var wheelVisible by remember { mutableStateOf(false) }
    val wheelScope = rememberCoroutineScope()
    LaunchedEffect(Unit) { wheelVisible = true }

    val fanOutScale: Float = if (reducedMotion) {
        if (wheelVisible) 1f else 0f
    } else {
        animateFloatAsState(
            targetValue = if (wheelVisible) 1f else 0f,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMedium
            ),
            label = "radial_fan_out"
        ).value
    }

    val triggerCollapse: () -> Unit = {
        if (wheelVisible) {
            wheelVisible = false
            wheelScope.launch {
                delay(160L)
                onCollapse()
            }
        }
    }

    val telemetryRotation = if (reducedMotion || snapshot.isPaused || !snapshot.isRunning) {
        0f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "hud_telemetry")
        val runningTelemetryRotation by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "telemetry_ring_rotation"
        )
        runningTelemetryRotation
    }

    LaunchedEffect(highlightedIndex) {
        if (highlightedIndex != null && highlightedIndex != previousHapticIndex) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
        previousHapticIndex = highlightedIndex
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC804060D))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = triggerCollapse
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
                                    triggerCollapse()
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
            // Laser-etched 45-degree chamfered circuit spokes & terminal micro-nodes
            val tracePath = remember { Path() }
            val bloomStroke = remember(density) {
                Stroke(width = with(density) { 5.dp.toPx() }, cap = StrokeCap.Round, join = StrokeJoin.Miter)
            }
            val laserStroke = remember(density) {
                Stroke(width = with(density) { 1.8.dp.toPx() }, cap = StrokeCap.Round, join = StrokeJoin.Miter)
            }
            val idleStroke = remember(density) {
                Stroke(width = with(density) { 1.2.dp.toPx() }, cap = StrokeCap.Round, join = StrokeJoin.Miter)
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val hubEdgePx = 46.dp.toPx()
                val nodeEdgePx = 30.dp.toPx()
                val chamferOffsetPx = 7.dp.toPx()
                val terminalRadiusPx = 2.5.dp.toPx() / 2f

                nodeOffsets.forEachIndexed { idx, offset ->
                    val isHighlighted = idx == highlightedIndex
                    val nodeCenter = center + offset
                    val dir = nodeCenter - center
                    val totalLen = hypot(dir.x, dir.y)
                    if (totalLen <= hubEdgePx + nodeEdgePx) return@forEachIndexed

                    val u = Offset(dir.x / totalLen, dir.y / totalLen)
                    val perp = Offset(-u.y, u.x)
                    val start = center + u * hubEdgePx
                    val end = nodeCenter - u * nodeEdgePx
                    val span = totalLen - hubEdgePx - nodeEdgePx
                    val lateralSign = if (idx % 2 == 0) 1f else -1f
                    val d = chamferOffsetPx * lateralSign

                    val p1 = start + u * (span * 0.28f)
                    val p2 = p1 + u * abs(d) + perp * d
                    val p3 = end - u * abs(d) + perp * d

                    tracePath.reset()
                    tracePath.moveTo(start.x, start.y)
                    tracePath.lineTo(p1.x, p1.y)
                    tracePath.lineTo(p2.x, p2.y)
                    tracePath.lineTo(p3.x, p3.y)
                    tracePath.lineTo(end.x, end.y)

                    val activeLaserColor = if (nodes[idx].action == RadialHudAction.FLAG_MISTAKE) {
                        HudCrimson
                    } else {
                        HudCyan
                    }

                    if (isHighlighted) {
                        // Soft bloom pass
                        drawPath(
                            path = tracePath,
                            color = activeLaserColor.copy(alpha = 0.28f),
                            style = bloomStroke
                        )
                        // Full laser brightness pass
                        drawPath(
                            path = tracePath,
                            brush = Brush.linearGradient(
                                colors = listOf(HudCyan, activeLaserColor),
                                start = start,
                                end = end
                            ),
                            style = laserStroke
                        )
                    } else {
                        drawPath(
                            path = tracePath,
                            color = HudIceBlue.copy(alpha = 0.28f),
                            style = idleStroke
                        )
                    }

                    // Illuminated 2.5.dp terminal dots at both endpoints
                    val dotColor = if (isHighlighted) activeLaserColor else HudIceBlue.copy(alpha = 0.45f)
                    drawCircle(color = dotColor, radius = terminalRadiusPx, center = start)
                    drawCircle(color = dotColor, radius = terminalRadiusPx, center = end)
                }
            }

            // 6 Precision-Crafted Cyberpunk Satellite Nodes
            nodes.forEachIndexed { idx, spec ->
                val offset = nodeOffsets[idx]
                val isHighlighted = idx == highlightedIndex
                val nodeScale: Float = if (reducedMotion) {
                    if (isHighlighted) 1.18f else 1.0f
                } else {
                    animateFloatAsState(
                        targetValue = if (isHighlighted) 1.18f else 1.0f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "node_scale_$idx"
                    ).value
                }
                val accent = spec.activeAccent

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(offset.x.roundToInt(), offset.y.roundToInt())
                        }
                        .scale(nodeScale)
                        .size(72.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Active outer neon halo
                    if (isHighlighted) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        accent.copy(alpha = 0.45f),
                                        accent.copy(alpha = 0.14f),
                                        Color.Transparent
                                    ),
                                    radius = size.minDimension / 2f
                                ),
                                radius = size.minDimension / 2f
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(HudGlassNode.copy(alpha = 0.90f))
                            .clickable { onExecuteAction(spec.action) },
                        contentAlignment = Alignment.Center
                    ) {
                        // Dual-tone metallic/neon rim + partial outer HUD arc
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val rimWidth = 1.2.dp.toPx()
                            val rimRadius = (size.minDimension / 2f) - rimWidth
                            drawCircle(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        accent.copy(alpha = if (isHighlighted) 0.95f else 0.55f),
                                        Color(0xFF334155),
                                        accent.copy(alpha = if (isHighlighted) 0.95f else 0.45f)
                                    )
                                ),
                                radius = rimRadius,
                                style = Stroke(width = rimWidth)
                            )

                            val arcInset = 3.2.dp.toPx()
                            val arcSize = Size(size.width - arcInset * 2f, size.height - arcInset * 2f)
                            val arcTopLeft = Offset(arcInset, arcInset)
                            val arcSweep = if (isHighlighted) 80f else 56f
                            val arcColor = accent.copy(alpha = if (isHighlighted) 0.95f else 0.45f)
                            drawArc(
                                color = arcColor,
                                startAngle = -125f,
                                sweepAngle = arcSweep,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Butt)
                            )
                            drawArc(
                                color = arcColor,
                                startAngle = 55f,
                                sweepAngle = arcSweep,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Butt)
                            )
                        }

                        if (spec.icon != null) {
                            Icon(
                                imageVector = spec.icon,
                                contentDescription = spec.label,
                                tint = if (isHighlighted) accent else accent.copy(alpha = 0.88f),
                                modifier = Modifier.size(20.dp)
                            )
                        } else if (spec.badgeText != null) {
                            Text(
                                text = spec.badgeText,
                                style = TextStyle(
                                    color = accent,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.4.sp
                                )
                            )
                        }
                    }
                }
            }

            // Central Tactical Telemetry Core
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(HudObsidian.copy(alpha = 0.92f))
                    .clickable { onCollapse() },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val outerRadius = size.minDimension / 2f

                    // Razor-thin 1.dp hairline inner bezel
                    drawCircle(
                        color = HudBezel,
                        radius = outerRadius - 1.dp.toPx(),
                        style = Stroke(width = 1.dp.toPx())
                    )

                    // Delicate rotating micro-tick telemetry ring (18s, 15% alpha) with cardinal reticle notches
                    rotate(degrees = telemetryRotation, pivot = center) {
                        val tickOuter = outerRadius - 2.dp.toPx()
                        val tickCount = 36
                        for (i in 0 until tickCount) {
                            val deg = i * (360f / tickCount)
                            val isCardinal = i % (tickCount / 4) == 0 // 0, 90, 180, 270
                            val rad = deg * PI / 180.0
                            val tickLen = if (isCardinal) 5.dp.toPx() else 2.2.dp.toPx()
                            val tickInner = tickOuter - tickLen
                            val pStart = Offset(
                                x = center.x + (cos(rad) * tickInner).toFloat(),
                                y = center.y + (sin(rad) * tickInner).toFloat()
                            )
                            val pEnd = Offset(
                                x = center.x + (cos(rad) * tickOuter).toFloat(),
                                y = center.y + (sin(rad) * tickOuter).toFloat()
                            )
                            drawLine(
                                color = if (isCardinal) HudCyan.copy(alpha = 0.30f) else HudTextPrimary.copy(alpha = 0.15f),
                                start = pStart,
                                end = pEnd,
                                strokeWidth = if (isCardinal) 1.4.dp.toPx() else 0.8.dp.toPx(),
                                cap = StrokeCap.Butt
                            )
                        }
                    }

                    // Surgical segmented cyan progress arc
                    val strokeWidth = 3.2.dp.toPx()
                    val inset = strokeWidth / 2f + 5.dp.toPx()
                    drawSegmentedProgressArc(
                        progress = snapshot.progress,
                        insetPx = inset,
                        strokeWidthPx = strokeWidth,
                        segmentCount = 24,
                        gapDegrees = 4f,
                        isRunning = snapshot.isRunning
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = snapshot.formattedTime,
                        style = TextStyle(
                            color = HudTextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            fontFeatureSettings = "tnum",
                            letterSpacing = 1.sp,
                            shadow = Shadow(
                                color = HudCyan.copy(alpha = 0.48f),
                                blurRadius = 10f
                            )
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = if (snapshot.isPaused) {
                            "PAUSED // ${snapshot.sessionQuestionsSolved} Qs"
                        } else {
                            "FOCUS // ${snapshot.sessionQuestionsSolved} Qs"
                        },
                        style = TextStyle(
                            color = if (snapshot.isPaused) HudGold else HudCyan.copy(alpha = 0.90f),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        ),
                        maxLines = 1
                    )
                }
            }

            // Floating Cyberpunk Action Badge when a satellite node is targeted
            AnimatedVisibility(
                visible = highlightedIndex != null,
                enter = fadeIn(animationSpec = tween(110)),
                exit = fadeOut(animationSpec = tween(110)),
                modifier = Modifier.offset { IntOffset(0, with(density) { (-182).dp.roundToPx() }) }
            ) {
                val activeNode = highlightedIndex?.let { nodes[it] }
                if (activeNode != null) {
                    val accent = activeNode.activeAccent
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(Dimens.radiusXs))
                            .background(HudObsidian.copy(alpha = 0.92f))
                            .padding(horizontal = Dimens.space3, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val bLen = 6.dp.toPx()
                            val sw = 1.4.dp.toPx()
                            // Left & right tactical brackets
                            drawLine(accent, Offset(0f, 0f), Offset(bLen, 0f), strokeWidth = sw)
                            drawLine(accent, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = sw)
                            drawLine(accent, Offset(0f, size.height), Offset(bLen, size.height), strokeWidth = sw)

                            drawLine(accent, Offset(size.width - bLen, 0f), Offset(size.width, 0f), strokeWidth = sw)
                            drawLine(accent, Offset(size.width, 0f), Offset(size.width, size.height), strokeWidth = sw)
                            drawLine(accent, Offset(size.width - bLen, size.height), Offset(size.width, size.height), strokeWidth = sw)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "// [ ${activeNode.label.uppercase()} ] //",
                                style = TextStyle(
                                    color = accent,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.1.sp,
                                    shadow = Shadow(
                                        color = accent.copy(alpha = 0.45f),
                                        blurRadius = 8f
                                    )
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Tactical Corner-Bracket Footer
            Box(
                modifier = Modifier
                    .offset { IntOffset(0, with(density) { 196.dp.roundToPx() }) }
                    .background(HudObsidian.copy(alpha = 0.85f))
                    .padding(horizontal = Dimens.space4, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val bracketLen = 8.dp.toPx()
                    val strokeW = 1.5.dp.toPx()
                    val glowW = 3.5.dp.toPx()

                    fun drawCorner(corner: Offset, dx: Float, dy: Float) {
                        val path = Path().apply {
                            moveTo(corner.x + dx * bracketLen, corner.y)
                            lineTo(corner.x, corner.y)
                            lineTo(corner.x, corner.y + dy * bracketLen)
                        }
                        drawPath(
                            path = path,
                            color = HudCyan.copy(alpha = 0.25f),
                            style = Stroke(width = glowW, cap = StrokeCap.Square, join = StrokeJoin.Miter)
                        )
                        drawPath(
                            path = path,
                            color = HudCyan,
                            style = Stroke(width = strokeW, cap = StrokeCap.Square, join = StrokeJoin.Miter)
                        )
                    }

                    drawCorner(Offset(0f, 0f), 1f, 1f)
                    drawCorner(Offset(size.width, 0f), -1f, 1f)
                    drawCorner(Offset(0f, size.height), 1f, -1f)
                    drawCorner(Offset(size.width, size.height), -1f, -1f)
                }

                Text(
                    text = "DRAG TO SELECT // TAP OUTSIDE TO DOCK",
                    style = TextStyle(
                        color = HudTextPrimary.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.2.sp
                    ),
                    maxLines = 1
                )
            }
        }
    }
}
