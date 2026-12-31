package app.omkar.lockedin.nativeui.syllabus

import android.content.Context
import app.omkar.lockedin.data.db.SyllabusClosureEntity
import app.omkar.lockedin.data.db.SyllabusNodeEntity
import app.omkar.lockedin.data.db.XrefSignalSource
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.ArrayDeque
import java.util.Locale

/**
 * Target syllabus node emitted by the Aho-Corasick automaton on a matched term or shape tag.
 */
data class PatternTarget(
    val nodeId: String,
    val pattern: String,
    val baseConfidence: Float,
    val isShapeTag: Boolean = false
)

/**
 * Single linear-time match returned by [AhoCorasickAutomaton.matchAll].
 */
data class AhoMatch(
    val target: PatternTarget,
    val startIndex: Int,
    val endIndex: Int
)

/**
 * Pure-Kotlin Aho-Corasick finite-state automaton for O(N + M) multi-pattern concept matching.
 *
 * - Normalizes whitespace and punctuation to single spaces so OCR artifacts match reliably.
 * - Enforces optional word boundaries to prevent substring false positives (e.g. `ion` in `motion`).
 */
class AhoCorasickAutomaton {
    private class TrieNode {
        val children = HashMap<Char, Int>()
        var fail: Int = 0
        var outputs: MutableList<PatternTarget>? = null
    }

    private val nodes = ArrayList<TrieNode>().apply { add(TrieNode()) }
    private var built: Boolean = false

    val stateCount: Int get() = nodes.size
    var patternCount: Int = 0
        private set

    fun addPattern(rawPattern: String, target: PatternTarget) {
        val normalized = normalizeText(rawPattern)
        if (normalized.isEmpty()) return
        check(!built) { "Cannot add patterns after build() has been called." }
        var state = 0
        for (ch in normalized) {
            val next = nodes[state].children[ch]
            if (next != null) {
                state = next
            } else {
                val created = nodes.size
                nodes.add(TrieNode())
                nodes[state].children[ch] = created
                state = created
            }
        }
        val outs = nodes[state].outputs ?: ArrayList<PatternTarget>(1).also { nodes[state].outputs = it }
        if (outs.none { it.nodeId == target.nodeId && it.isShapeTag == target.isShapeTag && it.pattern == normalized }) {
            outs.add(target.copy(pattern = normalized))
            patternCount++
        }
    }

