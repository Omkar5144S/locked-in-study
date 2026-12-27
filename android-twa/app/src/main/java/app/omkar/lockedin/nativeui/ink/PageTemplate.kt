package app.omkar.lockedin.nativeui.ink

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import app.omkar.lockedin.R

/**
 * Page background templates rendered underneath ink strokes in [InkRenderer].
 */
enum class PageTemplate(val labelResId: Int) {
    BLANK(R.string.ink_template_blank),
    RULED(R.string.ink_template_ruled),
    GRID_SMALL(R.string.ink_template_grid_small),
    GRID_LARGE(R.string.ink_template_grid_large),
    DOT_GRID(R.string.ink_template_dot_grid),
    CORNELL(R.string.ink_template_cornell);

    companion object {
        fun fromStorageName(name: String?): PageTemplate {
            if (name.isNullOrBlank()) return BLANK
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: BLANK
        }
    }
}

sealed class TemplateDrawCommand {
    data class Line(
        val x1: Float,
        val y1: Float,
        val x2: Float,
        val y2: Float,
        val isAccent: Boolean = false
    ) : TemplateDrawCommand()

    data class Dot(
        val cx: Float,
        val cy: Float,
        val radiusPx: Float
    ) : TemplateDrawCommand()
}

/**
 * Pure-Kotlin geometry generator for [PageTemplate] background layers.
 * Spacing follows the v3.4.1.1 spec:
 * - RULED: horizontal lines every 32dp
 * - GRID_SMALL: horizontal + vertical lines every 16dp
 * - GRID_LARGE: horizontal + vertical lines every 32dp
 * - DOT_GRID: 2dp diameter dots (1dp radius) at every 16dp intersection
 * - CORNELL: RULED + vertical cue line at 25% width + horizontal summary line at 85% height
 */
object PageTemplateGeometry {
    const val RULED_STEP_DP = 32f
    const val GRID_SMALL_STEP_DP = 16f
    const val GRID_LARGE_STEP_DP = 32f
    const val DOT_SPACING_DP = 16f
    const val DOT_DIAMETER_DP = 2f
    const val CORNELL_HEADER_HEIGHT_FRACTION = 0.10f
    const val CORNELL_CUE_WIDTH_FRACTION = 0.25f
    const val CORNELL_SUMMARY_HEIGHT_FRACTION = 0.85f

    fun computeCommands(
        template: PageTemplate,
        widthPx: Float,
        heightPx: Float,
        density: Float = 1f
    ): List<TemplateDrawCommand> {
        if (template == PageTemplate.BLANK || widthPx <= 0f || heightPx <= 0f) return emptyList()
        val d = density.coerceAtLeast(0.5f)
        val commands = ArrayList<TemplateDrawCommand>()

        when (template) {
            PageTemplate.BLANK -> Unit
            PageTemplate.RULED -> {
                val step = RULED_STEP_DP * d
                var y = step
                while (y < heightPx) {
                    commands.add(TemplateDrawCommand.Line(0f, y, widthPx, y))
                    y += step
                }
            }
            PageTemplate.GRID_SMALL -> {
                val step = GRID_SMALL_STEP_DP * d
                var y = step
                while (y < heightPx) {
                    commands.add(TemplateDrawCommand.Line(0f, y, widthPx, y))
                    y += step
                }
                var x = step
                while (x < widthPx) {
                    commands.add(TemplateDrawCommand.Line(x, 0f, x, heightPx))
                    x += step
                }
            }
            PageTemplate.GRID_LARGE -> {
                val step = GRID_LARGE_STEP_DP * d
                var y = step
                while (y < heightPx) {
                    commands.add(TemplateDrawCommand.Line(0f, y, widthPx, y))
                    y += step
                }
                var x = step
                while (x < widthPx) {
                    commands.add(TemplateDrawCommand.Line(x, 0f, x, heightPx))
                    x += step
                }
            }
            PageTemplate.DOT_GRID -> {
                val step = DOT_SPACING_DP * d
                val radius = (DOT_DIAMETER_DP * 0.5f) * d
                var y = step
                while (y < heightPx) {
                    var x = step
                    while (x < widthPx) {
                        commands.add(TemplateDrawCommand.Dot(x, y, radius))
                        x += step
                    }
                    y += step
                }
            }
            PageTemplate.CORNELL -> {
                val step = RULED_STEP_DP * d
                val headerY = heightPx * CORNELL_HEADER_HEIGHT_FRACTION
                val summaryY = heightPx * CORNELL_SUMMARY_HEIGHT_FRACTION
                val cueX = widthPx * CORNELL_CUE_WIDTH_FRACTION
                commands.add(TemplateDrawCommand.Line(0f, headerY, widthPx, headerY, isAccent = true))
                var y = headerY + step
                while (y < summaryY) {
                    commands.add(TemplateDrawCommand.Line(cueX, y, widthPx, y))
                    y += step
                }
                commands.add(TemplateDrawCommand.Line(cueX, headerY, cueX, summaryY, isAccent = true))
                commands.add(TemplateDrawCommand.Line(0f, summaryY, widthPx, summaryY, isAccent = true))
            }
        }
        return commands
    }
}

fun DrawScope.drawPageTemplate(
    template: PageTemplate,
    lineColor: Color,
    density: Float
) {
    if (template == PageTemplate.BLANK) return
    val baseColor = lineColor.copy(alpha = 0.15f)
    val accentColor = lineColor.copy(alpha = 0.28f)
    val commands = PageTemplateGeometry.computeCommands(template, size.width, size.height, density)
    val thinWidth = (1f * density).coerceAtLeast(1f)
    val accentWidth = (1.5f * density).coerceAtLeast(1.5f)
    for (cmd in commands) {
        when (cmd) {
            is TemplateDrawCommand.Line -> drawLine(
                color = if (cmd.isAccent) accentColor else baseColor,
                start = Offset(cmd.x1, cmd.y1),
                end = Offset(cmd.x2, cmd.y2),
                strokeWidth = if (cmd.isAccent) accentWidth else thinWidth
            )
            is TemplateDrawCommand.Dot -> drawCircle(
                color = baseColor,
                radius = cmd.radiusPx,
                center = Offset(cmd.cx, cmd.cy)
            )
        }
    }
}
