package app.omkar.lockedin.nativeui.spatial

import androidx.annotation.Keep
import app.omkar.lockedin.data.db.MistakeDnaDao
import app.omkar.lockedin.data.db.SyllabusNodeDao
import app.omkar.lockedin.data.db.SyllabusNodeEntity
import app.omkar.lockedin.nativeui.data.ConstellationGraph
import app.omkar.lockedin.nativeui.data.FlaggedMistakeEntry
import app.omkar.lockedin.nativeui.mistake.FailureMode
import app.omkar.lockedin.nativeui.mistake.MistakeDnaEwma
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * v3.6.4 G1: Node kind in the Constellation 2D Spatial Memory knowledge graph.
 */
@Keep
enum class Constellation2dNodeKind {
    SYLLABUS_ROOT,
    SYLLABUS_CHAPTER,
    NOTE,
    MISTAKE_CONCEPT
}

/**
 * v3.6.4 G1: Edge kind connecting nodes in the Constellation 2D graph.
 */
@Keep
enum class Constellation2dEdgeKind {
    CLOSURE,
    MISTAKE_DNA,
    NOTE_LINK
}

@Keep
data class ClosureLink(
    val ancestorId: String,
    val descendantId: String,
    val depth: Int
)

@Keep
data class MistakeDnaLink(
    val conceptId: String,
    val label: String,
    val failureMode: Int,
    val riskScore: Float,
    val relatedChapterId: String? = null
)

@Keep
data class NoteLinkNode(
    val noteId: String,
    val title: String,
    val folderName: String,
    val linkedConceptIds: List<String> = emptyList(),
    val updatedAtMs: Long = 0L
)

@Keep
data class Constellation2dNode(
    val id: String,
    val label: String,
    val kind: Constellation2dNodeKind,
    val x: Float,
    val y: Float,
    val weight: Float = 1f,
    val riskScore: Float = 0f,
    val subtitle: String = ""
)

@Keep
data class Constellation2dEdge(
    val fromId: String,
    val toId: String,
    val kind: Constellation2dEdgeKind,
    val strength: Float = 1f,
    val depth: Int = 1
)

@Keep
data class Constellation2dGraph(
    val nodes: List<Constellation2dNode>,
    val edges: List<Constellation2dEdge>
) {
    val nodeById: Map<String, Constellation2dNode>
        get() = nodes.associateBy { it.id }

    /** Total CHAPTER nodes present (never filtered by study history). */
    val chapterCount: Int
        get() = nodes.count { it.kind == Constellation2dNodeKind.SYLLABUS_CHAPTER }

    /** Total Mistake DNA concept nodes present. */
    val mistakeNodeCount: Int
        get() = nodes.count { it.kind == Constellation2dNodeKind.MISTAKE_CONCEPT }

    /** v3.6.9 G4: Count of deep Room closure ancestry edges (`depth > 1`). */
    val deepClosureEdgeCount: Int
        get() = edges.count { it.kind == Constellation2dEdgeKind.CLOSURE && it.depth > 1 }

    companion object {
        val EMPTY = Constellation2dGraph(emptyList(), emptyList())
    }
}

/**
 * v3.6.7 G1: Full-syllabus loader for Constellation 2D.
 * Always queries ALL `syllabus_nodes` + `syllabus_closure` rows and `mistake_events` +
 * `dna_profile_local` from Room, then overlays PYQ/study history and Note links on top.
 * Never filters out nodes without study history.
 */
