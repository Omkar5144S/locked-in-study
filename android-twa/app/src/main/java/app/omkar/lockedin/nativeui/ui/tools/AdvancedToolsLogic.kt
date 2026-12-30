package app.omkar.lockedin.nativeui.ui.tools

import androidx.compose.runtime.Immutable
import app.omkar.lockedin.nativeui.data.ConceptGraphLogic
import app.omkar.lockedin.nativeui.ink.MathSolver
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.sin

// ─────────────────────────────────────────────────────────────────────────────
// 1. Math Sandbox (off-main-thread expression eval + curve sampling)
// ─────────────────────────────────────────────────────────────────────────────

@Immutable
data class MathSandboxEntry(
    val id: Int,
    val expression: String,
    val result: String?,
    val isError: Boolean
)

@Immutable
data class MathSandboxPlotPoint(
    val x: Float,
    val y: Float
)

object MathSandboxEngine {
    val QUICK_EXPRESSIONS = listOf(
        "sqrt(2)^2",
        "pi * 4",
        "(12 + 8) / 5",
        "2^10 - 24",
        "15% * 200",
        "sqrt(144) + 5^2"
    )

    /**
     * Evaluates a sandbox arithmetic expression off the main thread using [MathSolver].
     */
    suspend fun evaluateAsync(
        expression: String,
        entryId: Int,
        dispatcher: CoroutineDispatcher = Dispatchers.Default
    ): MathSandboxEntry = withContext(dispatcher) {
        val trimmed = expression.trim()
        if (trimmed.isEmpty()) {
            return@withContext MathSandboxEntry(
                id = entryId,
                expression = "",
                result = null,
                isError = true
            )
        }
        val solved = runCatching { MathSolver.evaluateExpression(trimmed) }.getOrNull()
        MathSandboxEntry(
            id = entryId,
            expression = trimmed,
            result = solved ?: "Invalid expression",
            isError = solved == null
        )
    }

