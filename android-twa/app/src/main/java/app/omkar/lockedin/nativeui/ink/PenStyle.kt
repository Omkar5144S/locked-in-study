package app.omkar.lockedin.nativeui.ink

import androidx.compose.ui.graphics.Color
import app.omkar.lockedin.R
import kotlin.math.hypot
import kotlin.random.Random

/**
 * 6 notebook engine pen types for v3.4.1.0+.
 * Distinct from legacy [app.omkar.lockedin.nativeui.ui.rooms.PenStyle] so
 * existing whiteboard and ImmersiveFloatingPenPill remain unaffected.
 */
enum class PenType(val id: String, val labelResId: Int) {
    BALLPOINT("ballpoint", R.string.ink_pen_ballpoint),
    FOUNTAIN("fountain", R.string.ink_pen_fountain),
    PENCIL("pencil", R.string.ink_pen_pencil),
    HIGHLIGHTER("highlighter", R.string.ink_pen_highlighter),
    MARKER("marker", R.string.ink_pen_marker),
    ERASER("eraser", R.string.ink_pen_eraser);

    val supportsPrediction: Boolean
        get() = this != ERASER && this != HIGHLIGHTER

    companion object {
        fun fromId(id: String?): PenType =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: BALLPOINT
    }
}

/**
 * Sub-mode for [PenType.ERASER].
 * STROKE removes whole strokes; PIXEL removes points within radius and splits/shortens strokes.
 */
enum class InkEraserMode(val labelResId: Int) {
    STROKE(R.string.ink_eraser_mode_stroke),
    PIXEL(R.string.ink_eraser_mode_pixel);

    fun toggle(): InkEraserMode = if (this == STROKE) PIXEL else STROKE
}

/**
 * Complete styling parameters for a notebook ink tool.
 */
data class PenStyle(
    val type: PenType,
    val color: Color,
    val baseWidthDp: Float,
    val pressureScale: Float,
    val opacity: Float,
    val jitterPx: Float,
    val eraserMode: InkEraserMode = InkEraserMode.STROKE
) {
    /**
     * Velocity-modulated width for Fountain pen:
     * width = base * (1 + (1 / (1 + velocity)) * 0.5), scaled up to 4x range feel.
     * Slow velocity -> wider; fast velocity -> narrower.
     */
    fun computeFountainWidth(baseDp: Float, velocityPxPerMs: Float): Float {
        val safeVel = velocityPxPerMs.coerceAtLeast(0f)
        val factor = 1f + (1f / (1f + safeVel)) * 0.5f
        return (baseDp * factor).coerceIn(baseDp * 0.6f, baseDp * 4f)
    }

    /**
     * Start/end taper for Fountain pen (first 5 and last 5 points scale to 60%).
     */
    fun applyFountainTaper(width: Float, index: Int, totalCount: Int): Float {
        if (type != PenType.FOUNTAIN || totalCount <= 0) return width
        val taperPoints = 5
        val nearStart = index < taperPoints
        val nearEnd = index >= totalCount - taperPoints
        return if (nearStart || nearEnd) width * 0.6f else width
    }

    /**
     * Computes velocity (px/ms) between two consecutive samples.
     */
    fun computeVelocity(prev: InkPointSample, curr: InkPointSample): Float {
        val dt = (curr.timeMs - prev.timeMs).coerceAtLeast(1L).toFloat()
        val dist = hypot(curr.x - prev.x, curr.y - prev.y)
        return dist / dt
    }

    /**
     * Applies pencil grain jitter to a sample when [jitterPx] > 0f.
     */
    fun applyJitter(point: InkPointSample, random: Random = Random.Default): InkPointSample {
        if (jitterPx <= 0f) return point
        val dx = (random.nextFloat() - 0.5f) * 2f * jitterPx
        val dy = (random.nextFloat() - 0.5f) * 2f * jitterPx
        return point.copy(x = point.x + dx, y = point.y + dy)
    }

    /**
     * Converts this [PenStyle] preset into a stroke record for [points].
     */
    fun toStrokeData(points: List<InkPointSample>): InkStrokeData =
        InkStrokeData(
            points = if (jitterPx > 0f) points.map { applyJitter(it) } else points,
            color = color,
            baseWidthDp = baseWidthDp,
            pressureScale = pressureScale,
            opacity = opacity,
            jitterPx = jitterPx,
            isHighlighter = type == PenType.HIGHLIGHTER,
            isFountain = type == PenType.FOUNTAIN
        )

    companion object {
        fun ballpoint(color: Color = Color.White) = PenStyle(
            type = PenType.BALLPOINT,
            color = color,
            baseWidthDp = 1.5f,
            pressureScale = 0f,
            opacity = 1f,
            jitterPx = 0f
        )

        fun fountain(color: Color = Color.White) = PenStyle(
            type = PenType.FOUNTAIN,
            color = color,
            baseWidthDp = 1.5f,
            pressureScale = 1f,
            opacity = 1f,
            jitterPx = 0f
        )

        fun pencil(color: Color = Color.White) = PenStyle(
            type = PenType.PENCIL,
            color = color,
            baseWidthDp = 2f,
            pressureScale = 0.3f,
            opacity = 0.85f,
            jitterPx = 0.3f
        )

        fun highlighter(color: Color = Color(0xFFFACC15)) = PenStyle(
            type = PenType.HIGHLIGHTER,
            color = color,
            baseWidthDp = 12f,
            pressureScale = 0f,
            opacity = 0.35f,
            jitterPx = 0f
        )

        fun marker(color: Color = Color.White) = PenStyle(
            type = PenType.MARKER,
            color = color,
            baseWidthDp = 4f,
            pressureScale = 0.2f,
            opacity = 1f,
            jitterPx = 0f
        )

        fun eraser(mode: InkEraserMode = InkEraserMode.STROKE) = PenStyle(
            type = PenType.ERASER,
            color = Color.Transparent,
            baseWidthDp = 16f,
            pressureScale = 0f,
            opacity = 1f,
            jitterPx = 0f,
            eraserMode = mode
        )

        fun presetFor(type: PenType, color: Color): PenStyle = when (type) {
            PenType.BALLPOINT -> ballpoint(color)
            PenType.FOUNTAIN -> fountain(color)
            PenType.PENCIL -> pencil(color)
            PenType.HIGHLIGHTER -> highlighter(color)
            PenType.MARKER -> marker(color)
            PenType.ERASER -> eraser()
        }

        val allTypes: List<PenType> = PenType.entries.toList()
    }
}

/**
 * Pure helper for the notebook create dialog's cover accent choices.
 * Ensures defaults always pull from the active theme palette rather than hardcoded Indigo.
 */
object AccentChoices {
    const val WARM_EMBER_FALLBACK_PRIMARY: Long = 0xFFE86A33L

    fun defaultsFromPalette(
        primaryArgb: Long,
        primaryBrightArgb: Long,
        primaryDimArgb: Long
    ): List<Long> = listOf(
        primaryArgb,
        primaryBrightArgb,
        primaryDimArgb,
        0xFF00F5D4L,
        0xFFFACC15L,
        0xFFFF5C72L,
        0xFF34D399L,
        0xFFA855F7L
    ).distinct()
}
