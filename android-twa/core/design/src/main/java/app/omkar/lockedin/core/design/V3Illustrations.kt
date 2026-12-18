package app.omkar.lockedin.core.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Custom v3.0.0 Ascendant vector/canvas illustrations.
 * Zero bitmap bloat; renders crisp at 120Hz on any DPI.
 */
@Composable
fun AuroraPrismEmblem(
    primary: Color,
    accent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val path = Path().apply {
            moveTo(cx, h * 0.1f)
            lineTo(w * 0.88f, h * 0.78f)
            lineTo(w * 0.12f, h * 0.78f)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(primary.copy(alpha = 0.25f), accent.copy(alpha = 0.25f)),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )
        drawPath(
            path = path,
            brush = Brush.linearGradient(colors = listOf(primary, accent)),
            style = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawCircle(
            color = accent,
            radius = w * 0.09f,
            center = Offset(cx, cy + h * 0.06f)
        )
    }
}

@Composable
fun CopilotSparkBadge(
    primary: Color,
    secondary: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val spark = Path().apply {
            moveTo(cx, h * 0.08f)
            quadraticTo(cx, cy, w * 0.92f, cy)
            quadraticTo(cx, cy, cx, h * 0.92f)
            quadraticTo(cx, cy, w * 0.08f, cy)
            quadraticTo(cx, cy, cx, h * 0.08f)
            close()
        }
        drawPath(
            path = spark,
            brush = Brush.radialGradient(
                colors = listOf(primary, secondary),
                center = Offset(cx, cy),
                radius = w * 0.55f
            )
        )
    }
}
