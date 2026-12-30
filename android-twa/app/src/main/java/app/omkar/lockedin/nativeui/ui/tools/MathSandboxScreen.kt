package app.omkar.lockedin.nativeui.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlinx.coroutines.launch

/**
 * v3.6.1 G1: Math Sandbox screen (P3 Advanced Tool).
 * Evaluates expressions and samples plot previews off the main thread on Dispatchers.Default.
 * Strictly zero-recomposition GPU-isolated rendering via drawWithCache, graphicsLayer, and offset.
 */
@Composable
fun MathSandboxScreen(
    initialExpression: String = "sqrt(144) + 5^2",
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val scope = rememberCoroutineScope()
    var expression by remember { mutableStateOf(initialExpression) }
    var nextId by remember { mutableIntStateOf(1) }
    var history by remember { mutableStateOf<List<MathSandboxEntry>>(emptyList()) }
    var plotPoints by remember { mutableStateOf<List<MathSandboxPlotPoint>>(emptyList()) }

    LaunchedEffect(initialExpression) {
        val entry = MathSandboxEngine.evaluateAsync(initialExpression, 0)
        history = listOf(entry)
        val seed = entry.result?.toDoubleOrNull() ?: 2.0
        plotPoints = MathSandboxEngine.samplePreviewCurveAsync(seed)
    }

    fun evaluateCurrent(expr: String = expression) {
        val id = nextId
        nextId += 1
        scope.launch {
            val entry = MathSandboxEngine.evaluateAsync(expr, id)
            history = (listOf(entry) + history).take(8)
            val seed = entry.result?.toDoubleOrNull() ?: 2.0
            plotPoints = MathSandboxEngine.samplePreviewCurveAsync(seed)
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
            .semantics { contentDescription = "Math Sandbox Screen" },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column {
            Text(
                text = "Math Sandbox",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Text(
                text = "Off-main-thread JEE expression evaluator & curve preview",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = expression,
                onValueChange = { expression = it },
                singleLine = true,
                label = { Text("Expression") },
                modifier = Modifier.weight(1f)
            )
            Button(onClick = { evaluateCurrent() }) {
                Text("Eval")
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MathSandboxEngine.QUICK_EXPRESSIONS.forEach { preset ->
                FilterChip(
                    selected = expression == preset,
                    onClick = {
                        expression = preset
                        evaluateCurrent(preset)
                    },
                    label = { Text(preset) }
                )
            }
        }

        // Curve preview rendered strictly inside drawWithCache + graphicsLayer + offset.
        val curveColor = palette.primary
        val axisColor = palette.border
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .clip(RoundedCornerShape(Dimens.radiusSm))
                .background(palette.surface2.copy(alpha = 0.45f))
                .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                .offset { IntOffset.Zero }
                .graphicsLayer { clip = true }
                .drawWithCache {
                    val path = Path()
                    if (plotPoints.size >= 2) {
                        val first = plotPoints.first()
                        path.moveTo(first.x * size.width, (1f - first.y) * size.height)
                        for (i in 1 until plotPoints.size) {
                            val pt = plotPoints[i]
                            path.lineTo(pt.x * size.width, (1f - pt.y) * size.height)
                        }
                    }
                    val midY = size.height / 2f
                    val strokeStyle = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    onDrawBehind {
                        drawLine(
                            color = axisColor,
                            start = Offset(0f, midY),
                            end = Offset(size.width, midY),
                            strokeWidth = 1f
                        )
                        if (plotPoints.size >= 2) {
                            drawPath(path = path, color = curveColor, style = strokeStyle)
                        }
                    }
                }
        )

        history.take(4).forEach { entry ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(palette.surface2.copy(alpha = 0.35f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.expression,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = palette.textSecondary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "= ${entry.result.orEmpty()}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                    fontWeight = FontWeight.Bold,
                    color = if (entry.isError) CrimsonAlert else EmeraldFocus
                )
            }
        }
    }
}
