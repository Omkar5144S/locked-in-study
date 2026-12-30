package app.omkar.lockedin.nativeui.ink

import androidx.annotation.Keep
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * v3.6.4 G2: Non-destructive smudge displacement vector for a single stroke point.
 * Raw stroke geometry in [SharedStroke] is never mutated; offsets are applied strictly
 * inside the render overlay pass.
 */
@Keep
data class SmudgeDisplacement(
    val strokeId: String,
    val pointIndex: Int,
    val dx: Float,
    val dy: Float
)

@Keep
data class SmudgeOverlayLayer(
    val id: String,
    val centerX: Float,
    val centerY: Float,
    val radius: Float,
    val deltaX: Float,
    val deltaY: Float,
    val strength: Float = 0.65f,
    val createdAtMs: Long = 0L
)

/**
 * v3.6.4 G2: Pure-Kotlin non-destructive Gaussian smudge engine.
 * Displaces nearby stroke coordinates visually using a short local Gaussian falloff
 * `exp(-d^2 / (2 * sigma^2))` without mutating the source [SharedStroke] list.
 */
@Keep
object SmudgeEngine {

    const val DEFAULT_RADIUS: Float = 0.045f
    const val DEFAULT_STRENGTH: Float = 0.65f

    /**
     * Computes local Gaussian displacements for all stroke samples within [radius]
     * of `(pointerX, pointerY)`. Returns an empty list if input is empty or delta is zero.
     */
    fun computeDisplacements(
        strokes: List<SharedStroke>,
        pointerX: Float,
        pointerY: Float,
        deltaX: Float,
        deltaY: Float,
        radius: Float = DEFAULT_RADIUS,
        strength: Float = DEFAULT_STRENGTH
    ): List<SmudgeDisplacement> {
        if (strokes.isEmpty() || radius <= 0f || strength <= 0f) return emptyList()
        if (abs(deltaX) < 1e-6f && abs(deltaY) < 1e-6f) return emptyList()
        val safeRadius = radius.coerceIn(0.005f, 0.25f)
        val safeStrength = strength.coerceIn(0.05f, 1.5f)
        val sigma = safeRadius * 0.5f
        val invTwoSigmaSq = 1f / (2f * sigma * sigma)
        val rSq = safeRadius * safeRadius

        val out = ArrayList<SmudgeDisplacement>()
        for (stroke in strokes) {
            if (stroke.isEraser || stroke.isTape || stroke.shape == "tape") continue
            val pts = stroke.points
            for (i in pts.indices) {
                val p = pts[i]
                val rx = p.x - pointerX
                val ry = p.y - pointerY
                val dSq = rx * rx + ry * ry
                if (dSq > rSq) continue
                val falloff = exp((-dSq * invTwoSigmaSq).toDouble()).toFloat() * safeStrength
                val ox = (deltaX * falloff).coerceIn(-safeRadius, safeRadius)
                val oy = (deltaY * falloff).coerceIn(-safeRadius, safeRadius)
                if (abs(ox) > 1e-5f || abs(oy) > 1e-5f) {
                    out.add(SmudgeDisplacement(stroke.id, i, ox, oy))
                }
            }
        }
        return out
    }

    /**
     * Produces a render-only view of [stroke] with accumulated [displacements] applied.
     * The original [stroke] and its `points` / `rawPoints` remain 100% untouched.
     */
    fun applyDisplacementsForRender(
        stroke: SharedStroke,
        displacements: List<SmudgeDisplacement>
    ): List<NormalizedPoint> {
        if (displacements.isEmpty() || stroke.points.isEmpty()) return stroke.points
        val relevant = displacements.filter { it.strokeId == stroke.id }
        if (relevant.isEmpty()) return stroke.points
        val rendered = stroke.points.toMutableList()
        for (d in relevant) {
            if (d.pointIndex in rendered.indices) {
                val base = rendered[d.pointIndex]
                rendered[d.pointIndex] = NormalizedPoint(
                    x = (base.x + d.dx).coerceIn(0f, 1f),
                    y = (base.y + d.dy).coerceIn(0f, 1f)
                )
            }
        }
        return rendered
    }

