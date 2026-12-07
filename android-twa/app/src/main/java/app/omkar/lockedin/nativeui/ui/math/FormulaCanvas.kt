package app.omkar.lockedin.nativeui.ui.math

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max

data class MeasuredFormula(
    val width: Float,
    val height: Float,
    val baseline: Float
)

object FormulaRenderer {
    fun measure(
        node: FormulaNode,
        textMeasurer: TextMeasurer,
        fontSizePx: Float,
        density: Float
    ): MeasuredFormula {
        val sp = (fontSizePx / density).sp
        return when (node) {
            is FormulaNode.Text -> {
                if (node.value.isEmpty()) return MeasuredFormula(0f, fontSizePx, fontSizePx * 0.8f)
                val res = textMeasurer.measure(
                    text = node.value,
                    style = TextStyle(
                        fontSize = sp,
                        fontFamily = FontFamily.Serif,
                        fontStyle = if (node.italic) FontStyle.Italic else FontStyle.Normal
                    )
                )
                MeasuredFormula(
                    width = res.size.width.toFloat(),
                    height = res.size.height.toFloat(),
                    baseline = res.firstBaseline
                )
            }
            is FormulaNode.Row -> {
                if (node.items.isEmpty()) return MeasuredFormula(0f, fontSizePx, fontSizePx * 0.8f)
                val children = node.items.map { measure(it, textMeasurer, fontSizePx, density) }
                val totalW = children.sumOf { it.width.toDouble() }.toFloat()
                val maxAscent = children.maxOf { it.baseline }
                val maxDescent = children.maxOf { it.height - it.baseline }
                MeasuredFormula(totalW, maxAscent + maxDescent, maxAscent)
            }
            is FormulaNode.Chem -> {
                measure(FormulaNode.Row(node.items), textMeasurer, fontSizePx, density)
            }
            is FormulaNode.Fraction -> {
                val childFont = fontSizePx * 0.82f
                val numM = measure(node.num, textMeasurer, childFont, density)
                val denM = measure(node.den, textMeasurer, childFont, density)
                val w = max(numM.width, denM.width) + fontSizePx * 0.35f
                val gap = fontSizePx * 0.22f
                val h = numM.height + gap + denM.height
                val baseline = numM.height + gap * 0.5f + fontSizePx * 0.25f
                MeasuredFormula(w, h, baseline)
            }
            is FormulaNode.Sqrt -> {
                val radM = measure(node.radicand, textMeasurer, fontSizePx, density)
                val idxW = node.index?.let { measure(it, textMeasurer, fontSizePx * 0.6f, density).width } ?: 0f
                val radicalW = fontSizePx * 0.55f + idxW
                val topPad = fontSizePx * 0.2f
                MeasuredFormula(radicalW + radM.width + fontSizePx * 0.15f, radM.height + topPad, radM.baseline + topPad)
            }
            is FormulaNode.Script -> {
                val baseM = measure(node.base, textMeasurer, fontSizePx, density)
                val scriptFont = fontSizePx * 0.68f
                val supM = node.sup?.let { measure(it, textMeasurer, scriptFont, density) }
                val subM = node.sub?.let { measure(it, textMeasurer, scriptFont, density) }
                val scriptW = max(supM?.width ?: 0f, subM?.width ?: 0f)
                val extraTop = if (supM != null) supM.height * 0.45f else 0f
                val extraBot = if (subM != null) subM.height * 0.45f else 0f
                MeasuredFormula(
                    width = baseM.width + scriptW + fontSizePx * 0.06f,
                    height = baseM.height + extraTop + extraBot,
                    baseline = baseM.baseline + extraTop
                )
            }
            is FormulaNode.BigOp -> {
                val symM = textMeasurer.measure(
                    text = node.symbol,
                    style = TextStyle(fontSize = (fontSizePx * 1.35f / density).sp, fontWeight = FontWeight.Normal)
                )
                val limitFont = fontSizePx * 0.65f
                val upperM = node.upper?.let { measure(it, textMeasurer, limitFont, density) }
                val lowerM = node.lower?.let { measure(it, textMeasurer, limitFont, density) }
                val w = max(symM.size.width.toFloat(), max(upperM?.width ?: 0f, lowerM?.width ?: 0f)) + fontSizePx * 0.15f
                val topH = upperM?.height ?: 0f
                val botH = lowerM?.height ?: 0f
                val h = symM.size.height.toFloat() + topH + botH
                MeasuredFormula(w, h, topH + symM.firstBaseline)
            }
            is FormulaNode.Vector -> {
                val innerM = measure(node.inner, textMeasurer, fontSizePx, density)
                val arrowH = fontSizePx * 0.3f
                MeasuredFormula(innerM.width, innerM.height + arrowH, innerM.baseline + arrowH)
            }
            is FormulaNode.Matrix -> {
                val cellFont = fontSizePx * 0.85f
                val colGap = fontSizePx * 0.55f
                val rowGap = fontSizePx * 0.25f
                val numCols = node.rows.maxOfOrNull { it.size } ?: 0
                val colWidths = FloatArray(numCols)
                val rowHeights = FloatArray(node.rows.size)
                node.rows.forEachIndexed { r, row ->
                    var maxH = cellFont
                    row.forEachIndexed { c, cell ->
                        val m = measure(cell, textMeasurer, cellFont, density)
                        colWidths[c] = max(colWidths[c], m.width)
                        maxH = max(maxH, m.height)
                    }
                    rowHeights[r] = maxH
                }
                val contentW = colWidths.sum() + (numCols - 1).coerceAtLeast(0) * colGap
                val contentH = rowHeights.sum() + (node.rows.size - 1).coerceAtLeast(0) * rowGap
                val delimW = if (node.leftDelim.isNotEmpty()) fontSizePx * 0.45f else 0f
                MeasuredFormula(contentW + delimW * 2f, contentH + fontSizePx * 0.2f, (contentH + fontSizePx * 0.2f) * 0.6f)
            }
        }
    }

