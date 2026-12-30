package app.omkar.lockedin.nativeui.ui.learning

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlinx.coroutines.delay

/**
 * v3.6.0 G2: Lecture Replay timeline scrubber for dry ink strokes.
 * Offloads stroke prefix slicing onto [Dispatchers.Default] via [LectureReplayTimeline.sliceAtProgressAsync]
 * so scrubbing never blocks the Main thread.
 * Uses GPU-isolated [Modifier.drawWithCache], [Modifier.graphicsLayer], and [Modifier.offset].
 */
@Composable
fun LectureReplayView(
    timeline: LectureReplayTimeline,
    initialProgress: Float = 1f,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    var progress by remember(timeline) { mutableFloatStateOf(initialProgress.coerceIn(0f, 1f)) }
    var isPlaying by remember(timeline) { mutableStateOf(false) }
    var speedMultiplier by remember { mutableFloatStateOf(1f) }
    var visibleStrokes by remember(timeline) { mutableStateOf<List<SharedStroke>>(emptyList()) }

    // Background slice computation — never blocks main thread during rapid scrubbing.
    LaunchedEffect(timeline, progress) {
        visibleStrokes = timeline.sliceAtProgressAsync(progress)
    }

    LaunchedEffect(isPlaying, speedMultiplier, timeline) {
        if (!isPlaying || timeline.isEmpty) return@LaunchedEffect
        val stepFraction = 0.02f * speedMultiplier
        while (isPlaying && progress < 1f) {
            delay(32L)
            progress = (progress + stepFraction).coerceAtMost(1f)
            if (progress >= 1f) {
                isPlaying = false
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset.Zero }
            .graphicsLayer { alpha = 1f }
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(14.dp)
            .semantics { contentDescription = "Lecture Replay Timeline" },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Lecture Replay",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = "${visibleStrokes.size} / ${timeline.frames.size} strokes",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            TextButton(
                onClick = {
                    if (progress >= 1f) progress = 0f
                    isPlaying = !isPlaying
                },
                enabled = !timeline.isEmpty
            ) {
                Text(if (isPlaying) "Pause" else "Play")
            }
        }

        // Dry ink replay viewport
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(Dimens.radiusSm))
                .background(palette.surface2.copy(alpha = 0.45f))
                .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                .offset { IntOffset.Zero }
                .graphicsLayer { clip = true }
                .drawWithCache {
                    val paths = visibleStrokes.mapNotNull { stroke ->
                        if (stroke.points.size < 2 || stroke.isEraser) return@mapNotNull null
                        val p = Path()
                        val first = stroke.points.first()
                        p.moveTo(first.x * size.width, first.y * size.height)
                        for (i in 1 until stroke.points.size) {
                            val pt = stroke.points[i]
                            p.lineTo(pt.x * size.width, pt.y * size.height)
                        }
                        val color = Color(stroke.colorArgb.toInt()).copy(alpha = stroke.alpha.coerceIn(0.2f, 1f))
                        val style = Stroke(
                            width = stroke.thickness.coerceIn(1.5f, 10f),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                        Triple(p, color, style)
                    }
                    onDrawBehind {
                        for ((path, color, style) in paths) {
                            drawPath(path = path, color = color, style = style)
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (timeline.isEmpty) {
                Text(
                    text = "No dry ink strokes recorded for replay.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }

        Slider(
            value = progress,
            onValueChange = {
                isPlaying = false
                progress = it
            },
            valueRange = 0f..1f,
            enabled = !timeline.isEmpty
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(1f to "1x", 2f to "2x", 4f to "4x").forEach { (speed, label) ->
                FilterChip(
                    selected = speedMultiplier == speed,
                    onClick = { speedMultiplier = speed },
                    label = { Text(label) }
                )
            }
        }
    }
}