object Constellation2dLoader {
    suspend fun load(
        syllabusNodeDao: SyllabusNodeDao?,
        mistakeDnaDao: MistakeDnaDao?,
        constellationGraph: ConstellationGraph? = null,
        notes: List<NoteLinkNode> = emptyList(),
        flaggedMistakes: List<FlaggedMistakeEntry> = emptyList(),
        nowMs: Long = System.currentTimeMillis(),
        includeSubtopics: Boolean = false
    ): Constellation2dGraph {
        val allSyllabusNodes = runCatching { syllabusNodeDao?.getAllNodes().orEmpty() }
            .getOrDefault(emptyList())
        val visibleSyllabusNodes = if (includeSubtopics) {
            allSyllabusNodes
        } else {
            allSyllabusNodes.filter { !it.nodeType.equals("SUBTOPIC", ignoreCase = true) }
        }
        val closureLinks = runCatching {
            syllabusNodeDao?.getAllClosures().orEmpty().map { c ->
                ClosureLink(
                    ancestorId = c.ancestorId,
                    descendantId = c.descendantId,
                    depth = c.depth
                )
            }
        }.getOrDefault(emptyList())

        val mistakeLinks = runCatching {
            val events = mistakeDnaDao?.getAllEventsChronological().orEmpty()
            val profilesByBit = mistakeDnaDao?.getAllProfiles().orEmpty().associateBy { it.failureMode }
            if (events.isEmpty()) {
                emptyList()
            } else {
                events.groupBy { it.conceptId.ifBlank { "mode_${it.failureMode}" } to it.failureMode }
                    .map { (key, groupEvents) ->
                        val (conceptId, modeBit) = key
                        val mode = FailureMode.entries.firstOrNull { it.bit == modeBit }
                        val profile = profilesByBit[modeBit]
                        val risk = if (profile != null) {
                            MistakeDnaEwma.projectedScore(profile.ewmaScore, profile.lastUpdatedMs, nowMs)
                        } else {
                            MistakeDnaEwma.deriveProfileFromEventLog(groupEvents, modeBit, nowMs).ewmaScore
                        }.coerceIn(0.25f, 1f)
                        val modeLabel = mode?.wireName?.replace('_', ' ') ?: "Failure #$modeBit"
                        MistakeDnaLink(
                            conceptId = "${conceptId}::$modeBit",
                            label = "$conceptId ($modeLabel)",
                            failureMode = modeBit,
                            riskScore = risk,
                            relatedChapterId = conceptId
                        )
                    }
            }
        }.getOrDefault(emptyList())

        return Constellation2dEngine.buildGraph(
            constellationGraph = constellationGraph,
            syllabusNodes = visibleSyllabusNodes,
            closureLinks = closureLinks,
            mistakeLinks = mistakeLinks,
            notes = notes,
            flaggedMistakes = flaggedMistakes
        )
    }
}

/**
 * v3.6.4 G1: Pure-Kotlin deterministic Constellation 2D graph builder and layout engine.
 * Combines Living Syllabus closure table links, Mistake DNA links, and Notebook nodes
 * using bounded radial placement + deterministic repulsion relaxation so coordinates
 * always stay within `[0.06f, 0.94f]` with zero randomness or main-thread allocation churn.
 */
@Keep
object Constellation2dEngine {

    const val MIN_COORD: Float = 0.06f
    const val MAX_COORD: Float = 0.94f

