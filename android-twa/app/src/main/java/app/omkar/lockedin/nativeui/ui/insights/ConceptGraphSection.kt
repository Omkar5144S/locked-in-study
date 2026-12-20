package app.omkar.lockedin.nativeui.ui.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.data.ConceptGraphLogic
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Milestone H3: Concept Graph (F3) section in Insights Overview.
 * Tap any chapter to expand prerequisites and dependents from ConceptGraphLogic.
 */
@Composable
fun ConceptGraphSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    var expandedSection by remember { mutableStateOf(false) }
    var selectedChapter by remember { mutableStateOf<String?>(null) }
    var edges by remember { mutableStateOf<List<ConceptGraphLogic.Edge>>(emptyList()) }

    LaunchedEffect(expandedSection) {
        if (expandedSection && edges.isEmpty()) {
            edges = withContext(Dispatchers.IO) { ConceptGraphLogic.loadEdges(context) }
        }
    }

    val chapters = remember(edges) {
        (edges.map { it.source } + edges.map { it.target }).distinct().sorted()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expandedSection = !expandedSection },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Concept Graph",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = "Tap to explore chapter prerequisites & dependents",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            Text(
                text = if (expandedSection) "Hide" else "Open",
                style = MaterialTheme.typography.labelMedium,
                color = palette.primary,
                fontWeight = FontWeight.Bold
            )
        }

        if (expandedSection) {
            if (chapters.isEmpty()) {
                Text(
                    text = "No prerequisite graph loaded.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            } else {
                chapters.take(24).forEach { chapterId ->
                    val isSelected = selectedChapter == chapterId
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(if (isSelected) palette.primary.copy(alpha = 0.1f) else palette.surfaceVariant.copy(alpha = 0.4f))
                            .clickable { selectedChapter = if (isSelected) null else chapterId }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = ConceptGraphLogic.prettyName(chapterId),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                        if (isSelected) {
                            val view = ConceptGraphLogic.buildView(chapterId, edges, emptyMap())
                            val prereqs = view.prerequisites.joinToString(", ") { ConceptGraphLogic.prettyName(it.chapterId) }
                            val deps = view.dependents.joinToString(", ") { ConceptGraphLogic.prettyName(it.chapterId) }
                            Text(
                                text = "Prereqs: ${prereqs.ifBlank { "None" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                            Text(
                                text = "Unlocks: ${deps.ifBlank { "None" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