    fun build(): AhoCorasickAutomaton {
        if (built) return this
        val queue = ArrayDeque<Int>()
        for ((_, child) in nodes[0].children) {
            nodes[child].fail = 0
            queue.add(child)
        }
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            for ((ch, next) in nodes[current].children) {
                var fallback = nodes[current].fail
                while (fallback != 0 && !nodes[fallback].children.containsKey(ch)) {
                    fallback = nodes[fallback].fail
                }
                val failState = nodes[fallback].children[ch] ?: 0
                nodes[next].fail = if (failState == next) 0 else failState
                val failOutputs = nodes[nodes[next].fail].outputs
                if (!failOutputs.isNullOrEmpty()) {
                    val out = nodes[next].outputs ?: ArrayList<PatternTarget>(failOutputs.size).also {
                        nodes[next].outputs = it
                    }
                    out.addAll(failOutputs)
                }
                queue.add(next)
            }
        }
        built = true
        return this
    }

    /**
     * Scans [rawText] in a single linear pass O(N + M) and emits all matching patterns.
     */
    fun matchAll(
        rawText: String,
        requireWordBoundary: Boolean = true
    ): List<AhoMatch> {
        if (!built) build()
        val text = normalizeText(rawText)
        if (text.isEmpty()) return emptyList()

        val matches = ArrayList<AhoMatch>()
        var state = 0
        for (i in text.indices) {
            val ch = text[i]
            while (state != 0 && !nodes[state].children.containsKey(ch)) {
                state = nodes[state].fail
            }
            state = nodes[state].children[ch] ?: 0
            val outs = nodes[state].outputs ?: continue
            for (target in outs) {
                val start = i - target.pattern.length + 1
                if (start < 0) continue
                if (requireWordBoundary && !hasWordBoundaries(text, start, i)) continue
                matches.add(AhoMatch(target = target, startIndex = start, endIndex = i))
            }
        }
        return matches
    }

    private fun hasWordBoundaries(text: String, start: Int, end: Int): Boolean {
        val leftOk = start == 0 || text[start - 1] == ' '
        val rightOk = end == text.lastIndex || text[end + 1] == ' '
        return leftOk && rightOk
    }

    companion object {
        /**
         * Lowercases and collapses punctuation/whitespace into single spaces.
         */
        fun normalizeText(input: String): String {
            if (input.isEmpty()) return ""
            val sb = StringBuilder(input.length)
            var lastWasSpace = true
            for (raw in input) {
                val ch = raw.lowercaseChar()
                if (ch.isLetterOrDigit() || ch == '_' || ch == '-') {
                    if (ch == '-') {
                        if (!lastWasSpace) {
                            sb.append(' ')
                            lastWasSpace = true
                        }
                    } else {
                        sb.append(ch)
                        lastWasSpace = false
                    }
                } else if (!lastWasSpace) {
                    sb.append(' ')
                    lastWasSpace = true
                }
            }
            if (sb.isNotEmpty() && sb[sb.length - 1] == ' ') {
                sb.deleteCharAt(sb.length - 1)
            }
            return sb.toString()
        }
    }
}

/**
 * Rich node definition loaded from `assets/syllabus-tree.json` (data/syllabus-tree.json).
 */
data class SyllabusTreeNode(
    val entity: SyllabusNodeEntity,
    val keywords: List<String>,
    val shapeTags: List<String>
)

/**
 * Loaded syllabus tree plus precomputed Closure Table rows.
 */
data class LoadedSyllabusTree(
    val syllabusVersion: String,
    val nodes: List<SyllabusTreeNode>,
    val closures: List<SyllabusClosureEntity>
) {
    val nodeEntities: List<SyllabusNodeEntity> get() = nodes.map { it.entity }
}

/**
 * Concept match produced by Tier 3 matching for a `StrokeGroup`.
 */
data class ConceptMatch(
    val nodeId: String,
    val confidence: Float,
    val signalSource: String,
    val matchedTerm: String,
    val sourceTier: Int
)

/**
 * Tier 3 concept matcher backed by a compiled [AhoCorasickAutomaton] for recognized text
 * and an O(1) lookup table for Tier 1 `$Q` shape tags.
 */
