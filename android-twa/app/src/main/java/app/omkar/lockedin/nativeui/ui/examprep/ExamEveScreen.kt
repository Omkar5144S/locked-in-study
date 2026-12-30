package app.omkar.lockedin.nativeui.ui.examprep

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.data.ExamDayLogic
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlin.math.roundToInt

/**
 * v3.6.1 G1: Exam-Eve Cram Mode UI (P4 Exam Prep).
 * Integrates ExamModeLogic & ExamDayLogic with GPU-drawn readiness gauge & breathing ring.
 * Strictly zero-recomposition GPU-isolated rendering via drawWithCache, graphicsLayer, offset.
 */
@Composable
fun ExamEveScreen(
    initialState: ExamEveState = ExamEveEngine.buildDefaultState(),
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    var state by remember(initialState) { mutableStateOf(initialState) }
    val readiness = state.readinessFraction.coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset.Zero }
            .graphicsLayer { alpha = 1f }
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(14.dp)
            .semantics { contentDescription = "Exam-Eve Cram Mode Screen" },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Exam-Eve Cram Mode",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = state.headline,
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberStreak
                )
            }
            // GPU-drawn readiness arc gauge
            val trackColor = palette.surface2
            val ringColor = if (readiness >= 0.8f) EmeraldFocus else palette.primary
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .offset { IntOffset.Zero }
                    .graphicsLayer { alpha = 1f }
                    .drawWithCache {
                        val strokeW = 5.dp.toPx()
                        val inset = strokeW / 2f
                        val arcSize = Size(size.width - strokeW, size.height - strokeW)
                        val stroke = Stroke(width = strokeW, cap = StrokeCap.Round)
                        onDrawBehind {
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = stroke
                            )
                            if (readiness > 0f) {
                                drawArc(
                                    color = ringColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * readiness,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = stroke
                                )
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${(readiness * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            }
        }

        if (state.noNewContentEnforced) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset.Zero }
                    .graphicsLayer { alpha = 1f }
                    .drawWithCache {
                        val corner = CornerRadius(Dimens.radiusSm.toPx(), Dimens.radiusSm.toPx())
                        val fill = AmberStreak.copy(alpha = 0.14f)
                        onDrawBehind {
                            drawRoundRect(color = fill, cornerRadius = corner)
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = ExamDayLogic.RULE_NO_NEW_CONTENT,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = AmberStreak
                )
            }
        }

        state.items.forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(palette.surface2.copy(alpha = 0.35f))
                    .clickable { state = ExamEveEngine.toggleItem(state, item.id) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Checkbox(
                    checked = item.completed,
                    onCheckedChange = { state = ExamEveEngine.toggleItem(state, item.id) }
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = item.detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
                Text(
                    text = item.priority.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = when (item.priority) {
                        CramPriority.HIGH -> AmberStreak
                        CramPriority.REVIEW -> palette.primary
                        CramPriority.BREATHE -> EmeraldFocus
                    }
                )
            }
        }

        val trackColor = palette.surface2
        val fillColor = EmeraldFocus
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .offset { IntOffset.Zero }
                .graphicsLayer { clip = true }
                .drawWithCache {
                    val corner = CornerRadius(size.height / 2f, size.height / 2f)
                    onDrawBehind {
                        drawRoundRect(trackColor, cornerRadius = corner)
                        if (readiness > 0f) {
                            drawRoundRect(fillColor, size = Size(size.width * readiness, size.height), cornerRadius = corner)
                        }
                    }
                }
        )
    }
}
