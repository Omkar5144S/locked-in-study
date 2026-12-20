package app.omkar.lockedin.nativeui.data

import android.content.Context
import org.json.JSONObject

/**
 * Milestone F3: Concept Graph — per-subject chapter prerequisite DAG.
 * No Room entity required: loads bundled JSON asset once per session and caches in memory.
 */
object ConceptGraphLogic {

    data class Edge(
        val source: String,
        val target: String,
        val type: String = "requires"
    )

    data class NodeStatus(
        val chapterId: String,
        val accuracy: Float?
    )

    data class ChapterGraphView(
        val chapterId: String,
        val prerequisites: List<NodeStatus>,
        val dependents: List<NodeStatus>,
        val missingPrerequisites: List<String>
    )

    @Volatile
    private var cachedEdges: List<Edge>? = null

    fun parseJson(json: String): List<Edge> {
        if (json.isBlank()) return emptyList()
        val root = JSONObject(json)
        val arr = root.optJSONArray("edges") ?: return emptyList()
        val out = ArrayList<Edge>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val src = obj.optString("source").trim()
            val dst = obj.optString("target").trim()
            if (src.isNotEmpty() && dst.isNotEmpty()) {
                out.add(Edge(src, dst, obj.optString("type", "requires")))
            }
        }
        return out
    }

    fun loadEdges(context: Context): List<Edge> {
        cachedEdges?.let { return it }
        val parsed = runCatching {
            context.assets.open("concept_graph/jee_main_prerequisites.json")
                .bufferedReader()
                .use { parseJson(it.readText()) }
        }.getOrDefault(emptyList())
        cachedEdges = parsed
        return parsed
    }

    fun prerequisitesOf(chapterId: String, edges: List<Edge>): List<String> =
        edges.filter { it.target == chapterId }.map { it.source }.distinct()

    fun dependentsOf(chapterId: String, edges: List<Edge>): List<String> =
        edges.filter { it.source == chapterId }.map { it.target }.distinct()

    fun buildView(
        chapterId: String,
        edges: List<Edge>,
        accuracyByChapter: Map<String, Float>,
        lowMasteryThreshold: Float = 0.4f
    ): ChapterGraphView {
        val prereqs = prerequisitesOf(chapterId, edges).map { NodeStatus(it, accuracyByChapter[it]) }
        val deps = dependentsOf(chapterId, edges).map { NodeStatus(it, accuracyByChapter[it]) }
        val gaps = prereqs.filter { (it.accuracy ?: 0f) < lowMasteryThreshold }.map { it.chapterId }
        return ChapterGraphView(
            chapterId = chapterId,
            prerequisites = prereqs,
            dependents = deps,
            missingPrerequisites = gaps
        )
    }

    fun formatGapMessage(missing: List<String>): String? {
        if (missing.isEmpty()) return null
        return "You haven't started prerequisites: ${missing.joinToString(", ") { prettyName(it) }}"
    }

    fun prettyName(chapterId: String): String =
        chapterId.split('_').filter { it.isNotBlank() }
            .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
}