    fun draw(
        drawScope: DrawScope,
        node: FormulaNode,
        textMeasurer: TextMeasurer,
        x: Float,
        baselineY: Float,
        fontSizePx: Float,
        color: Color,
        density: Float
    ) {
        val sp = (fontSizePx / density).sp
        val strokeW = max(1.2f, fontSizePx * 0.065f)
        when (node) {
            is FormulaNode.Text -> {
                if (node.value.isEmpty()) return
                val res = textMeasurer.measure(
                    text = node.value,
                    style = TextStyle(
                        fontSize = sp,
                        fontFamily = FontFamily.Serif,
                        fontStyle = if (node.italic) FontStyle.Italic else FontStyle.Normal
                    )
                )
                drawScope.drawText(
                    textLayoutResult = res,
                    color = color,
                    topLeft = Offset(x, baselineY - res.firstBaseline)
                )
            }
            is FormulaNode.Row -> {
                var cx = x
                node.items.forEach { item ->
                    val m = measure(item, textMeasurer, fontSizePx, density)
                    draw(drawScope, item, textMeasurer, cx, baselineY, fontSizePx, color, density)
                    cx += m.width
                }
            }
            is FormulaNode.Chem -> {
                draw(drawScope, FormulaNode.Row(node.items), textMeasurer, x, baselineY, fontSizePx, color, density)
            }
            is FormulaNode.Fraction -> {
                val childFont = fontSizePx * 0.82f
                val numM = measure(node.num, textMeasurer, childFont, density)
                val denM = measure(node.den, textMeasurer, childFont, density)
                val totalW = max(numM.width, denM.width) + fontSizePx * 0.35f
                val barY = baselineY - fontSizePx * 0.28f
                val gap = fontSizePx * 0.12f

                val numX = x + (totalW - numM.width) / 2f
                val numBaseY = barY - gap - (numM.height - numM.baseline)
                draw(drawScope, node.num, textMeasurer, numX, numBaseY, childFont, color, density)

                drawScope.drawLine(
                    color = color,
                    start = Offset(x + fontSizePx * 0.08f, barY),
                    end = Offset(x + totalW - fontSizePx * 0.08f, barY),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )

                val denX = x + (totalW - denM.width) / 2f
                val denBaseY = barY + gap + denM.baseline
                draw(drawScope, node.den, textMeasurer, denX, denBaseY, childFont, color, density)
            }
            is FormulaNode.Sqrt -> {
                val radM = measure(node.radicand, textMeasurer, fontSizePx, density)
                val idxW = node.index?.let { measure(it, textMeasurer, fontSizePx * 0.6f, density).width } ?: 0f
                val radicalW = fontSizePx * 0.55f + idxW
                val topY = baselineY - radM.baseline - fontSizePx * 0.12f
                val botY = baselineY + (radM.height - radM.baseline)

                node.index?.let {
                    draw(drawScope, it, textMeasurer, x, topY + fontSizePx * 0.45f, fontSizePx * 0.6f, color, density)
                }

                val path = Path().apply {
                    moveTo(x + idxW + fontSizePx * 0.05f, baselineY - fontSizePx * 0.1f)
                    lineTo(x + idxW + fontSizePx * 0.22f, botY - fontSizePx * 0.05f)
                    lineTo(x + radicalW - fontSizePx * 0.05f, topY)
                    lineTo(x + radicalW + radM.width + fontSizePx * 0.1f, topY)
                }
                drawScope.drawPath(
                    path = path,
                    color = color,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                draw(drawScope, node.radicand, textMeasurer, x + radicalW, baselineY, fontSizePx, color, density)
            }
            is FormulaNode.Script -> {
                val baseM = measure(node.base, textMeasurer, fontSizePx, density)
                draw(drawScope, node.base, textMeasurer, x, baselineY, fontSizePx, color, density)
                val scriptFont = fontSizePx * 0.68f
                val sx = x + baseM.width + fontSizePx * 0.03f
                node.sup?.let {
                    draw(drawScope, it, textMeasurer, sx, baselineY - fontSizePx * 0.42f, scriptFont, color, density)
                }
                node.sub?.let {
                    draw(drawScope, it, textMeasurer, sx, baselineY + fontSizePx * 0.24f, scriptFont, color, density)
                }
            }
            is FormulaNode.BigOp -> {
                val symM = textMeasurer.measure(
                    text = node.symbol,
                    style = TextStyle(fontSize = (fontSizePx * 1.35f / density).sp, fontWeight = FontWeight.Normal)
                )
                val limitFont = fontSizePx * 0.65f
                val upperM = node.upper?.let { measure(it, textMeasurer, limitFont, density) }
                val lowerM = node.lower?.let { measure(it, textMeasurer, limitFont, density) }
                val totalW = max(symM.size.width.toFloat(), max(upperM?.width ?: 0f, lowerM?.width ?: 0f)) + fontSizePx * 0.15f
                val symX = x + (totalW - symM.size.width) / 2f
                val symTop = baselineY - symM.firstBaseline
                drawScope.drawText(symM, color = color, topLeft = Offset(symX, symTop))

                if (node.upper != null && upperM != null) {
                    val ux = x + (totalW - upperM.width) / 2f
                    draw(drawScope, node.upper, textMeasurer, ux, symTop - fontSizePx * 0.08f, limitFont, color, density)
                }
                if (node.lower != null && lowerM != null) {
                    val lx = x + (totalW - lowerM.width) / 2f
                    val symBot = symTop + symM.size.height
                    draw(drawScope, node.lower, textMeasurer, lx, symBot + lowerM.baseline, limitFont, color, density)
                }
            }
            is FormulaNode.Vector -> {
                val innerM = measure(node.inner, textMeasurer, fontSizePx, density)
                draw(drawScope, node.inner, textMeasurer, x, baselineY, fontSizePx, color, density)
                val arrowY = baselineY - innerM.baseline - fontSizePx * 0.12f
                drawScope.drawLine(
                    color = color,
                    start = Offset(x, arrowY),
                    end = Offset(x + innerM.width, arrowY),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
                drawScope.drawLine(
                    color = color,
                    start = Offset(x + innerM.width - fontSizePx * 0.16f, arrowY - fontSizePx * 0.1f),
                    end = Offset(x + innerM.width, arrowY),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
            }
            is FormulaNode.Matrix -> {
                val cellFont = fontSizePx * 0.85f
                val colGap = fontSizePx * 0.55f
                val rowGap = fontSizePx * 0.25f
                val numCols = node.rows.maxOfOrNull { it.size } ?: 0
                val colWidths = FloatArray(numCols)
                val rowHeights = FloatArray(node.rows.size)
                val rowBaselines = FloatArray(node.rows.size)
                node.rows.forEachIndexed { r, row ->
                    var maxH = cellFont
                    var maxB = cellFont * 0.75f
                    row.forEachIndexed { c, cell ->
                        val m = measure(cell, textMeasurer, cellFont, density)
                        colWidths[c] = max(colWidths[c], m.width)
                        maxH = max(maxH, m.height)
                        maxB = max(maxB, m.baseline)
                    }
                    rowHeights[r] = maxH
                    rowBaselines[r] = maxB
                }
                val contentW = colWidths.sum() + (numCols - 1).coerceAtLeast(0) * colGap
                val contentH = rowHeights.sum() + (node.rows.size - 1).coerceAtLeast(0) * rowGap
                val delimW = if (node.leftDelim.isNotEmpty()) fontSizePx * 0.45f else 0f
                val topY = baselineY - (contentH + fontSizePx * 0.2f) * 0.6f
                val botY = topY + contentH + fontSizePx * 0.2f

                if (delimW > 0f) {
                    val bracketCap = fontSizePx * 0.18f
                    // Left bracket
                    drawScope.drawLine(color, Offset(x + delimW * 0.35f, topY), Offset(x + delimW * 0.35f, botY), strokeW)
                    drawScope.drawLine(color, Offset(x + delimW * 0.35f, topY), Offset(x + delimW * 0.35f + bracketCap, topY), strokeW)
                    drawScope.drawLine(color, Offset(x + delimW * 0.35f, botY), Offset(x + delimW * 0.35f + bracketCap, botY), strokeW)
                    // Right bracket
                    val rx = x + delimW * 2f + contentW - delimW * 0.35f
                    drawScope.drawLine(color, Offset(rx, topY), Offset(rx, botY), strokeW)
                    drawScope.drawLine(color, Offset(rx - bracketCap, topY), Offset(rx, topY), strokeW)
                    drawScope.drawLine(color, Offset(rx - bracketCap, botY), Offset(rx, botY), strokeW)
                }

                var cy = topY + fontSizePx * 0.1f
                node.rows.forEachIndexed { r, row ->
                    var cx = x + delimW
                    row.forEachIndexed { c, cell ->
                        val m = measure(cell, textMeasurer, cellFont, density)
                        val cellX = cx + (colWidths[c] - m.width) / 2f
                        draw(drawScope, cell, textMeasurer, cellX, cy + rowBaselines[r], cellFont, color, density)
                        cx += colWidths[c] + colGap
                    }
                    cy += rowHeights[r] + rowGap
                }
            }
        }
    }
}

@Composable
fun FormulaCanvas(
    latex: String,
    color: Color,
    fontSizeSp: Float = 16f,
    modifier: Modifier = Modifier
) {
    val node = remember(latex) { FormulaParser.parse(latex) }
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val fontSizePx = with(density) { fontSizeSp.sp.toPx() }
    val measured = remember(node, fontSizePx) {
        FormulaRenderer.measure(node, textMeasurer, fontSizePx, density.density)
    }
    val widthDp = with(density) { max(measured.width + 12f, 24f).toDp() }
    val heightDp = with(density) { max(measured.height + 8f, 24f).toDp() }

    Box(modifier = modifier.horizontalScroll(rememberScrollState())) {
        Canvas(modifier = Modifier.size(widthDp, heightDp)) {
            FormulaRenderer.draw(
                drawScope = this,
                node = node,
                textMeasurer = textMeasurer,
                x = 6f,
                baselineY = measured.baseline + 4f,
                fontSizePx = fontSizePx,
                color = color,
                density = density.density
            )
        }
    }
}
