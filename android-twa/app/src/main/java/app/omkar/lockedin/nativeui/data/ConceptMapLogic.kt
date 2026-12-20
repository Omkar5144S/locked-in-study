package app.omkar.lockedin.nativeui.data

import org.json.JSONObject

/**
 * Milestone F10: Concept Map Builder (BYOK AI + static Concept Graph fallback).
 */
object ConceptMapLogic {

    data class Node(val id: String, val label: String)
    data class Edge(val from: String, val to: String, val relationship: String = "relates to")

    data class ConceptMap(
        val title: String,
        val nodes: List<Node>,
        val edges: List<Edge>
    )

    fun prompt(topic: String): String =
        "Generate a concept map for $topic for JEE. Return JSON: " +
            "{\"title\": string, \"nodes\": [{\"id\": string, \"label\": string}], " +
            "\"edges\": [{\"from\": string, \"to\": string, \"relationship\": string}]}."

    fun parseAiResponse(raw: String, fallbackTitle: String): ConceptMap? {
        val clean = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = clean.indexOf('{')
        val end = clean.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return runCatching {
            val root = JSONObject(clean.substring(start, end + 1))
            val nodesArr = root.optJSONArray("nodes") ?: return null
            val edgesArr = root.optJSONArray("edges")
            val nodes = buildList {
                for (i in 0 until nodesArr.length()) {
                    val o = nodesArr.optJSONObject(i) ?: continue
                    val id = o.optString("id").trim()
                    val label = o.optString("label").trim()
                    if (id.isNotEmpty() && label.isNotEmpty()) add(Node(id, label))
                }
            }
            val edges = buildList {
                if (edgesArr != null) {
                    for (i in 0 until edgesArr.length()) {
                        val o = edgesArr.optJSONObject(i) ?: continue
                        val from = o.optString("from").trim()
                        val to = o.optString("to").trim()
                        if (from.isNotEmpty() && to.isNotEmpty()) {
                            add(Edge(from, to, o.optString("relationship", "relates to")))
                        }
                    }
                }
            }
            if (nodes.isEmpty()) null else ConceptMap(
                title = root.optString("title", fallbackTitle).ifBlank { fallbackTitle },
                nodes = nodes,
                edges = edges
            )
        }.getOrNull()
    }

    /** Offline fallback derived from Concept Graph (F3) prerequisite edges. */
    fun fallbackFromGraph(chapterId: String, graphEdges: List<ConceptGraphLogic.Edge>): ConceptMap {
        val prereqs = ConceptGraphLogic.prerequisitesOf(chapterId, graphEdges)
        val deps = ConceptGraphLogic.dependentsOf(chapterId, graphEdges)
        val nodes = (prereqs + chapterId + deps).distinct().map { Node(it, ConceptGraphLogic.prettyName(it)) }
        val edges = prereqs.map { Edge(it, chapterId, "prerequisite") } +
            deps.map { Edge(chapterId, it, "unlocks") }
        return ConceptMap(
            title = ConceptGraphLogic.prettyName(chapterId),
            nodes = nodes,
            edges = edges
        )
    }
}
