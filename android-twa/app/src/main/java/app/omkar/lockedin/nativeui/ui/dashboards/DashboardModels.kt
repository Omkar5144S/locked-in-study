package app.omkar.lockedin.nativeui.ui.dashboards

import androidx.compose.runtime.Immutable
import app.omkar.lockedin.data.db.DnaProfileLocalEntity
import app.omkar.lockedin.data.db.MistakeEventEntity
import app.omkar.lockedin.data.db.SessionEntity
import app.omkar.lockedin.data.db.SyllabusNodeEntity
import app.omkar.lockedin.data.db.SyllabusNodeRollup
import app.omkar.lockedin.nativeui.mistake.FailureMode
import app.omkar.lockedin.nativeui.mistake.FailureModeMask
import app.omkar.lockedin.nativeui.mistake.MistakeDnaEwma
import java.util.Calendar

/**
 * v3.6.0 G1: Immutable presentation snapshots for P1 Core Dashboards:
 * - X-Ray (Mistake DNA failure mode visualization)
 * - Trap Radar (distractor analysis)
 * - Syllabus Pulse (Living Syllabus heat map roll-ups via closure table joins)
 * - Focus Cadence (flow state metrics)
 */
@Immutable
data class XRayModeSlice(
    val mode: FailureMode,
    val ewmaScore: Float,
    val eventCount: Int,
    val cleanSolveStreak: Int,
    val isSilenced: Boolean
)

@Immutable
data class XRayDashboardState(
    val modes: List<XRayModeSlice> = emptyList(),
    val totalEvents: Int = 0,
    val dominantMode: FailureMode? = null,
    val isLoading: Boolean = false
)

@Immutable
data class TrapRadarEntry(
    val mode: FailureMode,
    val trapCount: Int,
    val missRate: Float,
    val angleFraction: Float
)

@Immutable
data class TrapRadarDashboardState(
    val entries: List<TrapRadarEntry> = emptyList(),
    val highRiskMode: FailureMode? = null,
    val totalTrapsEncountered: Int = 0,
    val isLoading: Boolean = false
)

@Immutable
data class SyllabusPulseNode(
    val nodeId: String,
    val title: String,
    val nodeType: String,
    val examWeightagePct: Float,
    val mappedGroupCount: Int,
    val avgConfidence: Float,
    val maxConfidence: Float,
    val pulseScore: Float
)

@Immutable
data class SyllabusPulseState(
    val nodes: List<SyllabusPulseNode> = emptyList(),
    val examCode: String = "JEE_MAIN",
    val totalMappedGroups: Int = 0,
    val isLoading: Boolean = false
)

@Immutable
data class FocusCadenceBucket(
    val hour: Int,
    val minutes: Int,
    val flowRatio: Float
)

@Immutable
data class FocusCadenceState(
    val buckets: List<FocusCadenceBucket> = emptyList(),
    val flowScore: Float = 0f,
    val deepBlockCount: Int = 0,
    val totalMinutes: Int = 0,
    val avgSessionMinutes: Float = 0f,
    val peakHour: Int? = null,
    val streakDays: Int = 0,
    val isLoading: Boolean = false
)

/**
 * Pure JVM-testable calculators feeding the 4 P1 Core Dashboards directly from existing
 * Mistake DNA, Living Syllabus closure-table roll-ups, and Focus session tables.
 */
object DashboardCalculators {
    const val DEEP_BLOCK_MIN_MINUTES = 25

    fun buildXRayState(
        events: List<MistakeEventEntity>,
        profiles: List<DnaProfileLocalEntity>,
        nowMs: Long
    ): XRayDashboardState {
        val profileByBit = profiles.associateBy { it.failureMode }
        val eventCounts = HashMap<Int, Int>()
        for (ev in events) {
            eventCounts[ev.failureMode] = (eventCounts[ev.failureMode] ?: 0) + 1
        }
        val slices = FailureMode.entries.map { mode ->
            val profile = profileByBit[mode.bit]
            val ewma = if (events.any { it.failureMode == mode.bit }) {
                MistakeDnaEwma.deriveProfileFromEventLog(events, mode.bit, nowMs).ewmaScore
            } else if (profile != null) {
                MistakeDnaEwma.projectedScore(profile.ewmaScore, profile.lastUpdatedMs, nowMs)
            } else {
                0f
            }
            val streak = profile?.cleanSolveStreak ?: 0
            XRayModeSlice(
                mode = mode,
                ewmaScore = ewma.coerceIn(0f, 1f),
                eventCount = eventCounts[mode.bit] ?: 0,
                cleanSolveStreak = streak,
                isSilenced = streak >= MistakeDnaEwma.AUTO_SILENCE_CLEAN_STREAK
            )
        }.sortedByDescending { it.ewmaScore }

        val dominant = slices.firstOrNull { it.ewmaScore > 0f && !it.isSilenced }?.mode
        return XRayDashboardState(
            modes = slices,
            totalEvents = events.size,
            dominantMode = dominant,
            isLoading = false
        )
    }

