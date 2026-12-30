package app.omkar.lockedin.nativeui.mistake

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.offset

/**
 * v3.5.45 G3: Non-modal Mistake DNA tripwire micro-chip overlay for CBT and PYQ question stems.
 *
 * Strictly follows Flow State UI phase isolation:
 * - Zero hoisted active interaction / stroke / pointer state.
 * - Placement phase isolation via `Modifier.offset { ... }`.
 * - Draw phase isolation via `Modifier.graphicsLayer { ... }` + `Modifier.drawWithCache { ... }`.
 * - Zero `RenderEffect.createBlurEffect` and zero per-frame procedural noise.
 */
@Composable
fun TripwireMicroChip(
    decision: TripwireDecision,
    accentColor: Color = Color(0xFFF59E0B),
    textColor: Color = Color(0xFFFFFBEB),
    modifier: Modifier = Modifier
) {
    val cue = decision.cueText ?: return
    if (!decision.shouldShow) return

    val severity = decision.projectedScore.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .offset { IntOffset.Zero }
            .graphicsLayer {
                alpha = 0.92f + (severity * 0.08f)
                clip = false
            }
            .drawWithCache {
                val corner = CornerRadius(999f, 999f)
                val fill = accentColor.copy(alpha = 0.14f)
                val stroke = Stroke(width = 1.25.dp.toPx())
                val border = accentColor.copy(alpha = 0.45f + severity * 0.25f)
                val dotRadius = 3.5.dp.toPx()
                val haloRadius = 6.dp.toPx()
                val dotCenter = Offset(x = 12.dp.toPx(), y = size.height / 2f)
                onDrawBehind {
                    drawRoundRect(color = fill, cornerRadius = corner)
                    drawRoundRect(color = border, cornerRadius = corner, style = stroke)
                    drawCircle(color = accentColor.copy(alpha = 0.28f), radius = haloRadius, center = dotCenter)
                    drawCircle(color = accentColor, radius = dotRadius, center = dotCenter)
                }
            }
            .padding(start = 22.dp, end = 12.dp, top = 5.dp, bottom = 5.dp)
            .semantics { contentDescription = "Tripwire alert: $cue" }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = cue,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
