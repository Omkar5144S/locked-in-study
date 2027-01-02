package app.omkar.lockedin.nativeui.ui.learning

import androidx.compose.runtime.Immutable
import app.omkar.lockedin.data.db.FormulaBankEntryEntity
import app.omkar.lockedin.nativeui.ai.local.LiteRtInferenceSession
import app.omkar.lockedin.nativeui.ai.local.LocalAiModelStorage
import app.omkar.lockedin.nativeui.ai.local.SenseiAction
import app.omkar.lockedin.nativeui.ai.local.SenseiModelStatus
import app.omkar.lockedin.nativeui.ai.local.ThermalGuardrail
import app.omkar.lockedin.nativeui.data.ConceptGraphLogic
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// ─────────────────────────────────────────────────────────────────────────────
// 1. Lecture Replay (dry ink stroke timeline scrubbing, off-main-thread slicing)
// ─────────────────────────────────────────────────────────────────────────────

@Immutable
data class LectureReplayFrame(
    val stroke: SharedStroke,
    val relativeTimeMs: Long,
    val index: Int
)

@Immutable
class LectureReplayTimeline(
    val frames: List<LectureReplayFrame>,
    val totalDurationMs: Long
) {
    val isEmpty: Boolean get() = frames.isEmpty()

    /**
     * O(log N) binary-search prefix slice returning strokes completed at or before [progress]
     * in `0f..1f`. Safe to call on a background dispatcher for smooth non-blocking scrubbing.
     */
    fun strokesUpToProgress(progress: Float): List<SharedStroke> {
        if (frames.isEmpty()) return emptyList()
        val p = progress.coerceIn(0f, 1f)
        if (p <= 0f) return emptyList()
        if (p >= 1f) return frames.map { it.stroke }
        val cutoffMs = (totalDurationMs * p).toLong()
        var lo = 0
        var hi = frames.size - 1
        var lastMatch = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (frames[mid].relativeTimeMs <= cutoffMs) {
                lastMatch = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return if (lastMatch < 0) emptyList() else frames.subList(0, lastMatch + 1).map { it.stroke }
    }

    /** Off-main-thread slicing helper ensuring UI scrubbing never blocks the main thread. */
    suspend fun sliceAtProgressAsync(
        progress: Float,
        dispatcher: CoroutineDispatcher = Dispatchers.Default
    ): List<SharedStroke> = withContext(dispatcher) {
        strokesUpToProgress(progress)
    }

    companion object {
        private const val SYNTHETIC_STEP_MS = 250L

        fun fromStrokes(strokes: List<SharedStroke>): LectureReplayTimeline {
            if (strokes.isEmpty()) {
                return LectureReplayTimeline(emptyList(), 0L)
            }
            val hasTimestamps = strokes.any { it.createdAtMs > 0L }
            val sorted = if (hasTimestamps) {
                strokes.sortedBy { it.createdAtMs }
            } else {
                strokes
            }
            val baseTime = if (hasTimestamps) {
                sorted.firstOrNull { it.createdAtMs > 0L }?.createdAtMs ?: 0L
            } else {
                0L
            }
            val frames = sorted.mapIndexed { idx, stroke ->
                val rel = if (hasTimestamps && stroke.createdAtMs >= baseTime) {
                    stroke.createdAtMs - baseTime
                } else {
                    idx * SYNTHETIC_STEP_MS
                }
                LectureReplayFrame(stroke = stroke, relativeTimeMs = rel, index = idx)
            }
            val maxRel = frames.lastOrNull()?.relativeTimeMs ?: 0L
            return LectureReplayTimeline(
                frames = frames,
                totalDurationMs = maxRel.coerceAtLeast(1L)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 2. Socratic Hints (Sensei Local AI text overlay with mandatory ThermalGuardrail)
// ─────────────────────────────────────────────────────────────────────────────

@Immutable
sealed class SocraticHintState {
    data object Idle : SocraticHintState()
    data object Generating : SocraticHintState()
    data class ThermalPaused(val message: String) : SocraticHintState()
    data class ModelUnavailable(val reason: String) : SocraticHintState()
    data class Ready(
        val hintText: String,
        val guidingQuestion: String,
        val thermalThrottled: Boolean = false
    ) : SocraticHintState()
    data class Error(val message: String) : SocraticHintState()
}

/**
 * Gates every local Sensei Socratic hint request behind BOTH:
 * 1. Disk-verified model status ([LocalAiModelStorage.canStartInference])
 * 2. Live [ThermalGuardrail.sampleCurrent] check (refuses inference when `SenseiAction.PAUSE`)
 */
class SocraticHintController(
    private val thermalGuardrail: ThermalGuardrail,
    private val inferenceSession: LiteRtInferenceSession? = null,
    private val statusProvider: () -> SenseiModelStatus
) {
    suspend fun requestHint(
        problemContext: String,
        studentAttempt: String = ""
    ): SocraticHintState {
        // Gate 1: Verify model integrity on disk BEFORE touching inference.
        val modelStatus = statusProvider()
        if (!LocalAiModelStorage.canStartInference(modelStatus)) {
            val reason = when (modelStatus) {
                is SenseiModelStatus.ModelMissing -> "Sensei local model is not downloaded yet."
                is SenseiModelStatus.Queued -> "Sensei local model download is queued."
                is SenseiModelStatus.Downloading -> "Sensei local model is still downloading."
                is SenseiModelStatus.Verifying -> "Sensei local model is verifying its SHA-256 checksum."
                is SenseiModelStatus.Paused -> "Sensei local model download is paused."
                is SenseiModelStatus.DownloadFailed -> "Sensei model download failed: ${modelStatus.reason}"
                is SenseiModelStatus.Ready -> "Sensei model file is unverified on disk."
            }
            return SocraticHintState.ModelUnavailable(reason)
        }

        // Gate 2: Mandatory ThermalGuardrail check BEFORE inference starts.
        val budget = thermalGuardrail.sampleCurrent()
        if (budget.action == SenseiAction.PAUSE) {
            return SocraticHintState.ThermalPaused(
                "Device is running warm. Sensei local hints are paused until thermals cool down."
            )
        }

        val session = inferenceSession
            ?: return SocraticHintState.ModelUnavailable("Sensei runtime session is not initialized.")

        val schema = """{"hint":"string","question":"string"}"""
        val systemPrompt =
            "You are Sensei, a Socratic JEE tutor. Give ONE concise nudge without revealing the final answer."
        val userPrompt = buildString {
            append("Problem: ").append(problemContext.trim().take(600))
            if (studentAttempt.isNotBlank()) {
                append("\nAttempt: ").append(studentAttempt.trim().take(300))
            }
        }
        val maxTokens = if (budget.action == SenseiAction.THROTTLE) 96 else 180
        val result = session.classifyStructuredJson(
            baseSystemPrompt = systemPrompt,
            jsonSchema = schema,
            userPrompt = userPrompt,
            temperature = 0.15f,
            maxOutputTokens = maxTokens
        )
        if (result.thermalPaused) {
            return SocraticHintState.ThermalPaused(
                "Thermal limit reached during inference. Try again shortly."
            )
        }
        if (!result.ok || result.json.isNullOrBlank()) {
            return SocraticHintState.Error(result.error ?: "Unable to generate a Socratic hint right now.")
        }
        return runCatching {
            val obj = JSONObject(result.json)
            val hint = obj.optString("hint").trim().ifEmpty { "Check the governing principle and sign convention." }
            val question = obj.optString("question").trim().ifEmpty { "Which constraint applies at the boundary?" }
            SocraticHintState.Ready(
                hintText = hint,
                guidingQuestion = question,
                thermalThrottled = result.thermalThrottled || budget.action == SenseiAction.THROTTLE
            )
        }.getOrElse {
            SocraticHintState.Error("Received malformed hint payload from Sensei.")
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 3. Ink DNA (stroke pattern metrics)
// ─────────────────────────────────────────────────────────────────────────────

@Immutable
data class InkDnaMetrics(
    val strokeCount: Int = 0,
    val totalPoints: Int = 0,
    val avgStrokeLength: Float = 0f,
    val avgPointsPerStroke: Float = 0f,
    val directionCoherence: Float = 0f,
    val curvatureScore: Float = 0f,
    val eraserRatio: Float = 0f,
    val dominantAngleDeg: Float = 0f
)

object InkDnaAnalyzer {
    fun analyze(strokes: List<SharedStroke>): InkDnaMetrics {
        if (strokes.isEmpty()) return InkDnaMetrics()
        var totalPoints = 0
        var totalLength = 0f
        var eraserCount = 0
        var sumCos = 0.0
        var sumSin = 0.0
        var dirSegments = 0
        var turnSum = 0.0
        var turnCount = 0

        for (stroke in strokes) {
            if (stroke.isEraser) eraserCount++
            val pts = stroke.points
            totalPoints += pts.size
            if (pts.size < 2) continue

            var prevAngle: Double? = null
            for (i in 1 until pts.size) {
                val dx = (pts[i].x - pts[i - 1].x).toDouble()
                val dy = (pts[i].y - pts[i - 1].y).toDouble()
                val segLen = hypot(dx, dy)
                if (segLen < 1e-5) continue
                totalLength += segLen.toFloat()
                val angle = atan2(dy, dx)
                sumCos += cos(angle)
                sumSin += sin(angle)
                dirSegments++
                prevAngle?.let { pa ->
                    var delta = angle - pa
                    while (delta > PI) delta -= 2.0 * PI
                    while (delta < -PI) delta += 2.0 * PI
                    turnSum += kotlin.math.abs(delta)
                    turnCount++
                }
                prevAngle = angle
            }
        }

        val countF = strokes.size.toFloat()
        val coherence = if (dirSegments > 0) {
            (hypot(sumCos, sumSin) / dirSegments.toDouble()).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }
        val curvature = if (turnCount > 0) {
            ((turnSum / turnCount.toDouble()) / PI).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }
        val dominantDeg = if (dirSegments > 0) {
            ((atan2(sumSin, sumCos) * 180.0 / PI) + 360.0).rem(360.0).toFloat()
        } else {
            0f
        }

        return InkDnaMetrics(
            strokeCount = strokes.size,
            totalPoints = totalPoints,
            avgStrokeLength = totalLength / countF,
            avgPointsPerStroke = totalPoints.toFloat() / countF,
            directionCoherence = coherence,
            curvatureScore = curvature,
            eraserRatio = (eraserCount.toFloat() / countF).coerceIn(0f, 1f),
            dominantAngleDeg = dominantDeg
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 4. Formula Genealogy (derivation trees from ConceptGraph + FormulaBank)
// ─────────────────────────────────────────────────────────────────────────────

@Immutable
data class FormulaGenealogyNode(
    val id: String,
    val label: String,
    val formulaPreview: String?,
    val role: Role
) {
    enum class Role { PREREQUISITE, ROOT, DEPENDENT }
}

@Immutable
data class FormulaGenealogyTree(
    val rootId: String,
    val prerequisites: List<FormulaGenealogyNode> = emptyList(),
    val root: FormulaGenealogyNode? = null,
    val dependents: List<FormulaGenealogyNode> = emptyList()
)

object FormulaGenealogyBuilder {
    fun buildTree(
        rootChapterId: String,
        edges: List<ConceptGraphLogic.Edge>,
        formulas: List<FormulaBankEntryEntity>
    ): FormulaGenealogyTree {
        if (rootChapterId.isBlank()) return FormulaGenealogyTree(rootId = "")
        val normalizedRoot = rootChapterId.trim()
        val formulaByChapter = formulas.groupBy {
            it.chapter.trim().lowercase().replace(' ', '_')
        }
        fun previewFor(chapterId: String): String? =
            formulaByChapter[chapterId.trim().lowercase().replace(' ', '_')]
                ?.firstOrNull()
                ?.formulaText

        val prereqs = ConceptGraphLogic.prerequisitesOf(normalizedRoot, edges).map { id ->
            FormulaGenealogyNode(
                id = id,
                label = ConceptGraphLogic.prettyName(id),
                formulaPreview = previewFor(id),
                role = FormulaGenealogyNode.Role.PREREQUISITE
            )
        }
        val dependents = ConceptGraphLogic.dependentsOf(normalizedRoot, edges).map { id ->
            FormulaGenealogyNode(
                id = id,
                label = ConceptGraphLogic.prettyName(id),
                formulaPreview = previewFor(id),
                role = FormulaGenealogyNode.Role.DEPENDENT
            )
        }
        val rootNode = FormulaGenealogyNode(
            id = normalizedRoot,
            label = ConceptGraphLogic.prettyName(normalizedRoot),
            formulaPreview = previewFor(normalizedRoot),
            role = FormulaGenealogyNode.Role.ROOT
        )
        return FormulaGenealogyTree(
            rootId = normalizedRoot,
            prerequisites = prereqs,
            root = rootNode,
            dependents = dependents
        )
    }
}
