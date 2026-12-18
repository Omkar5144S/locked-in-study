package app.omkar.lockedin.nativeui.ui.ai.companion

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class RoadmapBlockType { VIDEO_CHUNK, ACTIVE_RECALL }

data class RoadmapBlock(
    val id: String,
    val type: RoadmapBlockType,
    val partNumber: Int,
    val title: String,
    val rangeLabel: String,
    val startSec: Int,
    val endSec: Int,
    val focusHint: String
)

data class StudyRoadmap(
    val videoId: String,
    val title: String,
    val subject: String,
    val durationSec: Int,
    val blocks: List<RoadmapBlock>,
    val source: String = "offline",
    val summary: String = ""
)

data class RoadmapProgressSummary(
    val doneCount: Int,
    val totalCount: Int,
    val percent: Int,
    val nextBlock: RoadmapBlock?
)

object VideoRoadmapPlanner {

    private fun phasesFor(subject: CompanionSubject): List<Triple<String, String, String>> = when (subject) {
        CompanionSubject.BIOLOGY -> listOf(
            Triple("NCERT Core Terms & Organelles", "Map definitions, structures & NCERT lines", "Summarize this biological mechanism in 1 line without looking."),
            Triple("Physiological Pathway & Steps", "Trace substrate -> intermediate -> output flow", "Which enzyme, gradient, or hormone drives this step?"),
            Triple("NCERT Diagrams & Exceptions", "Label diagrams, cofactors & bold NCERT facts", "Name 1 NCERT exception or regulatory site from this block."),
            Triple("NEET PYQ & Assertion-Reason", "Eliminate distractors & check NCERT wording", "Which NCERT fact directly resolves the assertion trap?")
        )
        CompanionSubject.ORGANIC_CHEMISTRY -> listOf(
            Triple("Reagents & Electronic Effects", "Track +M/-M, +I/-I & steric hindrance", "Which nucleophile or electrophile drives this reaction?"),
            Triple("Mechanism & Intermediates", "Follow arrow pushing & carbocation stability", "What intermediate forms and can it rearrange?"),
            Triple("Stereo & Regioselectivity", "Check R/S inversion, syn/anti & Markovnikov", "How does stereochemistry decide the major product?"),
            Triple("Named Reactions & Conversions", "Chain multi-step synthetic pathways", "Which selective reagent prevents unwanted side products?")
        )
        CompanionSubject.PHYSICAL_CHEMISTRY -> listOf(
            Triple("System Setup & Sign Convention", "Verify state variables, units & standard states", "State the governing equation and sign convention here."),
            Triple("Derivations & Approximations", "Track ideal limits & small-x conditions", "When does the small-x approximation fail here?"),
            Triple("Graphs, Units & R Constants", "Check Kelvin, J/mol & L-atm unit swaps", "What unit conversion trap appears most in this topic?"),
            Triple("Numerical & PYQ Sprint", "Fast ratio & log estimation drills", "What ratio shortcut sped up the solved numerical?")
        )
        CompanionSubject.INORGANIC_CHEMISTRY -> listOf(
            Triple("Periodic & Bonding Basics", "Track size, electronegativity & oxidation state", "Explain the core periodic or hybridization rule in 1 line."),
            Triple("Coordination & CFT Split", "Count d-electrons, ligand strength & spin", "How does ligand strength change pairing and magnetism?"),
            Triple("NCERT Reactions & Exceptions", "Flag anomalous trends, colours & ores", "Name 1 classic NCERT exception or colour test here."),
            Triple("Direct NCERT PYQ Recall", "Rapid elimination by oxidation & stability", "Which trend exception settled the PYQ?")
        )
        CompanionSubject.MATHS -> listOf(
            Triple("Domain & Visual Intuition", "Sketch curve, check domain & symmetry", "What domain restriction or symmetry applies first?"),
            Triple("Standard Forms & Identities", "Spot algebraic substitutions & transforms", "Which substitution collapses the expression fastest?"),
            Triple("Boundary & Extraneous Traps", "Check endpoints, division by zero & squaring", "Name 1 boundary check where extraneous roots appear."),
            Triple("JEE Pattern & Shortcut Sprint", "Apply symmetry & graphical shortcuts", "What pattern signaled the fastest solution method?")
        )
        CompanionSubject.IP_CODING -> listOf(
            Triple("Spec, Types & Schema", "Check input types, keys & constraints", "What data structure or SQL key models this problem?"),
            Triple("Core Logic, Loops & Queries", "Trace clause order, joins & state updates", "Trace what changes on each loop step or query clause."),
            Triple("Edge Cases & Complexity", "Test NULLs, empty inputs & index bounds", "Name 1 edge case (NULL, empty, off-by-one) that breaks naive code."),
            Triple("Dry-Run Output & Debug", "Predict exact output & Big-O complexity", "What is the time complexity and exact dry-run output?")
        )
        CompanionSubject.PHYSICS -> listOf(
            Triple("Theory & Core Intuition", "Build mental model & free-body setup", "Summarize the core law from this chunk in 1 line."),
            Triple("Derivations & Key Formulas", "Track assumptions & boundary conditions", "Which variable cancels out or stays conserved here?"),
            Triple("Edge Cases & Exam Traps", "Spot sign flips & non-ideal conditions", "Name one common exam trap shown in this part."),
            Triple("PYQ Sprint & Mixed Drills", "Timed application & speed checks", "What was the fastest shortcut in the solved PYQ?")
        )
    }