class AhoCorasickConceptMatcher(
    val tree: LoadedSyllabusTree,
    val automaton: AhoCorasickAutomaton,
    private val shapeTagIndex: Map<String, List<PatternTarget>>
) {
    /**
     * Matches Tier 2 [recognizedText] tokens and optional Tier 1 [detectedShapeTag] against
     * the official JEE/NEET syllabus tree. Keeps the highest-confidence match per `nodeId`.
     */
    fun match(
        recognizedText: String?,
        detectedShapeTag: String?,
        maxResults: Int = 8
    ): List<ConceptMatch> {
        val bestByNode = LinkedHashMap<String, ConceptMatch>()

        if (!recognizedText.isNullOrBlank()) {
            val hits = automaton.matchAll(recognizedText, requireWordBoundary = true)
            for (hit in hits) {
                val confidence = computeTextConfidence(hit.target)
                val candidate = ConceptMatch(
                    nodeId = hit.target.nodeId,
                    confidence = confidence,
                    signalSource = XrefSignalSource.AHO_EXACT,
                    matchedTerm = hit.target.pattern,
                    sourceTier = 3
                )
                val prev = bestByNode[candidate.nodeId]
                if (prev == null || candidate.confidence > prev.confidence) {
                    bestByNode[candidate.nodeId] = candidate
                }
            }
        }

        if (!detectedShapeTag.isNullOrBlank()) {
            val key = detectedShapeTag.trim().uppercase(Locale.ROOT)
            val targets = shapeTagIndex[key].orEmpty()
            for (target in targets) {
                val prev = bestByNode[target.nodeId]
                val boosted = if (prev != null && prev.signalSource == XrefSignalSource.AHO_EXACT) {
                    prev.copy(confidence = (prev.confidence + 0.08f).coerceAtMost(0.99f))
                } else {
                    ConceptMatch(
                        nodeId = target.nodeId,
                        confidence = target.baseConfidence,
                        signalSource = XrefSignalSource.QDOLLAR_SHAPE,
                        matchedTerm = key,
                        sourceTier = 1
                    )
                }
                if (prev == null || boosted.confidence > prev.confidence) {
                    bestByNode[target.nodeId] = boosted
                }
            }
        }

        return bestByNode.values
            .sortedByDescending { it.confidence }
            .take(maxResults)
    }

    private fun computeTextConfidence(target: PatternTarget): Float {
        val lenBonus = when {
            target.pattern.length >= 16 -> 0.06f
            target.pattern.length >= 10 -> 0.03f
            else -> 0f
        }
        return (target.baseConfidence + lenBonus).coerceIn(0.50f, 0.96f)
    }
}

/**
 * Loads `data/syllabus-tree.json` from Android assets (or a JVM file/stream in tests),
 * constructs the transitive Closure Table, and lazily caches the compiled [AhoCorasickConceptMatcher].
 */
object SyllabusTreeLoader {
    const val ASSET_PATH = "syllabus-tree.json"

    @Volatile
    private var cachedMatcher: AhoCorasickConceptMatcher? = null
    private val cacheLock = Any()

    fun getOrLoadMatcher(context: Context): AhoCorasickConceptMatcher? {
        cachedMatcher?.let { return it }
        synchronized(cacheLock) {
            cachedMatcher?.let { return it }
            val loaded = runCatching {
                context.assets.open(ASSET_PATH).use { stream -> loadFromStream(stream) }
            }.getOrNull() ?: return null
            val matcher = buildMatcher(loaded)
            cachedMatcher = matcher
            return matcher
        }
    }

    fun loadFromFile(file: File): LoadedSyllabusTree =
        file.inputStream().use { loadFromStream(it) }

    fun loadFromStream(stream: InputStream): LoadedSyllabusTree =
        parseJson(stream.bufferedReader(Charsets.UTF_8).readText())

    fun parseJson(jsonText: String): LoadedSyllabusTree {
        val root = JSONObject(jsonText)
        val syllabusVersion = root.optString("syllabusVersion", "2026.1")
        val exams = root.getJSONArray("exams")
        val parsedNodes = ArrayList<SyllabusTreeNode>(512)

        for (e in 0 until exams.length()) {
            val examObj = exams.getJSONObject(e)
            val examCode = examObj.getString("examCode")
            val examVersion = examObj.optString("syllabusVersion", syllabusVersion)
            val nodesArr = examObj.getJSONArray("nodes")
            for (i in 0 until nodesArr.length()) {
                val n = nodesArr.getJSONObject(i)
                val entity = SyllabusNodeEntity(
                    nodeId = n.getString("nodeId"),
                    parentId = if (n.isNull("parentId")) null else n.optString("parentId").takeIf { it.isNotBlank() },
                    examCode = n.optString("examCode", examCode),
                    syllabusVersion = n.optString("syllabusVersion", examVersion),
                    nodeType = n.getString("nodeType"),
                    title = n.getString("title"),
                    examWeightagePct = n.optDouble("examWeightagePct", 0.0).toFloat(),
                    isActiveInExam = n.optBoolean("isActiveInExam", true)
                )
                val keywordsArr = n.optJSONArray("keywords")
                val keywords = ArrayList<String>((keywordsArr?.length() ?: 0) + 1)
                if (keywordsArr != null) {
                    for (k in 0 until keywordsArr.length()) {
                        val kw = keywordsArr.optString(k).trim()
                        if (kw.isNotEmpty()) keywords.add(kw)
                    }
                }
                val shapeArr = n.optJSONArray("shapeTags")
                val shapeTags = ArrayList<String>(shapeArr?.length() ?: 0)
                if (shapeArr != null) {
                    for (s in 0 until shapeArr.length()) {
                        val tag = shapeArr.optString(s).trim().uppercase(Locale.ROOT)
                        if (tag.isNotEmpty()) shapeTags.add(tag)
                    }
                }
                parsedNodes.add(SyllabusTreeNode(entity = entity, keywords = keywords, shapeTags = shapeTags))
            }
        }

        val closures = buildClosureTable(parsedNodes.map { it.entity })
        return LoadedSyllabusTree(
            syllabusVersion = syllabusVersion,
            nodes = parsedNodes,
            closures = closures
        )
    }

