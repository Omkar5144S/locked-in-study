package app.omkar.lockedin.nativeui.ui.ai.companion

import kotlin.math.cos
import kotlin.math.sin

data class MindMapNode(
    val id: String,
    val label: String,
    val summary: String,
    val timestampSec: Int = 0,
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.5f
)

data class MindMapEdge(
    val fromId: String,
    val toId: String,
    val label: String = ""
)

data class MindMapGraph(
    val title: String,
    val subject: String,
    val nodes: List<MindMapNode>,
    val edges: List<MindMapEdge>,
    val source: String = "gemini"
)

object MindMapParser {
    /**
     * I-3: Parse dynamic Mind-Map JSON with strict validation using SimpleJsonParser first,
     * falling back to regex extraction so varied AI payloads still parse cleanly.
     */
    fun parseDynamicMindMapJson(
        rawJson: String,
        title: String,
        subject: String
    ): MindMapGraph? {
        val structured = parseWithSimpleJson(rawJson, title, subject)
        if (structured != null) return structured
        val cleaned = extractJsonObject(rawJson) ?: return null
        val nodesBlock = extractArrayBlock(cleaned, "nodes") ?: return null
        val nodeObjects = splitTopLevelObjects(nodesBlock)
        if (nodeObjects.isEmpty()) return null

        val parsedNodes = mutableListOf<MindMapNode>()
        val total = nodeObjects.size
        nodeObjects.forEachIndexed { i, obj ->
            val id = extractStringField(obj, "id")?.trim()?.ifBlank { "n${i + 1}" } ?: "n${i + 1}"
            val label = extractStringField(obj, "label")?.trim().orEmpty()
            if (label.isBlank()) return@forEachIndexed
            val summary = extractStringField(obj, "summary")?.trim()?.ifBlank { label } ?: label
            val ts = (extractNumberField(obj, "timestampSec") ?: extractNumberField(obj, "timestamp_sec"))
                ?.toInt()?.coerceAtLeast(0) ?: 0

            val angle = (2.0 * Math.PI * i) / total.coerceAtLeast(1)
            val defaultX = if (i == 0) 0.5f else (0.5f + 0.34f * cos(angle).toFloat())
            val defaultY = if (i == 0) 0.5f else (0.5f + 0.34f * sin(angle).toFloat())

            val rawX = extractNumberField(obj, "x")?.toFloat() ?: defaultX
            val rawY = extractNumberField(obj, "y")?.toFloat() ?: defaultY

            parsedNodes += MindMapNode(
                id = id,
                label = label,
                summary = summary,
                timestampSec = ts,
                xFraction = rawX.coerceIn(0.08f, 0.92f),
                yFraction = rawY.coerceIn(0.08f, 0.92f)
            )
        }
        if (parsedNodes.isEmpty()) return null

        val validIds = parsedNodes.map { it.id }.toSet()
        val edgesBlock = extractArrayBlock(cleaned, "edges")
        val parsedEdges = mutableListOf<MindMapEdge>()
        if (edgesBlock != null) {
            for (obj in splitTopLevelObjects(edgesBlock)) {
                val fromId = (extractStringField(obj, "fromId") ?: extractStringField(obj, "from"))?.trim().orEmpty()
                val toId = (extractStringField(obj, "toId") ?: extractStringField(obj, "to"))?.trim().orEmpty()
                if (fromId.isBlank() || toId.isBlank()) continue
                if (fromId !in validIds || toId !in validIds) continue
                val edgeLabel = extractStringField(obj, "label")?.trim().orEmpty()
                parsedEdges += MindMapEdge(fromId = fromId, toId = toId, label = edgeLabel)
            }
        }

        val parsedTitle = extractStringField(cleaned, "title")?.trim()?.ifBlank { title } ?: title
        val parsedSubject = extractStringField(cleaned, "subject")?.trim()?.ifBlank { subject } ?: subject

        return MindMapGraph(
            title = parsedTitle,
            subject = parsedSubject,
            nodes = parsedNodes,
            edges = parsedEdges,
            source = "gemini"
        )
    }

