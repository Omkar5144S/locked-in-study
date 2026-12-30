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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

/**
 * v3.6.0 G2: Formula Genealogy derivation tree connecting prerequisite & dependent chapters
 * with banked formula previews. GPU-isolated connector curves rendered via [drawWithCache].
 */
@Composable
fun FormulaGenealogyView(
    tree: FormulaGenealogyTree,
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
            .semantics { contentDescription = "Formula Genealogy Derivation Tree" },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Formula Genealogy",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary
        )

        val root = tree.root
        if (root == null) {
            Text(
                text = "Select a chapter to inspect its prerequisite and derived formulas.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            return@Column
        }

        if (tree.prerequisites.isNotEmpty()) {
            Text(
                text = "Prerequisites",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = AmberStreak
            )
            GenealogyNodeRow(nodes = tree.prerequisites, accent = AmberStreak, surface = palette.surface2, textPrimary = palette.textPrimary, textSecondary = palette.textSecondary)
            GenealogyConnectorLines(branchCount = tree.prerequisites.size, color = AmberStreak.copy(alpha = 0.65f), topConverge = false)
        }

        // Root concept node
        GenealogyPill(
            node = root,
            accent = palette.primary,
            surface = palette.primary.copy(alpha = 0.14f),
            textPrimary = palette.textPrimary,
            textSecondary = palette.textSecondary,
            modifier = Modifier.fillMaxWidth()
        )

        if (tree.dependents.isNotEmpty()) {
            GenealogyConnectorLines(branchCount = tree.dependents.size, color = EmeraldFocus.copy(alpha = 0.65f), topConverge = true)
            Text(
                text = "Derived Chapters",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = EmeraldFocus
            )
            GenealogyNodeRow(nodes = tree.dependents, accent = EmeraldFocus, surface = palette.surface2, textPrimary = palette.textPrimary, textSecondary = palette.textSecondary)
        }
    }
}

@Composable
private fun GenealogyNodeRow(
    nodes: List<FormulaGenealogyNode>,
    accent: Color,
    surface: Color,
    textPrimary: Color,
    textSecondary: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        nodes.take(6).forEach { node ->
            GenealogyPill(
                node = node,
                accent = accent,
                surface = surface,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun GenealogyPill(
    node: FormulaGenealogyNode,
    accent: Color,
    surface: Color,
    textPrimary: Color,
    textSecondary: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(surface)
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(Dimens.radiusSm))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = node.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        node.formulaPreview?.let { formula ->
            Text(
                text = formula,
                style = MaterialTheme.typography.bodySmall,
                color = textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GenealogyConnectorLines(
    branchCount: Int,
    color: Color,
    topConverge: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(20.dp)
            .offset { IntOffset.Zero }
            .graphicsLayer { alpha = 1f }
            .drawWithCache {
                val stroke = Stroke(width = 1.75.dp.toPx())
                val midX = size.width / 2f
                val count = branchCount.coerceIn(1, 4)
                val paths = (0 until count).map { idx ->
                    val frac = if (count == 1) 0.5f else (idx + 0.5f) / count.toFloat()
                    val branchX = size.width * frac
                    Path().apply {
                        if (topConverge) {
                            moveTo(midX, 0f)
                            cubicTo(midX, size.height * 0.55f, branchX, size.height * 0.45f, branchX, size.height)
                        } else {
                            moveTo(branchX, 0f)
                            cubicTo(branchX, size.height * 0.55f, midX, size.height * 0.45f, midX, size.height)
                        }
                    }
                }
                val dot = Offset(midX, if (topConverge) 2f else size.height - 2f)
                onDrawBehind {
                    paths.forEach { drawPath(path = it, color = color, style = stroke) }
                    drawCircle(color = color, radius = 3.dp.toPx(), center = dot)
                }
            }
    )
}