    fun formatTimestamp(totalSeconds: Int): String {
        val sec = totalSeconds.coerceAtLeast(0)
        val h = sec / 3600
        val m = (sec % 3600) / 60
        val s = sec % 60
        return if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%02d:%02d", m, s)
        }
    }

    fun buildRoadmap(
        videoId: String,
        title: String,
        subject: String,
        durationSec: Int,
        tags: List<String> = emptyList()
    ): StudyRoadmap {
        val detected = SubjectDetector.detect(title, subject, tags)
        val phases = phasesFor(detected)
        val safeDuration = durationSec.coerceAtLeast(600)
        val chunkCount = when {
            safeDuration >= 4200 -> 4
            safeDuration >= 1500 -> 3
            else -> 2
        }
        val slice = safeDuration / chunkCount
        val blocks = buildList {
            for (i in 0 until chunkCount) {
                val start = i * slice
                val end = if (i == chunkCount - 1) safeDuration else (i + 1) * slice
                val phase = phases[i % phases.size]
                val part = i + 1
                add(
                    RoadmapBlock(
                        id = "${videoId}_part_$part",
                        type = RoadmapBlockType.VIDEO_CHUNK,
                        partNumber = part,
                        title = "Part $part: ${phase.first}",
                        rangeLabel = "${formatTimestamp(start)} – ${formatTimestamp(end)}",
                        startSec = start,
                        endSec = end,
                        focusHint = phase.second
                    )
                )
                add(
                    RoadmapBlock(
                        id = "${videoId}_recall_$part",
                        type = RoadmapBlockType.ACTIVE_RECALL,
                        partNumber = part,
                        title = "5-min Active Recall & Practice Check",
                        rangeLabel = "Checkpoint #$part",
                        startSec = end,
                        endSec = end,
                        focusHint = phase.third
                    )
                )
            }
        }
        return StudyRoadmap(
            videoId = videoId,
            title = title,
            subject = detected.displayName,
            durationSec = safeDuration,
            blocks = blocks,
            source = "offline",
            summary = "Subject-aware offline study roadmap for ${detected.displayName}"
        )
    }

    fun parseDynamicRoadmapJson(
        rawJson: String,
        videoId: String,
        title: String,
        subject: String,
        durationSec: Int,
        tags: List<String> = emptyList()
    ): StudyRoadmap? {
        val detected = SubjectDetector.detect(title, subject, tags)
        val safeDuration = durationSec.coerceAtLeast(300)
        val root = SimpleJsonParser.parseObject(rawJson) ?: return null
        val schemaVersion = SimpleJsonParser.asInt(root["schemaVersion"]) ?: return null
        if (schemaVersion != 1) return null
        val rawBlocks = SimpleJsonParser.asList(root["blocks"]) ?: return null
        if (rawBlocks.isEmpty()) return null

        val blocks = mutableListOf<RoadmapBlock>()
        var partNum = 0
        rawBlocks.take(6).forEach { item ->
            val obj = SimpleJsonParser.asObject(item) ?: return@forEach
            val bTitle = SimpleJsonParser.asString(obj["title"]).trim()
            if (bTitle.isBlank()) return@forEach
            partNum += 1
            val startSec = (SimpleJsonParser.asInt(obj["startSec"]) ?: 0).coerceIn(0, safeDuration - 30)
            val rawEnd = SimpleJsonParser.asInt(obj["endSec"]) ?: 0
            val defaultSlice = (safeDuration / rawBlocks.size.coerceAtLeast(1)).coerceAtLeast(120)
            val endSec = if (rawEnd > startSec) rawEnd.coerceAtMost(safeDuration) else (startSec + defaultSlice).coerceAtMost(safeDuration)
            val concept = SimpleJsonParser.asString(obj["concept"]).trim()
                .ifBlank { "Core concept breakdown" }
            val focusPrompt = SimpleJsonParser.asString(obj["focusPrompt"]).trim()
                .ifBlank { "Summarize this segment in 1 line without looking." }
            val baseId = SimpleJsonParser.asString(obj["id"]).trim().ifBlank { "part_$partNum" }

            blocks += RoadmapBlock(
                id = "${videoId}_$baseId",
                type = RoadmapBlockType.VIDEO_CHUNK,
                partNumber = partNum,
                title = "Part $partNum: $bTitle",
                rangeLabel = "${formatTimestamp(startSec)} – ${formatTimestamp(endSec)}",
                startSec = startSec,
                endSec = endSec,
                focusHint = concept
            )
            blocks += RoadmapBlock(
                id = "${videoId}_recall_$partNum",
                type = RoadmapBlockType.ACTIVE_RECALL,
                partNumber = partNum,
                title = "5-min Active Recall & Practice Check",
                rangeLabel = "Checkpoint #$partNum",
                startSec = endSec,
                endSec = endSec,
                focusHint = focusPrompt
            )
        }

        if (blocks.isEmpty()) return null
        val summary = SimpleJsonParser.asString(root["summary"]).trim()
            .ifBlank { "Personalized roadmap for ${detected.displayName}" }
        return StudyRoadmap(
            videoId = videoId,
            title = title,
            subject = detected.displayName,
            durationSec = safeDuration,
            blocks = blocks,
            source = "gemini",
            summary = summary
        )
    }

    fun summarizeProgress(roadmap: StudyRoadmap, completedIds: Set<String>): RoadmapProgressSummary {
        val blocks = roadmap.blocks
        if (blocks.isEmpty()) return RoadmapProgressSummary(0, 0, 0, null)
        val done = blocks.count { it.id in completedIds }
        val pct = ((done.toFloat() / blocks.size.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        val next = blocks.firstOrNull { it.id !in completedIds } ?: blocks.last()
        return RoadmapProgressSummary(
            doneCount = done,
            totalCount = blocks.size,
            percent = pct,
            nextBlock = next
        )
    }
}

object AiCompanionDynamicPrompts {
    fun roadmapPrompt(
        videoId: String,
        title: String,
        channel: String,
        subject: String,
        durationSec: Int,
        currentSec: Int,
        examTarget: String,
        weakSubjects: List<String>
    ): Pair<String, String> {
        val system = "You are LOCKED-IN Study AI Planner. Return ONLY valid JSON matching schemaVersion 1 with no markdown fences."
        val weak = if (weakSubjects.isEmpty()) "None flagged" else weakSubjects.joinToString(", ")
        val safeDur = durationSec.coerceAtLeast(300)
        val user = """
            Schema: {"schemaVersion":1,"videoId":"$videoId","summary":"1-line overview","blocks":[{"id":"part_1","title":"short concept title","startSec":0,"endSec":900,"concept":"key idea","focusPrompt":"personalized recall question"}]}
            Lecture: "$title" | Channel: "${channel.ifBlank { "YouTube Educator" }}" | Subject: $subject | DurationSec: $safeDur | CurrentSec: ${currentSec.coerceAtLeast(0)}
            Student profile: Target=${examTarget.ifBlank { "JEE / NEET" }}, WeakSubjects=$weak
            Create 3 to 4 non-overlapping timestamped blocks covering 0 to $safeDur seconds.
        """.trimIndent()
        return system to user
    }

    fun whiteboardPrompt(
        title: String,
        channel: String,
        subject: String,
        currentSec: Int,
        examTarget: String,
        weakSubjects: List<String>,
        doubtText: String
    ): Pair<String, String> {
        val system = "You are LOCKED-IN Study Socratic Whiteboard Tutor. Return ONLY valid JSON matching schemaVersion 1 with no markdown fences."
        val weak = if (weakSubjects.isEmpty()) "None flagged" else weakSubjects.joinToString(", ")
        val doubt = doubtText.trim().ifBlank { "Explain this exact lecture moment clearly with 2-3 steps." }
        val user = """
            Schema: {"schemaVersion":1,"conceptTitle":"string","steps":[{"title":"string","explanation":"concise 1-2 line explanation","nodes":[{"id":"n1","label":"non-empty label"},{"id":"n2","label":"non-empty label"},{"id":"n3","label":"non-empty label"}],"edges":[{"from":"n1","to":"n2","relation":"verb"}],"keyFormulaOrPathway":"formula or pathway","examTrap":"common trap","recallQuestion":"1-line check","hint":"1-line hint","expectedAnswer":"concise answer","acceptableKeywords":["kw1","kw2"]}]}
            Topic: "$title" ($subject) | Channel: "${channel.ifBlank { "YouTube Educator" }}" | TimestampSec: ${currentSec.coerceAtLeast(0)}
            Student profile: Target=${examTarget.ifBlank { "JEE / NEET" }}, WeakSubjects=$weak
            Student doubt: "$doubt"
        """.trimIndent()
        return system to user
    }
}

/**
 * Lightweight pure-Kotlin JSON parser so JVM unit tests verify Gemini schema
 * parsing without Android framework mocks or extra dependencies.
 */
internal object SimpleJsonParser {
    fun parseObject(raw: String): Map<String, Any?>? {
        val cleaned = stripMarkdownFences(raw)
        if (cleaned.isBlank()) return null
        val start = cleaned.indexOf('{')
        if (start < 0) return null
        return try {
            val state = ParserState(cleaned, start)
            val result = state.readValue()
            result as? Map<String, Any?>
        } catch (_: Exception) {
            null
        }
    }

    fun asObject(value: Any?): Map<String, Any?>? =
        @Suppress("UNCHECKED_CAST")
        (value as? Map<String, Any?>)

    fun asList(value: Any?): List<Any?>? = value as? List<Any?>

    fun asString(value: Any?): String = when (value) {
        null -> ""
        is String -> value
        else -> value.toString()
    }

    fun asInt(value: Any?): Int? = when (value) {
        is Number -> value.toInt()
        is String -> value.trim().toIntOrNull()
        else -> null
    }

    private fun stripMarkdownFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewline = trimmed.indexOf('\n')
        val withoutOpen = if (firstNewline >= 0) trimmed.substring(firstNewline + 1) else trimmed.removePrefix("```")
        val closeIdx = withoutOpen.lastIndexOf("```")
        return (if (closeIdx >= 0) withoutOpen.substring(0, closeIdx) else withoutOpen).trim()
    }

    private class ParserState(private val src: String, private var idx: Int = 0) {
        fun readValue(): Any? {
            skipWs()
            if (idx >= src.length) throw IllegalArgumentException("Unexpected EOF")
            return when (src[idx]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't', 'f' -> readBoolean()
                'n' -> readNull()
                else -> readNumber()
            }
        }

        private fun readObject(): Map<String, Any?> {
            idx++ // '{'
            skipWs()
            val map = linkedMapOf<String, Any?>()
            if (idx < src.length && src[idx] == '}') {
                idx++
                return map
            }
            while (idx < src.length) {
                skipWs()
                val key = readString()
                skipWs()
                if (idx >= src.length || src[idx] != ':') throw IllegalArgumentException("Expected ':'")
                idx++
                val value = readValue()
                map[key] = value
                skipWs()
                if (idx < src.length && src[idx] == ',') {
                    idx++
                } else if (idx < src.length && src[idx] == '}') {
                    idx++
                    return map
                } else {
                    throw IllegalArgumentException("Malformed object")
                }
            }
            throw IllegalArgumentException("Unterminated object")
        }

        private fun readArray(): List<Any?> {
            idx++ // '['
            skipWs()
            val list = mutableListOf<Any?>()
            if (idx < src.length && src[idx] == ']') {
                idx++
                return list
            }
            while (idx < src.length) {
                list += readValue()
                skipWs()
                if (idx < src.length && src[idx] == ',') {
                    idx++
                } else if (idx < src.length && src[idx] == ']') {
                    idx++
                    return list
                } else {
                    throw IllegalArgumentException("Malformed array")
                }
            }
            throw IllegalArgumentException("Unterminated array")
        }

        private fun readString(): String {
            if (src[idx] != '"') throw IllegalArgumentException("Expected '\"'")
            idx++
            val sb = StringBuilder()
            while (idx < src.length) {
                val ch = src[idx++]
                if (ch == '"') return sb.toString()
                if (ch == '\\') {
                    if (idx >= src.length) throw IllegalArgumentException("Bad escape")
                    when (val esc = src[idx++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            val hex = src.substring(idx, (idx + 4).coerceAtMost(src.length))
                            sb.append(hex.toInt(16).toChar())
                            idx += 4
                        }
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated string")
        }

        private fun readBoolean(): Boolean {
            return if (src.startsWith("true", idx)) {
                idx += 4
                true
            } else if (src.startsWith("false", idx)) {
                idx += 5
                false
            } else {
                throw IllegalArgumentException("Invalid boolean")
            }
        }

        private fun readNull(): Any? {
            if (src.startsWith("null", idx)) {
                idx += 4
                return null
            }
            throw IllegalArgumentException("Invalid null")
        }

        private fun readNumber(): Number {
            val start = idx
            while (idx < src.length && src[idx] in "-0123456789.eE+") {
                idx++
            }
            val token = src.substring(start, idx)
            return token.toLongOrNull() ?: token.toDoubleOrNull()
                ?: throw IllegalArgumentException("Invalid number: $token")
        }

        private fun skipWs() {
            while (idx < src.length && src[idx].isWhitespace()) idx++
        }
    }
}
