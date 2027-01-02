package app.omkar.lockedin.nativeui.ui.components

import androidx.annotation.Keep
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

@Keep
object DownloadTipCatalog {
    const val LARGE_DOWNLOAD_THRESHOLD_BYTES: Long = 100L * 1024L * 1024L

    val DOWNLOAD_TIPS: List<String> = listOf(
        "Your download resumes automatically if Wi-Fi switches to mobile data.",
        "Every weight pack passes streaming SHA-256 verification before unlocking inference.",
        "Once installed, Sensei local hints run 100% offline with zero data usage.",
        "Tip: Keep the app in the background — Android 14+ uses User-Initiated Data Transfer."
    )

    fun shouldShowTipCard(totalBytes: Long): Boolean = totalBytes >= LARGE_DOWNLOAD_THRESHOLD_BYTES

    fun tipAt(index: Int): String = DOWNLOAD_TIPS[index.mod(DOWNLOAD_TIPS.size)]
}

/**
 * v3.6.10 G4 / v3.6.11 G4: Expressive 120Hz wavy linear progress indicator (zero BOM alpha
 * dependency) suitable for 100MB+ local AI model downloads. Accepts [progress] as a lambda so
 * fast byte ticks are read solely inside the Canvas Draw phase, skipping recomposition.
 * Respects [LocalReducedMotion].
 */
@Composable
fun LinearWavyProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.tertiary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    wavelengthDp: Float = 24f,
    amplitudeDp: Float = 2.5f
) {
    val reducedMotion = LocalReducedMotion.current
    val phase = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "wavy_progress_phase")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wavy_phase_rad"
        )
        animated
    }
    val wavePath = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
            .semantics {
                val semanticPct = (progress().coerceIn(0f, 1f) * 100f).toInt()
                contentDescription = "Model download progress $semanticPct percent"
            }
    ) {
        val clamped = progress().coerceIn(0f, 1f)
        val midY = size.height * 0.5f
        val strokePx = 4.dp.toPx()
        val fillEndX = size.width * clamped

        // Track line for remaining download.
        if (fillEndX < size.width) {
            drawLine(
                color = trackColor,
                start = Offset(fillEndX, midY),
                end = Offset(size.width, midY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }

        // Animated wavy active line.
        if (fillEndX > 0f) {
            wavePath.rewind()
            val ampPx = if (reducedMotion || clamped >= 0.999f) 0f else amplitudeDp.dp.toPx()
            val waveLenPx = (wavelengthDp.dp.toPx()).coerceAtLeast(8f)
            val stepPx = 3f
            var x = 0f
            wavePath.moveTo(0f, midY + sin(phase.toDouble()).toFloat() * ampPx)
            while (x < fillEndX) {
                x = (x + stepPx).coerceAtMost(fillEndX)
                val y = midY + sin(((x / waveLenPx) * 2.0 * PI + phase)).toFloat() * ampPx
                wavePath.lineTo(x, y)
            }
            drawPath(
                path = wavePath,
                color = color,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
    }
}

/** Float convenience overload delegating to the draw-phase lambda overload. */
@Composable
fun LinearWavyProgressIndicator(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.tertiary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    wavelengthDp: Float = 24f,
    amplitudeDp: Float = 2.5f
) {
    val clamped = progress.coerceIn(0f, 1f)
    LinearWavyProgressIndicator(
        progress = { clamped },
        modifier = modifier,
        color = color,
        trackColor = trackColor,
        wavelengthDp = wavelengthDp,
        amplitudeDp = amplitudeDp
    )
}

/**
 * v3.6.10 G4: Cycling "Did you know?" tip card shown alongside [LinearWavyProgressIndicator]
 * for 100MB+ local AI model downloads.
 */
@Composable
fun DownloadDidYouKnowTipCard(
    modifier: Modifier = Modifier,
    cycleIntervalMs: Long = 4_500L
) {
    var tipIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(cycleIntervalMs) {
        while (true) {
            delay(cycleIntervalMs.coerceAtLeast(1_000L))
            tipIndex = (tipIndex + 1) % DownloadTipCatalog.DOWNLOAD_TIPS.size
        }
    }
    val cs = MaterialTheme.colorScheme
    val reducedMotion = LocalReducedMotion.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(cs.surfaceContainerHigh, RoundedCornerShape(Dimens.radiusSm))
            .border(1.dp, cs.outlineVariant, RoundedCornerShape(Dimens.radiusSm))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "Did you know?",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = cs.tertiary
        )
        AnimatedContent(
            targetState = tipIndex,
            transitionSpec = {
                if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None
                else fadeIn(tween(250)) togetherWith fadeOut(tween(200))
            },
            label = "download_tip_cycle"
        ) { idx ->
            Text(
                text = DownloadTipCatalog.tipAt(idx),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurface
            )
        }
    }
}