    /**
     * Aggregates multiple incremental displacements per `(strokeId, pointIndex)` into a compact list.
     */
    fun mergeDisplacements(
        existing: List<SmudgeDisplacement>,
        added: List<SmudgeDisplacement>
    ): List<SmudgeDisplacement> {
        if (added.isEmpty()) return existing
        if (existing.isEmpty()) return added
        val acc = LinkedHashMap<Pair<String, Int>, SmudgeDisplacement>(existing.size + added.size)
        for (d in existing) {
            acc[d.strokeId to d.pointIndex] = d
        }
        for (d in added) {
            val key = d.strokeId to d.pointIndex
            val prev = acc[key]
            acc[key] = if (prev == null) {
                d
            } else {
                prev.copy(
                    dx = (prev.dx + d.dx).coerceIn(-0.18f, 0.18f),
                    dy = (prev.dy + d.dy).coerceIn(-0.18f, 0.18f)
                )
            }
        }
        return acc.values.toList()
    }
}

/**
 * v3.6.4 G2: Non-destructive opaque rectangular tape block.
 * Masks ink beneath it visually and moves as a single selectable object while keeping
 * underlying strokes intact.
 */
@Keep
data class TapeMaskObject(
    val id: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val colorArgb: Long = 0xFF334155L,
    val isRevealed: Boolean = false,
    val label: String = ""
) {
    val normLeft: Float get() = min(left, right).coerceIn(0f, 1f)
    val normTop: Float get() = min(top, bottom).coerceIn(0f, 1f)
    val normRight: Float get() = max(left, right).coerceIn(0f, 1f)
    val normBottom: Float get() = max(top, bottom).coerceIn(0f, 1f)
    val width: Float get() = (normRight - normLeft).coerceAtLeast(0f)
    val height: Float get() = (normBottom - normTop).coerceAtLeast(0f)
}

@Keep
object TapeEngine {

    /** Creates a normalized [TapeMaskObject] from drag endpoints `(x0, y0)` to `(x1, y1)`. */
    fun createFromDrag(
        id: String,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        colorArgb: Long = 0xFF334155L,
        minWidth: Float = 0.04f,
        minHeight: Float = 0.025f
    ): TapeMaskObject {
        val rawLeft = min(x0, x1).coerceIn(0f, 1f)
        val rawTop = min(y0, y1).coerceIn(0f, 1f)
        val rawRight = max(rawLeft + minWidth, max(x0, x1)).coerceIn(0f, 1f)
        val rawBottom = max(rawTop + minHeight, max(y0, y1)).coerceIn(0f, 1f)
        return TapeMaskObject(
            id = id,
            left = rawLeft,
            top = rawTop,
            right = rawRight,
            bottom = rawBottom,
            colorArgb = colorArgb
        )
    }

    /** Moves a tape block as a single rigid object clamped within `[0f, 1f]`. */
    fun move(tape: TapeMaskObject, dx: Float, dy: Float): TapeMaskObject {
        val w = tape.width
        val h = tape.height
        val newLeft = (tape.normLeft + dx).coerceIn(0f, (1f - w).coerceAtLeast(0f))
        val newTop = (tape.normTop + dy).coerceIn(0f, (1f - h).coerceAtLeast(0f))
        return tape.copy(
            left = newLeft,
            top = newTop,
            right = (newLeft + w).coerceIn(0f, 1f),
            bottom = (newTop + h).coerceIn(0f, 1f)
        )
    }

    /** Converts a legacy `shape == "tape"` [SharedStroke] to a moved rigid copy without touching other strokes. */
    fun moveTapeStroke(stroke: SharedStroke, dx: Float, dy: Float): SharedStroke {
        if ((!stroke.isTape && stroke.shape != "tape") || stroke.points.size < 2) return stroke
        val p0 = stroke.points.first()
        val p1 = stroke.points.last()
        val moved = move(
            TapeMaskObject(
                id = stroke.id,
                left = p0.x,
                top = p0.y,
                right = p1.x,
                bottom = p1.y,
                colorArgb = stroke.colorArgb
            ),
            dx = dx,
            dy = dy
        )
        return stroke.copy(
            points = listOf(
                NormalizedPoint(moved.left, moved.top),
                NormalizedPoint(moved.right, moved.bottom)
            )
        )
    }