    fun buildTrapRadarState(
        events: List<MistakeEventEntity>,
        profiles: List<DnaProfileLocalEntity>,
        nowMs: Long
    ): TrapRadarDashboardState {
        val counts = IntArray(FailureMode.entries.size)
        val profileByBit = profiles.associateBy { it.failureMode }
        var totalHits = 0
        for (ev in events) {
            val activeModes = FailureModeMask.activeModes(ev.failureMask or (1 shl ev.failureMode))
            for (m in activeModes) {
                counts[m.ordinal]++
                totalHits++
            }
        }
        val maxCount = counts.maxOrNull()?.coerceAtLeast(1) ?: 1
        val totalModes = FailureMode.entries.size.toFloat()
        val entries = FailureMode.entries.mapIndexed { idx, mode ->
            val trapCount = counts[idx]
            val profile = profileByBit[mode.bit]
            val decayedPressure = if (profile != null) {
                MistakeDnaEwma.projectedScore(profile.ewmaScore, profile.lastUpdatedMs, nowMs)
            } else {
                0f
            }
            val missRate = if (totalHits > 0) {
                ((trapCount.toFloat() / maxCount.toFloat()) * 0.65f + decayedPressure * 0.35f)
                    .coerceIn(0f, 1f)
            } else {
                decayedPressure.coerceIn(0f, 1f)
            }
            TrapRadarEntry(
                mode = mode,
                trapCount = trapCount,
                missRate = missRate,
                angleFraction = idx.toFloat() / totalModes
            )
        }
        val highRisk = entries.maxByOrNull { it.missRate }?.takeIf { it.missRate > 0f }?.mode
        return TrapRadarDashboardState(
            entries = entries,
            highRiskMode = highRisk,
            totalTrapsEncountered = totalHits,
            isLoading = false
        )
    }

    fun buildSyllabusPulseState(
        nodes: List<SyllabusNodeEntity>,
        rollups: List<SyllabusNodeRollup>,
        examCode: String = "JEE_MAIN"
    ): SyllabusPulseState {
        val rollupByNode = rollups.associateBy { it.nodeId }
        val activeNodes = nodes.filter { it.isActiveInExam }
        val mapped = activeNodes.map { node ->
            val r = rollupByNode[node.nodeId]
            val groups = r?.mappedGroupCount ?: 0
            val avgConf = (r?.avgConfidence ?: 0f).coerceIn(0f, 1f)
            val maxConf = (r?.maxConfidence ?: 0f).coerceIn(0f, 1f)
            val coverageBonus = (groups / 6f).coerceIn(0f, 1f)
            val weightBoost = (node.examWeightagePct / 20f).coerceIn(0.15f, 1f)
            val pulse = if (groups == 0) {
                0f
            } else {
                (avgConf * 0.55f + coverageBonus * 0.35f + weightBoost * 0.10f).coerceIn(0f, 1f)
            }
            SyllabusPulseNode(
                nodeId = node.nodeId,
                title = node.title,
                nodeType = node.nodeType,
                examWeightagePct = node.examWeightagePct,
                mappedGroupCount = groups,
                avgConfidence = avgConf,
                maxConfidence = maxConf,
                pulseScore = pulse
            )
        }.sortedWith(
            compareByDescending<SyllabusPulseNode> { it.examWeightagePct }
                .thenByDescending { it.pulseScore }
                .thenBy { it.title }
        )
        return SyllabusPulseState(
            nodes = mapped,
            examCode = examCode,
            totalMappedGroups = mapped.sumOf { it.mappedGroupCount },
            isLoading = false
        )
    }

    fun buildFocusCadenceState(
        sessions: List<SessionEntity>,
        streakDays: Int = 0
    ): FocusCadenceState {
        if (sessions.isEmpty()) {
            return FocusCadenceState(
                buckets = (0 until 24).map { FocusCadenceBucket(it, 0, 0f) },
                flowScore = 0f,
                deepBlockCount = 0,
                totalMinutes = 0,
                avgSessionMinutes = 0f,
                peakHour = null,
                streakDays = streakDays.coerceAtLeast(0),
                isLoading = false
            )
        }
        val hourMinutes = IntArray(24)
        val hourDeepMinutes = IntArray(24)
        val cal = Calendar.getInstance()
        var deepBlocks = 0
        var totalMinutes = 0

        for (s in sessions) {
            val mins = s.minutes.coerceAtLeast(0)
            totalMinutes += mins
            cal.timeInMillis = s.timestampMs
            val hour = cal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
            hourMinutes[hour] += mins
            if (mins >= DEEP_BLOCK_MIN_MINUTES) {
                deepBlocks++
                hourDeepMinutes[hour] += mins
            }
        }
        val buckets = (0 until 24).map { h ->
            val m = hourMinutes[h]
            val flowRatio = if (m > 0) (hourDeepMinutes[h].toFloat() / m.toFloat()).coerceIn(0f, 1f) else 0f
            FocusCadenceBucket(hour = h, minutes = m, flowRatio = flowRatio)
        }
        val peakHour = buckets.maxByOrNull { it.minutes }?.takeIf { it.minutes > 0 }?.hour
        val avgMins = totalMinutes.toFloat() / sessions.size.toFloat()
        val deepRatio = deepBlocks.toFloat() / sessions.size.toFloat()
        val volumeFactor = (totalMinutes / 300f).coerceIn(0f, 1f)
        val streakFactor = (streakDays.coerceAtLeast(0) / 14f).coerceIn(0f, 1f)
        val flowScore = ((deepRatio * 50f) + (volumeFactor * 35f) + (streakFactor * 15f))
            .coerceIn(0f, 100f)

        return FocusCadenceState(
            buckets = buckets,
            flowScore = flowScore,
            deepBlockCount = deepBlocks,
            totalMinutes = totalMinutes,
            avgSessionMinutes = avgMins,
            peakHour = peakHour,
            streakDays = streakDays.coerceAtLeast(0),
            isLoading = false
        )
    }
}
