package app.omkar.lockedin.nativeui.study

import androidx.annotation.Keep
import org.json.JSONObject
import java.security.MessageDigest

/**
 * v3.6.4 G3: Studio auto-format preset identifiers stored separately from user notes.
 */
@Keep
enum class StudioPresetKind(val key: String, val label: String) {
    STRUCTURED("studio.structured", "Auto-format notes"),
    MEETING("studio.meeting", "Meeting brief");

    companion object {
        fun fromKey(key: String?): StudioPresetKind? =
            entries.firstOrNull { it.key == key }
    }
}

/**
 * v3.6.4 G3: Stored output for a Studio preset (`studio.structured` or `studio.meeting`).
 * Tracks [sourceHash] and [generatedAtMs] so stale outputs are automatically marked "Outdated"
 * when source notes or transcripts change. Never overwrites the user's original notes.
 */
@Keep
data class StudioPresetOutput(
    val key: String,
    val markdown: String,
    val sourceHash: String,
    val generatedAtMs: Long,
    val usedCloudAi: Boolean = false
) {
    fun isOutdated(currentSourceHash: String): Boolean =
        sourceHash.isBlank() || sourceHash != currentSourceHash

    fun toJson(): JSONObject = JSONObject().apply {
        put("key", key)
        put("markdown", markdown)
        put("sourceHash", sourceHash)
        put("generatedAtMs", generatedAtMs)
        put("usedCloudAi", usedCloudAi)
    }

    companion object {
        fun fromJson(obj: JSONObject?): StudioPresetOutput? {
            if (obj == null) return null
            val key = obj.optString("key", "").trim()
            val markdown = obj.optString("markdown", "")
            val sourceHash = obj.optString("sourceHash", "")
            if (key.isEmpty() || markdown.isBlank()) return null
            return StudioPresetOutput(
                key = key,
                markdown = markdown,
                sourceHash = sourceHash,
                generatedAtMs = obj.optLong("generatedAtMs", 0L),
                usedCloudAi = obj.optBoolean("usedCloudAi", false)
            )
        }

        fun mapToJson(map: Map<String, StudioPresetOutput>): JSONObject = JSONObject().apply {
            for ((k, v) in map) {
                put(k, v.toJson())
            }
        }

        fun mapFromJson(obj: JSONObject?): Map<String, StudioPresetOutput> {
            if (obj == null) return emptyMap()
            val out = LinkedHashMap<String, StudioPresetOutput>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val parsed = fromJson(obj.optJSONObject(key))
                if (parsed != null) out[key] = parsed
            }
            return out
        }
    }
}

/**
 * v3.6.4 G3: Pure-Kotlin offline Studio Auto-Format & Meeting Brief generator.
 * Requires zero network and zero API keys; optional BYOK prompts are provided alongside.
 */
@Keep
object StudioPresetsEngine {