    /**
     * Converts bundled legacy `assets/syllabus/jee_main.json` (or `neet.json`) format
     * (`examId`, `subjects[].chapters[]`) into Living Syllabus [LoadedSyllabusTree] rows
     * with full transitive closure entries so `syllabus_nodes` + `syllabus_closure` stay in sync.
     */
    fun buildFromLegacySyllabusJson(
        jsonText: String,
        syllabusVersion: String = "2026.1"
    ): LoadedSyllabusTree {
        val root = JSONObject(jsonText)
        val rawExamId = root.optString("examId", "jee_main").trim()
        val examCode = rawExamId.uppercase(Locale.ROOT)
        val displayName = root.optString("displayName", examCode)
        val examNodeId = "${examCode.lowercase(Locale.ROOT)}::exam"
        val parsedNodes = ArrayList<SyllabusTreeNode>(128)
        parsedNodes.add(
            SyllabusTreeNode(
                entity = SyllabusNodeEntity(
                    nodeId = examNodeId,
                    parentId = null,
                    examCode = examCode,
                    syllabusVersion = syllabusVersion,
                    nodeType = "EXAM",
                    title = displayName,
                    examWeightagePct = 100f,
                    isActiveInExam = true
                ),
                keywords = emptyList(),
                shapeTags = emptyList()
            )
        )
        val subjects = root.optJSONArray("subjects")
        if (subjects != null) {
            for (si in 0 until subjects.length()) {
                val s = subjects.getJSONObject(si)
                val sid = s.getString("id")
                val sName = s.getString("name")
                val subjectNodeId = "${examCode.lowercase(Locale.ROOT)}::subj::$sid"
                parsedNodes.add(
                    SyllabusTreeNode(
                        entity = SyllabusNodeEntity(
                            nodeId = subjectNodeId,
                            parentId = examNodeId,
                            examCode = examCode,
                            syllabusVersion = syllabusVersion,
                            nodeType = "SUBJECT",
                            title = sName,
                            examWeightagePct = 33.3f,
                            isActiveInExam = true
                        ),
                        keywords = listOf(sName),
                        shapeTags = emptyList()
                    )
                )
                val chapters = s.optJSONArray("chapters") ?: continue
                for (ci in 0 until chapters.length()) {
                    val c = chapters.getJSONObject(ci)
                    val cid = c.getString("id")
                    val cName = c.getString("name")
                    val weight = c.optDouble("weight", 0.0).toFloat()
                    val keywords = ArrayList<String>()
                    val topicsArr = c.optJSONArray("topics")
                    if (topicsArr != null) {
                        for (ti in 0 until topicsArr.length()) {
                            val kw = topicsArr.optString(ti).trim()
                            if (kw.isNotEmpty()) keywords.add(kw)
                        }
                    }
                    val aliasesArr = c.optJSONArray("aliases")
                    if (aliasesArr != null) {
                        for (ai in 0 until aliasesArr.length()) {
                            val kw = aliasesArr.optString(ai).trim()
                            if (kw.isNotEmpty()) keywords.add(kw)
                        }
                    }
                    parsedNodes.add(
                        SyllabusTreeNode(
                            entity = SyllabusNodeEntity(
                                nodeId = cid,
                                parentId = subjectNodeId,
                                examCode = examCode,
                                syllabusVersion = syllabusVersion,
                                nodeType = "CHAPTER",
                                title = cName,
                                examWeightagePct = weight,
                                isActiveInExam = true
                            ),
                            keywords = keywords,
                            shapeTags = emptyList()
                        )
                    )
                }
            }
        }
        val closures = buildClosureTable(parsedNodes.map { it.entity })
        return LoadedSyllabusTree(
            syllabusVersion = syllabusVersion,
            nodes = parsedNodes,
            closures = closures
        )
    }