    /** Returns the topmost tape object containing `(x, y)` or null. */
    fun hitTest(tapes: List<TapeMaskObject>, x: Float, y: Float): TapeMaskObject? {
        for (i in tapes.lastIndex downTo 0) {
            val t = tapes[i]
            if (x in t.normLeft..t.normRight && y in t.normTop..t.normBottom) return t
        }
        return null
    }

    /** Toggles opaque mask reveal state non-destructively. */
    fun toggleReveal(tape: TapeMaskObject): TapeMaskObject = tape.copy(isRevealed = !tape.isRevealed)

    /** Returns true if an opaque (unrevealed) tape block visually covers `(x, y)`. */
    fun isPointMasked(tapes: List<TapeMaskObject>, x: Float, y: Float): Boolean {
        for (t in tapes) {
            if (!t.isRevealed && x in t.normLeft..t.normRight && y in t.normTop..t.normBottom) {
                return true
            }
        }
        return false
    }
}

/**
 * v3.6.4 G2: Ephemeral laser pointer variants (~900ms fade, zero permanent stroke storage,
 * zero per-frame procedural noise).
 */
@Keep
enum class LaserVariant(val id: String, val label: String) {
    DOT("dot", "Dot"),
    LINE("line", "Line"),
    RAINBOW("rainbow", "Rainbow");

    companion object {
        fun fromId(id: String?): LaserVariant =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: DOT
    }
}

@Keep
data class LaserTrailSample(
    val id: String,
    val x: Float,
    val y: Float,
    val createdAtMs: Long,
    val colorArgb: Long = 0xFFFF2A85L,
    val variant: LaserVariant = LaserVariant.DOT
)

@Keep
object LaserFadeEngine {

    const val DEFAULT_FADE_MS: Long = 900L

    /** Smoothly decays opacity from `1f` at `age = 0ms` to `0f` at `age >= fadeMs`. */
    fun computeAlpha(createdAtMs: Long, nowMs: Long, fadeMs: Long = DEFAULT_FADE_MS): Float {
        if (fadeMs <= 0L) return 0f
        val ageMs = (nowMs - createdAtMs).coerceAtLeast(0L)
        if (ageMs >= fadeMs) return 0f
        val t = 1f - (ageMs.toFloat() / fadeMs.toFloat())
        return (t * t).coerceIn(0f, 1f)
    }

    /** Drops expired samples so laser overlays never leak memory or persist stroke data. */
    fun pruneExpired(
        samples: List<LaserTrailSample>,
        nowMs: Long,
        fadeMs: Long = DEFAULT_FADE_MS
    ): List<LaserTrailSample> {
        if (samples.isEmpty()) return emptyList()
        return samples.filter { (nowMs - it.createdAtMs) < fadeMs }
    }

    /**
     * Deterministic rainbow hue cycle across normalized progress `t in [0, 1]`.
     * Uses pure piecewise linear HSV->RGB math with zero randomness or procedural noise.
     */
    fun rainbowColorArgb(t: Float): Long {
        val wrapped = ((t % 1f) + 1f) % 1f
        val h = wrapped * 6f
        val sector = h.toInt() % 6
        val f = h - h.toInt()
        val (rf, gf, bf) = when (sector) {
            0 -> Triple(1f, f, 0f)
            1 -> Triple(1f - f, 1f, 0f)
            2 -> Triple(0f, 1f, f)
            3 -> Triple(0f, 1f - f, 1f)
            4 -> Triple(f, 0f, 1f)
            else -> Triple(1f, 0f, 1f - f)
        }
        val r = (rf * 255f).toInt().coerceIn(0, 255)
        val g = (gf * 255f).toInt().coerceIn(0, 255)
        val b = (bf * 255f).toInt().coerceIn(0, 255)
        return (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
    }

    /** Computes segment distance between consecutive laser samples for smooth ribbon culling. */
    fun isConnectedSegment(a: LaserTrailSample, b: LaserTrailSample, maxGapMs: Long = 180L, maxDist: Float = 0.25f): Boolean {
        val dt = abs(b.createdAtMs - a.createdAtMs)
        if (dt > maxGapMs) return false
        return hypot(b.x - a.x, b.y - a.y) <= maxDist
    }
}
