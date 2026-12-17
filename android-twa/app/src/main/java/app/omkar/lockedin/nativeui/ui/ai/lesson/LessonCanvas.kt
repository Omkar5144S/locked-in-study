package app.omkar.lockedin.nativeui.ui.ai.lesson

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class LessonViewport(val xMin: Float, val xMax: Float, val yMin: Float, val yMax: Float)

internal fun safeViewport(ops: List<VisualOp>): LessonViewport {
    val axes = ops.filterIsInstance<AxesOp>().firstOrNull()
    if (axes != null && axes.isFiniteAndSafe()) {
        val x0 = min(axes.xMin, axes.xMax); val x1 = max(axes.xMin, axes.xMax)
        val y0 = min(axes.yMin, axes.yMax); val y1 = max(axes.yMin, axes.yMax)
        return LessonViewport(
            x0, if (x1 == x0) x0 + 1f else x1,
            y0, if (y1 == y0) y0 + 1f else y1
        )
    }
    val xs = mutableListOf<Float>(); val ys = mutableListOf<Float>()
    ops.forEach { op ->
        when (op) {
            is PointOp -> { xs += op.x; ys += op.y }
            is LabelOp -> { xs += op.x; ys += op.y }
            is LineOp -> { xs += op.x1; xs += op.x2; ys += op.y1; ys += op.y2 }
            is ArrowOp -> { xs += op.x1; xs += op.x2; ys += op.y1; ys += op.y2 }
            else -> Unit
        }
    }
    if (xs.isEmpty() || ys.isEmpty()) return LessonViewport(0f, 10f, 0f, 10f)
    val xRange = (xs.max() - xs.min()).takeIf { it > 0f } ?: 2f
    val yRange = (ys.max() - ys.min()).takeIf { it > 0f } ?: 2f
    val padX = xRange * 0.15f; val padY = yRange * 0.15f
    return LessonViewport(xs.min() - padX, xs.max() + padX, ys.min() - padY, ys.max() + padY)
}

private class Mapper(val vp: LessonViewport, val left: Float, val top: Float, val w: Float, val h: Float) {
    fun x(x: Float): Float = left + ((x - vp.xMin) / (vp.xMax - vp.xMin).coerceAtLeast(1e-6f)) * w
    fun y(y: Float): Float = top + h - ((y - vp.yMin) / (vp.yMax - vp.yMin).coerceAtLeast(1e-6f)) * h // y up
    fun pt(x: Float, y: Float) = Offset(this.x(x), this.y(y))
}

data class LessonCanvasColors(
    val surface: Color, val plotBg: Color, val axis: Color, val grid: Color,
    val primary: Color, val secondary: Color, val accent: Color, val text: Color
)

