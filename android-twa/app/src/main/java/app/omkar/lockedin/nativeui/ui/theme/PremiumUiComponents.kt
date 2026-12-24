package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * O27: Lightweight skeleton shimmer placeholder driven by animateFloatAsState.
 */
@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    baseColor: Color = Color(0xFF1E293B),
    highlightColor: Color = Color(0xFF334155)
) {
    var pulseHigh by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            pulseHigh = !pulseHigh
            delay(750L)
        }
    }
    val progress by animateFloatAsState(
        targetValue = if (pulseHigh) 1f else 0f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "shimmer_alpha"
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(baseColor)
            .graphicsLayer { alpha = 0.55f + (0.45f * progress) }
            .background(
                Brush.horizontalGradient(
                    colors = listOf(baseColor, highlightColor, baseColor)
                )
            )
    )
}

/**
 * O28: Animated integer counter (0 -> value in 300ms).
 */
@Composable
fun AnimatedCounter(
    value: Int,
    modifier: Modifier = Modifier,
    format: (Int) -> String = { it.toString() },
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified
) {
    var mountDone by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
        )
        mountDone = true
    }
    val displayed = if (mountDone) value else (value * progress.value).toInt()
    Text(
        text = format(displayed),
        modifier = modifier,
        style = style,
        color = color
    )
}

/**
 * O29: 400ms path-draw success checkmark micro-animation.
 */
@Composable
fun SuccessTick(
    modifier: Modifier = Modifier.size(36.dp),
    color: Color = Color(0xFF10B981),
    strokeWidth: Dp = 3.5.dp
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing)
        )
    }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val fullPath = Path().apply {
            moveTo(w * 0.2f, h * 0.52f)
            lineTo(w * 0.42f, h * 0.74f)
            lineTo(w * 0.82f, h * 0.28f)
        }
        val pm = PathMeasure()
        pm.setPath(fullPath, false)
        val segment = Path()
        pm.getSegment(0f, pm.length * progress.value, segment, true)
        drawPath(
            path = segment,
            color = color,
            style = Stroke(
                width = strokeWidth.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

/**
 * O30: Modal entry transition wrappers.
 */
@Composable
fun SheetSlideEntry(
    visible: Boolean,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(animationSpec = tween(250)) { it / 2 } + fadeIn(tween(250)),
        exit = slideOutVertically(animationSpec = tween(200)) { it / 2 } + fadeOut(tween(200))
    ) {
        content()
    }
}

@Composable
fun DialogScaleEntry(
    visible: Boolean,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(initialScale = 0.95f, animationSpec = tween(200)) + fadeIn(tween(200)),
        exit = scaleOut(targetScale = 0.95f, animationSpec = tween(150)) + fadeOut(tween(150))
    ) {
        content()
    }
}

/**
 * O31: Subtle 12dp top or bottom gradient scrim for scrollable edge fade.
 */
@Composable
fun EdgeGradientScrim(
    backgroundColor: Color,
    isTop: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 12.dp
) {
    val colors = if (isTop) {
        listOf(backgroundColor, backgroundColor.copy(alpha = 0f))
    } else {
        listOf(backgroundColor.copy(alpha = 0f), backgroundColor)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(Brush.verticalGradient(colors))
    )
}

/**
 * O33: Press feedback modifier (1.02x scale + haptic tick, deferred to graphicsLayer).
 */
@Composable
fun Modifier.premiumPressScale(
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    onClick: (() -> Unit)? = null
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed) 1.02f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "press_scale"
    )
    LaunchedEffect(pressed) {
        if (pressed) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    val base = this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
    return if (onClick != null) {
        base.clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
    } else {
        base
    }
}

/**
 * O34: Top-level CTA button with subtle vertical gradient (16dp radius).
 */
@Composable
fun PremiumGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    topColor: Color = LocalLockedInPalette.current.primary,
    bottomColor: Color = LocalLockedInPalette.current.primary.copy(alpha = 0.82f),
    contentColor: Color = Color.White,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
) {
    val shape = RoundedCornerShape(16.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val alpha = if (enabled) 1f else 0.45f
    Box(
        modifier = modifier
            .premiumPressScale(interactionSource = interactionSource, onClick = if (enabled) onClick else null)
            .graphicsLayer { this.alpha = alpha }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = contentColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}
