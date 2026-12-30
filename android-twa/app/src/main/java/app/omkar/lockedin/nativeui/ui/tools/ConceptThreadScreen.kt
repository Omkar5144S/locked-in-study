package app.omkar.lockedin.nativeui.ui.tools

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlin.math.roundToInt

/**
 * v3.6.1 G1: Concept Thread screen (P3 Advanced Tool).
 * Displays prerequisite → current → dependent chain with a GPU-isolated thread spine.
 * Strictly uses Modifier.drawWithCache, Modifier.graphicsLayer, and Modifier.offset.
 */
@Composable
fun ConceptThreadScreen(
    state: ConceptThreadState,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset.Zero }
            .graphicsLayer { alpha = 1f }
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(14.dp)
            .semantics { contentDescription = "Concept Thread Screen" },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Concept Thread",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = "${state.completedCount}/${state.nodes.size} concepts mastered along thread",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }

        if (state.nodes.isEmpty()) {
            Text(
                text = "Load concept graph edges to trace prerequisite threads.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        } else {
            state.nodes.forEachIndexed { idx, node ->
                val accent = when (node.role) {
                    ConceptThreadNodeRole.PREREQUISITE -> AmberStreak
                    ConceptThreadNodeRole.CURRENT -> palette.primary
                    ConceptThreadNodeRole.NEXT -> EmeraldFocus
                }
                val isLast = idx == state.nodes.lastIndex
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Thread node + connector spine drawn via drawWithCache + graphicsLayer + offset.
                    val spineColor = palette.border
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(44.dp)
                            .offset { IntOffset.Zero }
                            .graphicsLayer { alpha = 1f }
                            .drawWithCache {
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                onDrawBehind {
                                    if (idx > 0) {
                                        drawLine(spineColor, Offset(cx, 0f), Offset(cx, cy - 6f), strokeWidth = 2f)
                                    }
                                    if (!isLast) {
                                        drawLine(spineColor, Offset(cx, cy + 6f), Offset(cx, size.height), strokeWidth = 2f)
                                    }
                                    drawCircle(color = accent, radius = 6f, center = Offset(cx, cy))
                                }
                            }
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(palette.surface2.copy(alpha = 0.4f))
                            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = node.title,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "${node.edgeLabel} · ${(node.masteryFraction * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                        }
                        val trackColor = palette.surface2
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .offset { IntOffset.Zero }
                                .graphicsLayer { clip = true }
                                .drawWithCache {
                                    val corner = CornerRadius(size.height / 2f, size.height / 2f)
                                    val fillW = size.width * node.masteryFraction.coerceIn(0f, 1f)
                                    onDrawBehind {
                                        drawRoundRect(trackColor, cornerRadius = corner)
                                        if (fillW > 0f) {
                                            drawRoundRect(accent, size = Size(fillW, size.height), cornerRadius = corner)
                                        }
                                    }
                                }
                        )
                    }
                }
            }
        }
    }
}