    /**
     * Samples a normalized wave preview curve for `[xMin..xMax]` off the main thread.
     * Supports simple parameter `scale` derived from the latest numeric result.
     */
    suspend fun samplePreviewCurveAsync(
        amplitudeSeed: Double,
        sampleCount: Int = 64,
        dispatcher: CoroutineDispatcher = Dispatchers.Default
    ): List<MathSandboxPlotPoint> = withContext(dispatcher) {
        val count = sampleCount.coerceIn(8, 256)
        val freq = (1.0 + (abs(amplitudeSeed) % 4.0) * 0.5).coerceIn(1.0, 3.0)
        val out = ArrayList<MathSandboxPlotPoint>(count)
        for (i in 0 until count) {
            val t = i.toFloat() / (count - 1).toFloat()
            val y = (0.5 + 0.36 * sin(t * Math.PI * 2.0 * freq)).toFloat().coerceIn(0.05f, 0.95f)
            out.add(MathSandboxPlotPoint(x = t, y = y))
        }
        out
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 2. Voice-Over-Ink (non-blocking audio amplitude / stroke alignment)
// ─────────────────────────────────────────────────────────────────────────────

@Immutable
data class VoiceInkSegment(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val amplitude: Float,
    val strokeCount: Int
)

@Immutable
data class VoiceOverInkState(
    val segments: List<VoiceInkSegment> = emptyList(),
    val totalDurationMs: Long = 0L,
    val totalStrokes: Int = 0,
    val isRecording: Boolean = false,
    val isPlaying: Boolean = false,
    val progress: Float = 0f,
    val statusNote: String = "Ready to link voice narration with dry ink strokes."
)

object VoiceOverInkProcessor {
    /**
     * Builds normalized waveform segments aligned to stroke timestamps off the main thread.
     * Safe for PCM sample arrays or stroke-only sessions (no blocking main-thread DSP).
     */
    suspend fun buildSegmentsAsync(
        strokes: List<SharedStroke>,
        pcmSamples: ShortArray? = null,
        bucketCount: Int = 24,
        dispatcher: CoroutineDispatcher = Dispatchers.Default
    ): List<VoiceInkSegment> = withContext(dispatcher) {
        val buckets = bucketCount.coerceIn(4, 96)
        if (strokes.isEmpty() && (pcmSamples == null || pcmSamples.isEmpty())) {
            return@withContext emptyList()
        }

        val sorted = strokes.sortedBy { it.createdAtMs }
        val hasRealTime = sorted.any { it.createdAtMs > 0L }
        val startBase = if (hasRealTime) {
            sorted.firstOrNull { it.createdAtMs > 0L }?.createdAtMs ?: 0L
        } else {
            0L
        }
        val durationMs = if (hasRealTime) {
            ((sorted.lastOrNull()?.createdAtMs ?: startBase) - startBase).coerceAtLeast(1_000L)
        } else {
            (sorted.size.coerceAtLeast(1) * 500L)
        }

        val bucketStrokeCounts = IntArray(buckets)
        for (i in sorted.indices) {
            val rel = if (hasRealTime && sorted[i].createdAtMs >= startBase) {
                sorted[i].createdAtMs - startBase
            } else {
                i * 500L
            }
            val frac = (rel.toDouble() / durationMs.toDouble()).coerceIn(0.0, 0.9999)
            bucketStrokeCounts[(frac * buckets).toInt().coerceIn(0, buckets - 1)]++
        }

        val stepMs = durationMs / buckets
        val maxStrokes = bucketStrokeCounts.maxOrNull()?.coerceAtLeast(1) ?: 1
        val out = ArrayList<VoiceInkSegment>(buckets)
        for (b in 0 until buckets) {
            val pcmAmp = if (pcmSamples != null && pcmSamples.isNotEmpty()) {
                val from = (b.toLong() * pcmSamples.size / buckets).toInt()
                val to = (((b + 1).toLong() * pcmSamples.size / buckets).toInt()).coerceAtLeast(from + 1).coerceAtMost(pcmSamples.size)
                var sum = 0.0
                for (k in from until to) {
                    sum += abs(pcmSamples[k].toInt())
                }
                ((sum / (to - from)) / Short.MAX_VALUE.toDouble()).toFloat().coerceIn(0f, 1f)
            } else {
                (bucketStrokeCounts[b].toFloat() / maxStrokes.toFloat()).coerceIn(0.08f, 1f)
            }
            out.add(
                VoiceInkSegment(
                    index = b,
                    startMs = b * stepMs,
                    endMs = (b + 1) * stepMs,
                    amplitude = pcmAmp,
                    strokeCount = bucketStrokeCounts[b]
                )
            )
        }
        out
    }

    fun activeSegmentIndex(segments: List<VoiceInkSegment>, progress: Float): Int {
        if (segments.isEmpty()) return -1
        val p = progress.coerceIn(0f, 1f)
        return (p * (segments.size - 1)).toInt().coerceIn(0, segments.size - 1)
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 3. Mirror Mode (off-main-thread stroke symmetry reflection)
// ─────────────────────────────────────────────────────────────────────────────

enum class MirrorAxis(val label: String) {
    HORIZONTAL("Horizontal"),
    VERTICAL("Vertical"),
    QUAD("Quad")
}

@Immutable
data class MirrorPreviewData(
    val original: List<SharedStroke> = emptyList(),
    val reflected: List<SharedStroke> = emptyList(),
    val axis: MirrorAxis = MirrorAxis.HORIZONTAL
)

object MirrorModeEngine {
    /**
     * Generates symmetric reflections of normalized [0..1] dry ink strokes off the main thread.
     * Never mutates the input [strokes] list or active wet stroke buffers.
     */
    suspend fun reflectStrokesAsync(
        strokes: List<SharedStroke>,
        axis: MirrorAxis,
        dispatcher: CoroutineDispatcher = Dispatchers.Default
    ): MirrorPreviewData = withContext(dispatcher) {
        if (strokes.isEmpty()) {
            return@withContext MirrorPreviewData(emptyList(), emptyList(), axis)
        }
        val reflected = ArrayList<SharedStroke>(strokes.size * if (axis == MirrorAxis.QUAD) 3 else 1)
        for (stroke in strokes) {
            if (stroke.isEraser || stroke.points.size < 2) continue
            when (axis) {
                MirrorAxis.HORIZONTAL -> {
                    reflected.add(
                        stroke.copy(
                            id = "${stroke.id}_mh",
                            points = stroke.points.map { NormalizedPoint((1f - it.x).coerceIn(0f, 1f), it.y) },
                            alpha = (stroke.alpha * 0.65f).coerceIn(0.2f, 1f)
                        )
                    )
                }
                MirrorAxis.VERTICAL -> {
                    reflected.add(
                        stroke.copy(
                            id = "${stroke.id}_mv",
                            points = stroke.points.map { NormalizedPoint(it.x, (1f - it.y).coerceIn(0f, 1f)) },
                            alpha = (stroke.alpha * 0.65f).coerceIn(0.2f, 1f)
                        )
                    )
                }
                MirrorAxis.QUAD -> {
                    reflected.add(
                        stroke.copy(
                            id = "${stroke.id}_qh",
                            points = stroke.points.map { NormalizedPoint((1f - it.x).coerceIn(0f, 1f), it.y) },
                            alpha = (stroke.alpha * 0.55f).coerceIn(0.2f, 1f)
                        )
                    )
                    reflected.add(
                        stroke.copy(
                            id = "${stroke.id}_qv",
                            points = stroke.points.map { NormalizedPoint(it.x, (1f - it.y).coerceIn(0f, 1f)) },
                            alpha = (stroke.alpha * 0.55f).coerceIn(0.2f, 1f)
                        )
                    )
                    reflected.add(
                        stroke.copy(
                            id = "${stroke.id}_qhv",
                            points = stroke.points.map {
                                NormalizedPoint((1f - it.x).coerceIn(0f, 1f), (1f - it.y).coerceIn(0f, 1f))
                            },
                            alpha = (stroke.alpha * 0.45f).coerceIn(0.2f, 1f)
                        )
                    )
                }
            }
        }
        MirrorPreviewData(original = strokes, reflected = reflected, axis = axis)
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 4. Concept Thread (ordered prerequisite → focus → dependent chain)
// ─────────────────────────────────────────────────────────────────────────────

enum class ConceptThreadNodeRole {
    PREREQUISITE,
    CURRENT,
    NEXT
}

@Immutable
data class ConceptThreadNode(
    val id: String,
    val title: String,
    val role: ConceptThreadNodeRole,
    val masteryFraction: Float = 0f,
    val edgeLabel: String = "requires"
)

@Immutable
data class ConceptThreadState(
    val anchorId: String = "",
    val nodes: List<ConceptThreadNode> = emptyList(),
    val completedCount: Int = 0
)

object ConceptThreadBuilder {
    fun build(
        anchorChapterId: String,
        edges: List<ConceptGraphLogic.Edge>,
        masteryByChapter: Map<String, Float> = emptyMap()
    ): ConceptThreadState {
        val anchor = anchorChapterId.trim()
        if (anchor.isEmpty()) return ConceptThreadState()

        val nodes = ArrayList<ConceptThreadNode>()
        val prereqs = ConceptGraphLogic.prerequisitesOf(anchor, edges)
        for (id in prereqs) {
            nodes.add(
                ConceptThreadNode(
                    id = id,
                    title = ConceptGraphLogic.prettyName(id),
                    role = ConceptThreadNodeRole.PREREQUISITE,
                    masteryFraction = (masteryByChapter[id] ?: 0f).coerceIn(0f, 1f),
                    edgeLabel = "prerequisite"
                )
            )
        }
        nodes.add(
            ConceptThreadNode(
                id = anchor,
                title = ConceptGraphLogic.prettyName(anchor),
                role = ConceptThreadNodeRole.CURRENT,
                masteryFraction = (masteryByChapter[anchor] ?: 0f).coerceIn(0f, 1f),
                edgeLabel = "focus"
            )
        )
        val dependents = ConceptGraphLogic.dependentsOf(anchor, edges)
        for (id in dependents) {
            nodes.add(
                ConceptThreadNode(
                    id = id,
                    title = ConceptGraphLogic.prettyName(id),
                    role = ConceptThreadNodeRole.NEXT,
                    masteryFraction = (masteryByChapter[id] ?: 0f).coerceIn(0f, 1f),
                    edgeLabel = "unlocks"
                )
            )
        }
        val completed = nodes.count { it.masteryFraction >= 0.7f }
        return ConceptThreadState(
            anchorId = anchor,
            nodes = nodes,
            completedCount = completed
        )
    }
}
