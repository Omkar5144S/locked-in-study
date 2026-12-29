package app.omkar.lockedin.nativeui.ui.notebook

import android.graphics.RectF
import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke

/**
 * Patch 5h (v3.5.32) — Pure X-Ray logic shipped ahead of v3.6.0 UI wiring.
 * Zero Compose imports; Android framework dependency limited strictly to [RectF].
 */
data class XRayTarget(
    val strokeIds: List<String>,
    val boundingBox: RectF
)

class XRayController {
    private var active: Boolean = false
    private var lastTargets: List<XRayTarget> = emptyList()

    /**
     * Resolves each [ExtraBlock] with non-empty `strokeIds` against [strokes] and computes
     * its normalized bounding box. Blocks without `strokeIds` (or whose strokes are missing)
     * are skipped cleanly.
     */
    fun identifyTargets(
        blocks: List<ExtraBlock>,
        strokes: List<SharedStroke>
    ): List<XRayTarget> {
        if (blocks.isEmpty() || strokes.isEmpty()) {
            lastTargets = emptyList()
            return emptyList()
        }
        val strokeById = strokes.associateBy { it.id }
        val targets = mutableListOf<XRayTarget>()
        for (block in blocks) {
            if (block.strokeIds.isEmpty()) continue
            val matchedIds = mutableListOf<String>()
            var minX = Float.POSITIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            for (uuid in block.strokeIds) {
                val idStr = uuid.toString()
                val stroke = strokeById[idStr] ?: continue
                if (stroke.points.isEmpty()) continue
                matchedIds.add(idStr)
                for (pt in stroke.points) {
                    if (pt.x < minX) minX = pt.x
                    if (pt.y < minY) minY = pt.y
                    if (pt.x > maxX) maxX = pt.x
                    if (pt.y > maxY) maxY = pt.y
                }
            }
            if (matchedIds.isNotEmpty() && minX.isFinite() && minY.isFinite()) {
                targets.add(
                    XRayTarget(
                        strokeIds = matchedIds,
                        boundingBox = RectF(minX, minY, maxX, maxY)
                    )
                )
            }
        }
        lastTargets = targets
        return targets
    }

    fun toggleXRay(active: Boolean) {
        this.active = active
    }

    fun isActive(): Boolean = active

    /** Returns regions to blur/overlay while X-Ray is active; empty when inactive. */
    fun getBlurRegions(): List<RectF> =
        if (active) lastTargets.map { RectF(it.boundingBox) } else emptyList()
}