    private fun parseWithSimpleJson(rawJson: String, title: String, subject: String): MindMapGraph? {
        val root = SimpleJsonParser.parseObject(rawJson) ?: return null
        val rawNodes = SimpleJsonParser.asList(root["nodes"]) ?: return null
        if (rawNodes.isEmpty()) return null
        val parsedNodes = mutableListOf<MindMapNode>()
        val total = rawNodes.size.coerceAtLeast(1)
        rawNodes.take(24).forEachIndexed { i, item ->
            val obj = SimpleJsonParser.asObject(item) ?: return@forEachIndexed
            val id = SimpleJsonParser.asString(obj["id"]).trim().ifBlank { "n${i + 1}" }
            val label = SimpleJsonParser.asString(obj["label"]).trim()
                .ifBlank { SimpleJsonParser.asString(obj["title"]).trim() }
            if (label.isBlank()) return@forEachIndexed
            val summary = SimpleJsonParser.asString(obj["summary"]).trim().ifBlank { label }
            val ts = (SimpleJsonParser.asInt(obj["timestampSec"])
                ?: SimpleJsonParser.asInt(obj["timestamp_sec"])
                ?: 0).coerceAtLeast(0)
            val angle = (2.0 * Math.PI * i) / total
            val defaultX = if (i == 0) 0.5f else (0.5f + 0.34f * cos(angle).toFloat())
            val defaultY = if (i == 0) 0.5f else (0.5f + 0.34f * sin(angle).toFloat())
            val rawX = (obj["x"] as? Number)?.toFloat() ?: defaultX
            val rawY = (obj["y"] as? Number)?.toFloat() ?: defaultY
            parsedNodes += MindMapNode(
                id = id,
                label = label,
                summary = summary,
                timestampSec = ts,
                xFraction = rawX.coerceIn(0.08f, 0.92f),
                yFraction = rawY.coerceIn(0.08f, 0.92f)
            )
        }
        if (parsedNodes.isEmpty()) return null
        val validIds = parsedNodes.map { it.id }.toSet()
        val parsedEdges = mutableListOf<MindMapEdge>()
        SimpleJsonParser.asList(root["edges"])?.forEach { item ->
            val obj = SimpleJsonParser.asObject(item) ?: return@forEach
            val fromId = SimpleJsonParser.asString(obj["fromId"]).ifBlank { SimpleJsonParser.asString(obj["from"]) }.trim()
            val toId = SimpleJsonParser.asString(obj["toId"]).ifBlank { SimpleJsonParser.asString(obj["to"]) }.trim()
            if (fromId in validIds && toId in validIds) {
                parsedEdges += MindMapEdge(fromId, toId, SimpleJsonParser.asString(obj["label"]).trim())
            }
        }
        val parsedTitle = SimpleJsonParser.asString(root["title"]).trim().ifBlank { title }
        val parsedSubject = SimpleJsonParser.asString(root["subject"]).trim().ifBlank { subject }
        return MindMapGraph(parsedTitle, parsedSubject, parsedNodes, parsedEdges, source = "gemini")
    }

    /**
     * I-3: Plain outline fallback when AI mind-map JSON is malformed or unavailable.
     */
    fun fallbackOutline(rawText: String, title: String, subject: String): MindMapGraph {
        val bullets = rawText.lineSequence()
            .map { it.trim().removePrefix("-").removePrefix("*").removePrefix("•").trim() }
            .filter { it.length in 3..90 && !it.startsWith("{") && !it.startsWith("```") }
            .distinct()
            .take(7)
            .toList()
        val labels = if (bullets.isNotEmpty()) bullets else listOf(
            title.take(40).ifBlank { "Core Concept" },
            "Key Formulas",
            "Worked Examples",
            "Exam Traps",
            "Quick Recap"
        )
        val total = labels.size.coerceAtLeast(1)
        val nodes = labels.mapIndexed { i, label ->
            val angle = (2.0 * Math.PI * i) / total
            val x = if (i == 0) 0.5f else (0.5f + 0.34f * cos(angle).toFloat())
            val y = if (i == 0) 0.5f else (0.5f + 0.34f * sin(angle).toFloat())
            MindMapNode(
                id = "n${i + 1}",
                label = label.take(36),
                summary = label,
                timestampSec = 0,
                xFraction = x.coerceIn(0.08f, 0.92f),
                yFraction = y.coerceIn(0.08f, 0.92f)
            )
        }
        val edges = if (nodes.size > 1) {
            nodes.drop(1).map { MindMapEdge(fromId = nodes.first().id, toId = it.id, label = "relates") }
        } else emptyList()
        return MindMapGraph(title = title, subject = subject, nodes = nodes, edges = edges, source = "outline")
    }

    private fun extractJsonObject(raw: String): String? {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return trimmed.substring(start, end + 1)
    }

    private fun extractArrayBlock(json: String, key: String): String? {
        val keyRegex = Regex(""""$key"\s*:\s*\[""")
        val match = keyRegex.find(json) ?: return null
        val start = match.range.last // index of '['
        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until json.length) {
            val c = json[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (c == '\\' && inString) {
                escaped = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == '[') depth++
                else if (c == ']') {
                    depth--
                    if (depth == 0) return json.substring(start + 1, i)
                }
            }
        }
        return null
    }

    private fun splitTopLevelObjects(arrayBody: String): List<String> {
        val result = mutableListOf<String>()
        var depth = 0
        var start = -1
        var inString = false
        var escaped = false
        for (i in arrayBody.indices) {
            val c = arrayBody[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (c == '\\' && inString) {
                escaped = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == '{') {
                    if (depth == 0) start = i
                    depth++
                } else if (c == '}') {
                    depth--
                    if (depth == 0 && start >= 0) {
                        result += arrayBody.substring(start, i + 1)
                        start = -1
                    }
                }
            }
        }
        return result
    }

    private fun extractStringField(obj: String, key: String): String? {
        val regex = Regex(""""$key"\s*:\s*"((?:[^"\\]|\\.)*)"""")
        return regex.find(obj)?.groupValues?.get(1)
    }

    private fun extractNumberField(obj: String, key: String): Double? {
        val regex = Regex(""""$key"\s*:\s*(-?\d+(?:\.\d+)?)""")
        return regex.find(obj)?.groupValues?.get(1)?.toDoubleOrNull()
    }
}