    private val DECISION_CUE_REGEX = Regex(
        """\b(decided|agreed|approved|confirmed|finalized|resolved|concluded|will use|chosen|consensus)\b""",
        RegexOption.IGNORE_CASE
    )
    private val ACTION_CUE_REGEX = Regex(
        """(\[\s?\]|\b(todo|action item|action:|follow up|follow-up|next step|deadline|assigned to|owner:|due\b|must\b|should\b|will\s+(send|prepare|review|fix|build|update|check|share|write|submit|call))\b)""",
        RegexOption.IGNORE_CASE
    )
    private val QUESTION_CUE_REGEX = Regex(
        """(\?\s*$|\b(question:|open question|tbd|pending|unclear|need to verify|need to check|to be decided)\b)""",
        RegexOption.IGNORE_CASE
    )
    private val ATTENDEE_LINE_REGEX = Regex(
        """^(?:attendees?|participants?|present|people)\s*:\s*(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val SPEAKER_PREFIX_REGEX = Regex("""^([A-Z][a-zA-Z]{1,20}(?:\s+[A-Z][a-zA-Z]{1,20})?)\s*:\s+.+""")
    private val MENTION_REGEX = Regex("""@([A-Za-z][A-Za-z0-9_]{1,20})""")

    /** Computes a deterministic SHA-256 hex fingerprint for normalized source text. */
    fun computeSourceHash(sourceText: String): String {
        val normalized = sourceText.replace("\r\n", "\n").trim().replace(Regex("""\s+"""), " ")
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            sb.append(String.format("%02x", b))
        }
        return sb.toString()
    }

    /** Generates a stored [StudioPresetOutput] offline without mutating the source text. */
    fun generateOffline(
        kind: StudioPresetKind,
        sourceText: String,
        title: String = "",
        nowMs: Long = System.currentTimeMillis()
    ): StudioPresetOutput {
        val markdown = when (kind) {
            StudioPresetKind.STRUCTURED -> generateStructuredNotesOffline(sourceText, title)
            StudioPresetKind.MEETING -> generateMeetingBriefOffline(sourceText, title)
        }
        return StudioPresetOutput(
            key = kind.key,
            markdown = markdown,
            sourceHash = computeSourceHash(sourceText),
            generatedAtMs = nowMs,
            usedCloudAi = false
        )
    }

    /**
     * Transforms rough notes/transcripts into clean structured notes:
     * `## Overview`, `## Key points`, and `## Key terms`.
     */
    fun generateStructuredNotesOffline(sourceText: String, title: String = ""): String {
        val cleanSource = sourceText.trim()
        if (cleanSource.isEmpty()) {
            return "## Overview\nNo source text yet. Add notes or a transcript to auto-format."
        }
        val rawLines = cleanSource.lines()
            .map { it.trim().removePrefix("-").removePrefix("*").removePrefix("•").trim() }
            .filter { it.length >= 6 }
        val topSents = OfflineStudyEngine.topSentences(cleanSource, 8)
        val fallbackSents = if (topSents.isNotEmpty()) topSents else rawLines.take(6)
        val terms = OfflineStudyEngine.keyTerms(cleanSource, 6)
        val allSents = OfflineStudyEngine.sentences(cleanSource).ifEmpty { rawLines }

        val sb = StringBuilder()
        if (title.isNotBlank()) {
            sb.appendLine("# ${title.trim()}")
            sb.appendLine()
        }
        sb.appendLine("## Overview")
        sb.appendLine(OfflineStudyEngine.stripMd(fallbackSents.first()))

        sb.appendLine()
        sb.appendLine("## Key points")
        val bullets = if (fallbackSents.size > 1) fallbackSents.drop(1) else fallbackSents
        for (line in bullets.take(7)) {
            sb.appendLine("- ${OfflineStudyEngine.stripMd(line)}")
        }

        sb.appendLine()
        sb.appendLine("## Key terms")
        if (terms.isEmpty()) {
            sb.appendLine("- Add more detailed terms or definitions for richer keyword extraction.")
        } else {
            for (term in terms) {
                val lower = term.lowercase()
                val context = allSents.firstOrNull { it.lowercase().contains(lower) }
                val desc = if (context != null) {
                    OfflineStudyEngine.stripMd(context)
                } else {
                    "key recurring concept in this note."
                }
                sb.appendLine("- **${OfflineStudyEngine.capitalizeWord(term)}** — $desc")
            }
        }
        sb.appendLine()
        sb.append("> Generated offline via extractive preset (`studio.structured`). Original note unchanged.")
        return sb.toString().trim()
    }

    /**
     * Extracts structured meeting brief sections from transcripts/notes:
     * `## Attendees`, `## Decisions`, `## Action items`, and `## Open questions`.
     */
    fun generateMeetingBriefOffline(sourceText: String, title: String = ""): String {
        val cleanSource = sourceText.trim()
        if (cleanSource.isEmpty()) {
            return "## Attendees\n- Not listed\n\n## Decisions\n- None detected\n\n## Action items\n- None detected\n\n## Open questions\n- None detected"
        }

        val attendees = LinkedHashSet<String>()
        val decisions = LinkedHashSet<String>()
        val actions = LinkedHashSet<String>()
        val questions = LinkedHashSet<String>()

        val lines = cleanSource.lines().map { it.trim() }.filter { it.isNotEmpty() }
        for (line in lines) {
            ATTENDEE_LINE_REGEX.matchEntire(line)?.let { m ->
                m.groupValues[1].split(',', ';', '&')
                    .map { it.trim().removePrefix("@") }
                    .filter { it.length in 2..32 }
                    .forEach(attendees::add)
            }
            SPEAKER_PREFIX_REGEX.matchEntire(line)?.let { m ->
                val speaker = m.groupValues[1].trim()
                if (!speaker.equals("Note", true) &&
                    !speaker.equals("Todo", true) &&
                    !speaker.equals("Action", true) &&
                    !speaker.equals("Decision", true) &&
                    !speaker.equals("Question", true) &&
                    !speaker.equals("Topic", true)
                ) {
                    attendees.add(speaker)
                }
            }
            for (m in MENTION_REGEX.findAll(line)) {
                attendees.add(m.groupValues[1])
            }

            val cleaned = line.removePrefix("-").removePrefix("*").removePrefix("•").trim()
            if (cleaned.length < 5) continue
            if (QUESTION_CUE_REGEX.containsMatchIn(cleaned)) {
                questions.add(cleaned)
            }
            if (DECISION_CUE_REGEX.containsMatchIn(cleaned)) {
                decisions.add(cleaned)
            }
            if (ACTION_CUE_REGEX.containsMatchIn(cleaned)) {
                actions.add(cleaned)
            }
        }

        // Also scan sentence splits for inline decisions/actions/questions inside paragraphs.
        for (sent in OfflineStudyEngine.sentences(cleanSource)) {
            if (QUESTION_CUE_REGEX.containsMatchIn(sent)) questions.add(sent)
            if (DECISION_CUE_REGEX.containsMatchIn(sent)) decisions.add(sent)
            if (ACTION_CUE_REGEX.containsMatchIn(sent)) actions.add(sent)
        }

        val sb = StringBuilder()
        if (title.isNotBlank()) {
            sb.appendLine("# Meeting Brief: ${title.trim()}")
            sb.appendLine()
        }
        sb.appendLine("## Attendees")
        if (attendees.isEmpty()) {
            sb.appendLine("- Not explicitly listed")
        } else {
            attendees.take(12).forEach { sb.appendLine("- $it") }
        }

        sb.appendLine()
        sb.appendLine("## Decisions")
        if (decisions.isEmpty()) {
            sb.appendLine("- No explicit decisions detected")
        } else {
            decisions.take(10).forEach { sb.appendLine("- $it") }
        }

        sb.appendLine()
        sb.appendLine("## Action items")
        if (actions.isEmpty()) {
            sb.appendLine("- No explicit action items detected")
        } else {
            actions.take(10).forEach { sb.appendLine("- $it") }
        }

        sb.appendLine()
        sb.appendLine("## Open questions")
        if (questions.isEmpty()) {
            sb.appendLine("- No open questions detected")
        } else {
            questions.take(10).forEach { sb.appendLine("- $it") }
        }
        sb.appendLine()
        sb.append("> Generated offline via extractive preset (`studio.meeting`). Original note unchanged.")
        return sb.toString().trim()
    }

    /** Optional BYOK prompt when cloud AI is configured by the user. */
    fun buildByokPrompt(kind: StudioPresetKind, title: String, sourceText: String): String {
        val safeTitle = title.trim().ifBlank { "Untitled Note" }
        return when (kind) {
            StudioPresetKind.STRUCTURED ->
                "Reformat this note into clean Markdown with exact headings: ## Overview, ## Key points, ## Key terms. Preserve all facts.\n\nTitle: $safeTitle\n\n$sourceText"
            StudioPresetKind.MEETING ->
                "Extract a crisp meeting brief with exact headings: ## Attendees, ## Decisions, ## Action items, ## Open questions. Preserve all facts.\n\nTitle: $safeTitle\n\n$sourceText"
        }
    }
}
