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
        density: Float = 1f,
        vpLeft: Float = 0f,
        vpTop: Float = 0f,
        vpRight: Float = widthPx,
        vpBottom: Float = heightPx,
        infiniteMode: Boolean = false
    ): List<TemplateDrawCommand> {
        if (template == PageTemplate.BLANK || widthPx <= 0f || heightPx <= 0f) return emptyList()
        val d = density.coerceAtLeast(0.5f)
        val commands = ArrayList<TemplateDrawCommand>()
        val left = if (infiniteMode) vpLeft else 0f
        val top = if (infiniteMode) vpTop else 0f
        val right = if (infiniteMode) vpRight else widthPx
        val bottom = if (infiniteMode) vpBottom else heightPx
        fun firstStep(bound: Float, step: Float): Float =
            if (infiniteMode) kotlin.math.floor(bound / step) * step else step
        fun inRange(v: Float, max: Float): Boolean =
            if (infiniteMode) v <= max else v < max

        when (template) {
            PageTemplate.BLANK -> Unit
            PageTemplate.RULED -> {
                val step = RULED_STEP_DP * d
                var y = firstStep(top, step)
                while (inRange(y, bottom)) {
                    commands.add(TemplateDrawCommand.Line(left, y, right, y))
                    y += step
                }
            }
            PageTemplate.GRID_SMALL -> {
                val step = GRID_SMALL_STEP_DP * d
                var y = firstStep(top, step)
                while (inRange(y, bottom)) {
                    commands.add(TemplateDrawCommand.Line(left, y, right, y))
                    y += step
                }
                var x = firstStep(left, step)
                while (inRange(x, right)) {
                    commands.add(TemplateDrawCommand.Line(x, top, x, bottom))
                    x += step
                }
            }
            PageTemplate.GRID_LARGE -> {
                val step = GRID_LARGE_STEP_DP * d
                var y = firstStep(top, step)
                while (inRange(y, bottom)) {
                    commands.add(TemplateDrawCommand.Line(left, y, right, y))
                    y += step
                }
                var x = firstStep(left, step)
                while (inRange(x, right)) {
                    commands.add(TemplateDrawCommand.Line(x, top, x, bottom))
                    x += step
                }
            }
            PageTemplate.DOT_GRID -> {
                val step = DOT_SPACING_DP * d
                val radius = (DOT_DIAMETER_DP * 0.5f) * d
                var y = firstStep(top, step)
                while (inRange(y, bottom)) {
                    var x = firstStep(left, step)
                    while (inRange(x, right)) {
                        commands.add(TemplateDrawCommand.Dot(x, y, radius))
                        x += step
                    }
                    y += step
                }
            }
            PageTemplate.CORNELL -> {
                val step = RULED_STEP_DP * d
                if (infiniteMode) {
                    // Seamless edge-to-edge ruled + accent margin in infinite mode.
                    var y = firstStep(top, step)
                    while (y <= bottom) {
                        commands.add(TemplateDrawCommand.Line(left, y, right, y))
                        y += step
                    }
                } else {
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
        }
        return commands
    }
}

fun DrawScope.drawPageTemplate(
    template: PageTemplate,
    lineColor: Color,
    density: Float,
    panOffsetX: Float = 0f,
    panOffsetY: Float = 0f,
    zoomScale: Float = 1f,
    infiniteMode: Boolean = false
) {
    if (template == PageTemplate.BLANK) return
    val baseColor = lineColor.copy(alpha = 0.15f)
    val accentColor = lineColor.copy(alpha = 0.28f)
    val z = zoomScale.coerceAtLeast(0.25f)
    val vpLeft = if (infiniteMode) (0.5f - (0.5f + panOffsetX / size.width.coerceAtLeast(1f)) / z) * size.width else 0f
    val vpTop = if (infiniteMode) (0.5f - (0.5f + panOffsetY / size.height.coerceAtLeast(1f)) / z) * size.height else 0f
    val vpRight = if (infiniteMode) vpLeft + size.width / z else size.width
    val vpBottom = if (infiniteMode) vpTop + size.height / z else size.height
    val commands = PageTemplateGeometry.computeCommands(
        template = template,
        widthPx = size.width,
        heightPx = size.height,
        density = density,
        vpLeft = vpLeft,
        vpTop = vpTop,
        vpRight = vpRight,
        vpBottom = vpBottom,
        infiniteMode = infiniteMode
    )
    val scaleInv = if (infiniteMode) 1f / z else 1f
    val thinWidth = (1f * density * scaleInv).coerceAtLeast(0.5f)
    val accentWidth = (1.5f * density * scaleInv).coerceAtLeast(0.75f)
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
                radius = cmd.radiusPx * scaleInv,
                center = Offset(cmd.cx, cmd.cy)
            )
        }
    }
}