@OptIn(ExperimentalTextApi::class)
@Composable
fun LessonCanvas(
    visual: LessonVisual,
    modifier: Modifier = Modifier,
    maxHeightDp: Int = 220
) {
    val validOps = remember(visual.id, visual.ops) {
        visual.ops.take(LessonCanvasBounds.MAX_OPS_PER_VISUAL).filter { it.isFiniteAndSafe() }
    }
    val viewport = remember(visual.id, validOps) { safeViewport(validOps) }
    val colors = LessonCanvasColors(
        surface = MaterialTheme.colorScheme.surfaceContainerLow,
        plotBg = MaterialTheme.colorScheme.surfaceContainerLowest,
        axis = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
        grid = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        primary = MaterialTheme.colorScheme.primary,
        secondary = MaterialTheme.colorScheme.tertiary,
        accent = MaterialTheme.colorScheme.error,
        text = MaterialTheme.colorScheme.onSurface
    )
    val textStyle = TextStyle(color = colors.text, fontSize = 11.sp)
    val textMeasurer = rememberTextMeasurer()

    Column(
        modifier = modifier
            .background(colors.surface, RoundedCornerShape(12.dp))
            .padding(8.dp)
    ) {
        if (visual.title.isNotBlank()) {
            Text(
                visual.title, style = MaterialTheme.typography.labelMedium, color = colors.text,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
        }
        Canvas(Modifier.fillMaxWidth().height(maxHeightDp.dp)) {
            val pad = 28.dp.toPx()
            val m = Mapper(
                viewport, pad, pad / 2f,
                (size.width - pad * 1.4f).coerceAtLeast(1f),
                (size.height - pad * 1.2f).coerceAtLeast(1f)
            )
            drawRect(colors.plotBg, size = size)
            validOps.forEach { op -> drawOp(op, m, colors, textStyle, textMeasurer) }
        }
        val note = validOps.filterIsInstance<LabelOp>().take(2).joinToString(" · ") { it.text }
        if (note.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(note, style = MaterialTheme.typography.labelSmall, color = colors.text.copy(alpha = 0.7f), maxLines = 1)
        }
    }
}

@OptIn(ExperimentalTextApi::class)
private fun DrawScope.drawOp(
    op: VisualOp, m: Mapper, c: LessonCanvasColors, textStyle: TextStyle, textMeasurer: TextMeasurer
) {
    when (op) {
        is AxesOp -> drawAxes(op, m, c, textStyle, textMeasurer)
        is PlotOp -> drawPlot(op, m, c)
        is LineOp -> drawLineOrArrow(op.x1, op.y1, op.x2, op.y2, op.label, op.style, op.arrow, m, c, textStyle, textMeasurer)
        is ArrowOp -> drawLineOrArrow(op.x1, op.y1, op.x2, op.y2, op.label, "solid", true, m, c, textStyle, textMeasurer)
        is PointOp -> {
            val p = m.pt(op.x, op.y)
            drawCircle(c.accent, radius = 4.dp.toPx(), center = p)
            if (op.label.isNotBlank()) drawLabel(op.label, p + Offset(6f, -10f), textStyle, textMeasurer, "start")
        }
        is LabelOp -> drawLabel(
            op.text.take(LessonCanvasBounds.MAX_LABEL_CHARS), m.pt(op.x, op.y),
            textStyle, textMeasurer, op.align
        )
    }
}

@OptIn(ExperimentalTextApi::class)
private fun DrawScope.drawAxes(op: AxesOp, m: Mapper, c: LessonCanvasColors, textStyle: TextStyle, textMeasurer: TextMeasurer) {
    val x0 = m.x(m.vp.xMin); val x1 = m.x(m.vp.xMax)
    val yTop = m.y(m.vp.yMax); val yBot = m.y(m.vp.yMin)
    if (op.grid) {
        for (i in 0..4) {
            val gx = x0 + (x1 - x0) * i / 4f
            val gy = yTop + (yBot - yTop) * i / 4f
            drawLine(c.grid, Offset(gx, yTop), Offset(gx, yBot), strokeWidth = 1f)
            drawLine(c.grid, Offset(x0, gy), Offset(x1, gy), strokeWidth = 1f)
        }
    }
    val axisY = m.y(if (0f in m.vp.yMin..m.vp.yMax) 0f else m.vp.yMin)
    val axisX = m.x(if (0f in m.vp.xMin..m.vp.xMax) 0f else m.vp.xMin)
    drawLine(c.axis, Offset(x0, axisY), Offset(x1, axisY), strokeWidth = 2f)
    drawLine(c.axis, Offset(axisX, yTop), Offset(axisX, yBot), strokeWidth = 2f)
    if (op.xLabel.isNotBlank()) drawLabel(op.xLabel, Offset(x1 - 24f, axisY + 6f), textStyle, textMeasurer, "start")
    if (op.yLabel.isNotBlank()) drawLabel(op.yLabel, Offset(axisX + 6f, yTop - 2f), textStyle, textMeasurer, "start")
}

private fun DrawScope.drawPlot(op: PlotOp, m: Mapper, c: LessonCanvasColors) {
    val expr = SafePlotExpression.compile(op.expr) ?: return
    val xMin = op.xMin ?: m.vp.xMin
    val xMax = op.xMax ?: m.vp.xMax
    if (!xMin.isFinite() || !xMax.isFinite() || xMax <= xMin) return
    val samples = SafePlotExpression.sample(expr, xMin, xMax, op.samples)
    if (samples.isEmpty()) return
    val path = Path(); var started = false
    samples.forEachIndexed { i, yOpt ->
        if (yOpt == null) { started = false; return@forEachIndexed }
        val t = i.toFloat() / (samples.size - 1).coerceAtLeast(1)
        val x = xMin + (xMax - xMin) * t
        val p = m.pt(x, yOpt.coerceIn(LessonCanvasBounds.MIN_ABS_COORD, LessonCanvasBounds.MAX_ABS_COORD))
        if (!p.x.isFinite() || !p.y.isFinite()) { started = false; return@forEachIndexed }
        if (!started) { path.moveTo(p.x, p.y); started = true } else path.lineTo(p.x, p.y)
    }
    val effect = if (op.style == "dashed") PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null
    drawPath(path, c.primary, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, pathEffect = effect))
}

@OptIn(ExperimentalTextApi::class)
private fun DrawScope.drawLineOrArrow(
    x1: Float, y1: Float, x2: Float, y2: Float, label: String, style: String, arrow: Boolean,
    m: Mapper, c: LessonCanvasColors, textStyle: TextStyle, textMeasurer: TextMeasurer
) {
    val a = m.pt(x1, y1); val b = m.pt(x2, y2)
    if (!a.x.isFinite() || !a.y.isFinite() || !b.x.isFinite() || !b.y.isFinite()) return
    val effect = if (style == "dashed") PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null
    drawLine(c.secondary, a, b, strokeWidth = 2.dp.toPx(), pathEffect = effect)
    if (arrow) drawArrowHead(a, b, c.secondary)
    if (label.isNotBlank()) drawLabel(label, Offset((a.x + b.x) / 2f + 4f, (a.y + b.y) / 2f - 10f), textStyle, textMeasurer, "start")
}

private fun DrawScope.drawArrowHead(from: Offset, to: Offset, color: Color) {
    val angle = atan2((to.y - from.y).toDouble(), (to.x - from.x).toDouble())
    val len = 10.dp.toPx()
    for (sign in listOf(1, -1)) {
        val a = angle + sign * 2.6
        drawLine(color, to, Offset((to.x - len * cos(a)).toFloat(), (to.y - len * sin(a)).toFloat()), strokeWidth = 2.dp.toPx())
    }
}

@OptIn(ExperimentalTextApi::class)
private fun DrawScope.drawLabel(
    text: String, at: Offset, textStyle: TextStyle, textMeasurer: TextMeasurer, align: String
) {
    val layout = textMeasurer.measure(
        AnnotatedString(text.take(LessonCanvasBounds.MAX_LABEL_CHARS)), style = textStyle
    )
    val dx = when (align) { "center" -> -layout.size.width / 2f; "end" -> -layout.size.width.toFloat(); else -> 0f }
    drawText(layout, topLeft = Offset(at.x + dx, at.y))
}