    fun buildGraph(
        constellationGraph: ConstellationGraph? = null,
        syllabusNodes: List<SyllabusNodeEntity> = emptyList(),
        closureLinks: List<ClosureLink> = emptyList(),
        mistakeLinks: List<MistakeDnaLink> = emptyList(),
        notes: List<NoteLinkNode> = emptyList(),
        flaggedMistakes: List<FlaggedMistakeEntry> = emptyList(),
        relaxationIterations: Int = 8
    ): Constellation2dGraph {
        val rawNodes = LinkedHashMap<String, Constellation2dNode>()
        val rawEdges = ArrayList<Constellation2dEdge>()
        val seenEdges = HashSet<String>()
        val syllabusNodeIdByNormalizedTitle = HashMap<String, String>()

        fun normalizeKey(value: String): String =
            value.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), " ").trim()

        fun addEdge(from: String, to: String, kind: Constellation2dEdgeKind, strength: Float, depth: Int = 1) {
            if (from == to || from !in rawNodes || to !in rawNodes) return
            val depthBucket = if (kind == Constellation2dEdgeKind.CLOSURE && depth > 1) ":deep" else ""
            val key = if (from < to) "$from->$to:${kind.name}$depthBucket" else "$to->$from:${kind.name}$depthBucket"
            if (seenEdges.add(key)) {
                rawEdges.add(Constellation2dEdge(from, to, kind, strength.coerceIn(0.1f, 1f), depth = depth.coerceAtLeast(1)))
            }
        }

        // 0. Seed ALL Living Syllabus nodes first (never filtered by study history).
        val titleByNodeId = syllabusNodes.associate { it.nodeId to it.title }
        for (sn in syllabusNodes) {
            val isRoot = sn.nodeType.equals("EXAM", ignoreCase = true) ||
                sn.nodeType.equals("SUBJECT", ignoreCase = true)
            val isSubtopic = sn.nodeType.equals("SUBTOPIC", ignoreCase = true)
            val kind = if (isRoot) Constellation2dNodeKind.SYLLABUS_ROOT else Constellation2dNodeKind.SYLLABUS_CHAPTER
            val weight = when {
                sn.nodeType.equals("EXAM", ignoreCase = true) -> 1.5f
                sn.nodeType.equals("SUBJECT", ignoreCase = true) -> 1.35f
                isSubtopic -> 0.78f
                else -> 0.95f + (sn.examWeightagePct.coerceIn(0f, 10f) / 40f)
            }
            val parentTitle = sn.parentId?.let { titleByNodeId[it] }
            val subtitle = buildString {
                if (!parentTitle.isNullOrBlank()) append(parentTitle).append(" · ")
                append(if (isRoot) sn.nodeType else "Unstudied")
            }
            rawNodes[sn.nodeId] = Constellation2dNode(
                id = sn.nodeId,
                label = sn.title.ifBlank { sn.nodeId },
                kind = kind,
                x = 0.5f,
                y = 0.5f,
                weight = weight,
                riskScore = 0f,
                subtitle = subtitle
            )
            val normTitle = normalizeKey(sn.title)
            if (normTitle.isNotEmpty() && !isRoot) {
                syllabusNodeIdByNormalizedTitle.putIfAbsent(normTitle, sn.nodeId)
            }
            if (isRoot && normTitle.isNotEmpty()) {
                syllabusNodeIdByNormalizedTitle.putIfAbsent("root::$normTitle", sn.nodeId)
            }
        }
        // Connect direct parent-child edges declared on syllabus_nodes (closure links enrich ancestry).
        for (sn in syllabusNodes) {
            val pid = sn.parentId ?: continue
            if (pid in rawNodes && sn.nodeId in rawNodes) {
                addEdge(pid, sn.nodeId, Constellation2dEdgeKind.CLOSURE, 0.9f)
            }
        }

        // 1. Overlay Subject/Chapter mastery & stats from ConstellationGraph without dropping unstudied syllabus nodes.
        if (constellationGraph != null) {
            for (subj in constellationGraph.subjects) {
                val matchedRootId = syllabusNodeIdByNormalizedTitle["root::${normalizeKey(subj.subject)}"]
                val rootId = matchedRootId ?: "subj::${subj.subject}"
                if (matchedRootId != null) {
                    val existing = rawNodes[matchedRootId]
                    if (existing != null) {
                        rawNodes[matchedRootId] = existing.copy(
                            riskScore = (1f - subj.masteryScore).coerceIn(0f, 1f),
                            subtitle = "${(subj.masteryScore * 100).toInt()}% mastery"
                        )
                    }
                } else {
                    rawNodes[rootId] = Constellation2dNode(
                        id = rootId,
                        label = subj.subject,
                        kind = Constellation2dNodeKind.SYLLABUS_ROOT,
                        x = subj.x.coerceIn(MIN_COORD, MAX_COORD),
                        y = subj.y.coerceIn(MIN_COORD, MAX_COORD),
                        weight = 1.4f,
                        riskScore = (1f - subj.masteryScore).coerceIn(0f, 1f),
                        subtitle = "${(subj.masteryScore * 100).toInt()}% mastery"
                    )
                }
                for (chap in subj.chapters) {
                    val matchedChapId = syllabusNodeIdByNormalizedTitle[normalizeKey(chap.chapter)]
                    if (matchedChapId != null) {
                        val existing = rawNodes[matchedChapId]
                        if (existing != null) {
                            rawNodes[matchedChapId] = existing.copy(
                                weight = maxOf(existing.weight, 1.0f + (chap.totalQuestions.coerceAtMost(20) / 40f)),
                                riskScore = (1f - chap.masteryScore).coerceIn(0f, 1f),
                                subtitle = "${chap.subject} · ${(chap.masteryScore * 100).toInt()}% (${chap.attempted} PYQ)"
                            )
                        }
                        addEdge(rootId, matchedChapId, Constellation2dEdgeKind.CLOSURE, 0.85f)
                    } else {
                        val chapId = "chap::${chap.id}"
                        rawNodes[chapId] = Constellation2dNode(
                            id = chapId,
                            label = chap.chapter,
                            kind = Constellation2dNodeKind.SYLLABUS_CHAPTER,
                            x = chap.x.coerceIn(MIN_COORD, MAX_COORD),
                            y = chap.y.coerceIn(MIN_COORD, MAX_COORD),
                            weight = 1.0f + (chap.totalQuestions.coerceAtMost(20) / 40f),
                            riskScore = (1f - chap.masteryScore).coerceIn(0f, 1f),
                            subtitle = "${chap.subject} · ${(chap.masteryScore * 100).toInt()}%"
                        )
                        addEdge(rootId, chapId, Constellation2dEdgeKind.CLOSURE, 0.85f)
                    }
                }
            }
        }

        // 2. Living Syllabus closure table links (depth 1 direct + depth > 1 weaker ancestry).
        for (link in closureLinks) {
            if (link.depth <= 0 || link.ancestorId == link.descendantId) continue
            if (link.ancestorId !in rawNodes) {
                rawNodes[link.ancestorId] = Constellation2dNode(
                    id = link.ancestorId,
                    label = link.ancestorId.substringAfterLast("::").substringAfterLast('/'),
                    kind = Constellation2dNodeKind.SYLLABUS_ROOT,
                    x = 0.5f,
                    y = 0.5f,
                    weight = 1.15f
                )
            }
            if (link.descendantId !in rawNodes) {
                rawNodes[link.descendantId] = Constellation2dNode(
                    id = link.descendantId,
                    label = link.descendantId.substringAfterLast("::").substringAfterLast('/'),
                    kind = Constellation2dNodeKind.SYLLABUS_CHAPTER,
                    x = 0.5f,
                    y = 0.5f,
                    weight = 0.9f
                )
            }
            val strength = (1f / link.depth.toFloat()).coerceIn(0.25f, 1f)
            addEdge(link.ancestorId, link.descendantId, Constellation2dEdgeKind.CLOSURE, strength, depth = link.depth)
        }

        // 3. Mistake DNA links (risk-weighted edges connecting failure concepts to chapters).
        for (m in mistakeLinks) {
            val id = "dna::${m.conceptId}"
            if (id !in rawNodes) {
                rawNodes[id] = Constellation2dNode(
                    id = id,
                    label = m.label.ifBlank { m.conceptId },
                    kind = Constellation2dNodeKind.MISTAKE_CONCEPT,
                    x = 0.5f,
                    y = 0.5f,
                    weight = 0.95f,
                    riskScore = m.riskScore.coerceIn(0f, 1f),
                    subtitle = "Mistake DNA · risk ${(m.riskScore.coerceIn(0f, 1f) * 100).toInt()}%"
                )
            }
            val targetId = m.relatedChapterId?.let { chap ->
                val chapNorm = normalizeKey(chap)
                rawNodes.keys.firstOrNull {
                    it == chap || it == "chap::$chap" || it.endsWith("::$chap", ignoreCase = true) ||
                        it.contains(chap, ignoreCase = true)
                } ?: syllabusNodeIdByNormalizedTitle[chapNorm]
            }
            if (targetId != null) {
                addEdge(id, targetId, Constellation2dEdgeKind.MISTAKE_DNA, m.riskScore.coerceIn(0.35f, 1f))
            }
        }

        // Convert unresolved flagged mistakes into DNA nodes when explicit MistakeDnaLink list is empty.
        if (mistakeLinks.isEmpty() && flaggedMistakes.isNotEmpty()) {
            val grouped = flaggedMistakes.filter { !it.isResolved }.groupBy {
                val subj = it.subject.trim().ifBlank { "General" }
                val stripped = it.note.trim().replace(Regex("^\\[[^\\]]+]\\s*"), "")
                val chap = stripped.substringBefore(':').trim().ifBlank { "General" }
                subj to chap
            }
            for ((pair, entries) in grouped) {
                val (subj, chap) = pair
                val dnaId = "dna::$subj::$chap"
                val risk = (entries.size * 0.25f).coerceIn(0.25f, 1f)
                rawNodes[dnaId] = Constellation2dNode(
                    id = dnaId,
                    label = chap,
                    kind = Constellation2dNodeKind.MISTAKE_CONCEPT,
                    x = 0.5f,
                    y = 0.5f,
                    weight = 0.85f + risk * 0.3f,
                    riskScore = risk,
                    subtitle = "${entries.size} unresolved in $subj"
                )
                val targetChap = rawNodes.keys.firstOrNull {
                    it.equals("chap::$subj::$chap", ignoreCase = true) ||
                        it.equals("subj::$subj", ignoreCase = true)
                }
                if (targetChap != null) {
                    addEdge(dnaId, targetChap, Constellation2dEdgeKind.MISTAKE_DNA, risk)
                }
            }
        }

        // 4. Note nodes linked by folder/subject or explicit concept IDs.
        for (note in notes) {
            val id = "note::${note.noteId}"
            if (id !in rawNodes) {
                rawNodes[id] = Constellation2dNode(
                    id = id,
                    label = note.title.ifBlank { "Untitled Note" },
                    kind = Constellation2dNodeKind.NOTE,
                    x = 0.5f,
                    y = 0.5f,
                    weight = 0.9f,
                    subtitle = note.folderName
                )
            }
            var linkedAny = false
            for (cid in note.linkedConceptIds) {
                val target = rawNodes.keys.firstOrNull {
                    it == cid || it == "chap::$cid" || it == "dna::$cid" || it.endsWith("::$cid", ignoreCase = true)
                }
                if (target != null) {
                    addEdge(id, target, Constellation2dEdgeKind.NOTE_LINK, 0.7f)
                    linkedAny = true
                }
            }
            if (!linkedAny) {
                val folderTarget = rawNodes.keys.firstOrNull {
                    it.equals("subj::${note.folderName}", ignoreCase = true)
                }
                if (folderTarget != null) {
                    addEdge(id, folderTarget, Constellation2dEdgeKind.NOTE_LINK, 0.55f)
                }
            }
        }

        if (rawNodes.isEmpty()) return Constellation2dGraph.EMPTY

        val laidOut = layoutGraph(rawNodes.values.toList(), rawEdges, relaxationIterations)
        return Constellation2dGraph(nodes = laidOut, edges = rawEdges)
    }

    /**
     * Deterministic radial-ring placement + bounded spring/repulsion relaxation.
     * Guarantees all coordinates lie within `[MIN_COORD, MAX_COORD]` with no NaN/Inf.
     */
    fun layoutGraph(
        nodes: List<Constellation2dNode>,
        edges: List<Constellation2dEdge>,
        relaxationIterations: Int = 8
    ): List<Constellation2dNode> {
        if (nodes.isEmpty()) return emptyList()
        if (nodes.size == 1) {
            return listOf(nodes[0].copy(x = 0.5f, y = 0.5f))
        }

        val sorted = nodes.sortedWith(compareBy({ it.kind.ordinal }, { it.id }))
        val n = sorted.size
        val xs = FloatArray(n)
        val ys = FloatArray(n)
        val indexById = HashMap<String, Int>(n)

        // Group into deterministic concentric rings by kind so graph is readable immediately.
        val roots = ArrayList<Int>()
        val chapters = ArrayList<Int>()
        val notes = ArrayList<Int>()
        val mistakes = ArrayList<Int>()
        for (i in sorted.indices) {
            indexById[sorted[i].id] = i
            when (sorted[i].kind) {
                Constellation2dNodeKind.SYLLABUS_ROOT -> roots.add(i)
                Constellation2dNodeKind.SYLLABUS_CHAPTER -> chapters.add(i)
                Constellation2dNodeKind.NOTE -> notes.add(i)
                Constellation2dNodeKind.MISTAKE_CONCEPT -> mistakes.add(i)
            }
        }

        fun placeRing(indices: List<Int>, radius: Float, angleOffset: Double) {
            if (indices.isEmpty()) return
            val count = indices.size
            for ((k, idx) in indices.withIndex()) {
                val angle = angleOffset + (2.0 * PI * k) / count
                val r = if (count == 1 && radius <= 0.16f) 0f else radius
                xs[idx] = (0.5f + r * cos(angle).toFloat()).coerceIn(MIN_COORD, MAX_COORD)
                ys[idx] = (0.5f + r * sin(angle).toFloat()).coerceIn(MIN_COORD, MAX_COORD)
            }
        }

        placeRing(roots, radius = 0.16f, angleOffset = -PI / 2.0)
        placeRing(chapters, radius = 0.30f, angleOffset = -PI / 3.0)
        placeRing(notes, radius = 0.40f, angleOffset = PI / 6.0)
        placeRing(mistakes, radius = 0.38f, angleOffset = PI / 2.0)

        // Bounded deterministic repulsion + edge attraction relaxation.
        val fx = FloatArray(n)
        val fy = FloatArray(n)
        val iterations = when {
            n > 400 -> relaxationIterations.coerceIn(0, 2)
            n > 180 -> relaxationIterations.coerceIn(0, 4)
            else -> relaxationIterations.coerceIn(0, 24)
        }
        val minSpacing = 0.095f
        val repulsionK = 0.0028f
        val attractionK = 0.04f

        repeat(iterations) {
            fx.fill(0f)
            fy.fill(0f)

            for (i in 0 until n) {
                for (j in i + 1 until n) {
                    val dx = xs[i] - xs[j]
                    val dy = ys[i] - ys[j]
                    val dist = hypot(dx, dy).coerceAtLeast(0.01f)
                    if (dist < minSpacing * 1.8f) {
                        val force = (repulsionK / (dist * dist)).coerceAtMost(0.06f)
                        val ux = dx / dist
                        val uy = dy / dist
                        fx[i] += ux * force
                        fy[i] += uy * force
                        fx[j] -= ux * force
                        fy[j] -= uy * force
                    }
                }
            }

            for (edge in edges) {
                val a = indexById[edge.fromId] ?: continue
                val b = indexById[edge.toId] ?: continue
                val dx = xs[b] - xs[a]
                val dy = ys[b] - ys[a]
                val dist = hypot(dx, dy).coerceAtLeast(0.001f)
                val targetDist = when (edge.kind) {
                    Constellation2dEdgeKind.CLOSURE -> 0.15f
                    Constellation2dEdgeKind.MISTAKE_DNA -> 0.18f
                    Constellation2dEdgeKind.NOTE_LINK -> 0.20f
                }
                val pull = (dist - targetDist) * attractionK * edge.strength
                val ux = dx / dist
                val uy = dy / dist
                fx[a] += ux * pull
                fy[a] += uy * pull
                fx[b] -= ux * pull
                fy[b] -= uy * pull
            }

            for (i in 0 until n) {
                xs[i] = (xs[i] + fx[i].coerceIn(-0.04f, 0.04f)).coerceIn(MIN_COORD, MAX_COORD)
                ys[i] = (ys[i] + fy[i].coerceIn(-0.04f, 0.04f)).coerceIn(MIN_COORD, MAX_COORD)
            }
        }

        return sorted.mapIndexed { i, node ->
            node.copy(x = xs[i], y = ys[i])
        }
    }

    /**
     * Hit-tests a screen tap against zoomed/panned normalized node coordinates.
     * Returns the closest node within [hitRadiusPx] or null if none match.
     */
    fun hitTestNode(
        nodes: List<Constellation2dNode>,
        tapX: Float,
        tapY: Float,
        viewportWidth: Float,
        viewportHeight: Float,
        zoomScale: Float,
        panX: Float,
        panY: Float,
        hitRadiusPx: Float = 52f
    ): Constellation2dNode? {
        if (nodes.isEmpty() || viewportWidth <= 0f || viewportHeight <= 0f) return null
        val safeZoom = zoomScale.coerceIn(0.5f, 6f)
        val cx = viewportWidth * 0.5f
        val cy = viewportHeight * 0.5f
        val localX = (tapX - cx - panX) / safeZoom + cx
        val localY = (tapY - cy - panY) / safeZoom + cy
        val maxDist = hitRadiusPx / safeZoom.coerceAtLeast(1f)

        var best: Constellation2dNode? = null
        var bestDist = Float.MAX_VALUE
        for (node in nodes) {
            val nx = node.x * viewportWidth
            val ny = node.y * viewportHeight
            val d = hypot(localX - nx, localY - ny)
            if (d <= maxDist && d < bestDist) {
                bestDist = d
                best = node
            }
        }
        return best
    }
}