    /**
     * Builds the complete transitive Closure Table for an adjacency list of [SyllabusNodeEntity].
     * Includes self-links `(nodeId, nodeId, depth = 0)` and all ancestor pairs up to the root.
     */
    fun buildClosureTable(nodes: List<SyllabusNodeEntity>): List<SyllabusClosureEntity> {
        val parentById = HashMap<String, String?>(nodes.size * 2)
        for (n in nodes) parentById[n.nodeId] = n.parentId

        val closures = ArrayList<SyllabusClosureEntity>(nodes.size * 4)
        for (n in nodes) {
            closures.add(SyllabusClosureEntity(ancestorId = n.nodeId, descendantId = n.nodeId, depth = 0))
            var depth = 1
            var currentParent = n.parentId
            val visited = HashSet<String>()
            visited.add(n.nodeId)
            while (currentParent != null && visited.add(currentParent)) {
                closures.add(SyllabusClosureEntity(ancestorId = currentParent, descendantId = n.nodeId, depth = depth))
                currentParent = parentById[currentParent]
                depth++
            }
        }
        return closures
    }

    fun buildMatcher(tree: LoadedSyllabusTree): AhoCorasickConceptMatcher {
        val automaton = AhoCorasickAutomaton()
        val shapeIndex = HashMap<String, MutableList<PatternTarget>>()

        for (node in tree.nodes) {
            val e = node.entity
            if (!e.isActiveInExam) continue
            // Skip EXAM/SUBJECT root labels from noisy text matching to focus on chapters/subtopics.
            val baseTextConf = when (e.nodeType) {
                "SUBTOPIC" -> 0.88f
                "CHAPTER" -> 0.82f
                "UNIT" -> 0.72f
                else -> 0.55f
            }
            if (e.nodeType != "EXAM" && e.nodeType != "SUBJECT") {
                automaton.addPattern(
                    rawPattern = e.title,
                    target = PatternTarget(nodeId = e.nodeId, pattern = e.title, baseConfidence = baseTextConf)
                )
                for (kw in node.keywords) {
                    if (kw.length < 3) continue
                    automaton.addPattern(
                        rawPattern = kw,
                        target = PatternTarget(nodeId = e.nodeId, pattern = kw, baseConfidence = baseTextConf)
                    )
                }
            }
            for (tag in node.shapeTags) {
                val list = shapeIndex.getOrPut(tag) { ArrayList() }
                val shapeConf = (0.58f + (e.examWeightagePct / 100f).coerceIn(0f, 0.20f)).coerceAtMost(0.78f)
                list.add(PatternTarget(nodeId = e.nodeId, pattern = tag, baseConfidence = shapeConf, isShapeTag = true))
            }
        }
        automaton.build()
        return AhoCorasickConceptMatcher(
            tree = tree,
            automaton = automaton,
            shapeTagIndex = shapeIndex
        )
    }

    internal fun clearCacheForTests() {
        cachedMatcher = null
    }
}
