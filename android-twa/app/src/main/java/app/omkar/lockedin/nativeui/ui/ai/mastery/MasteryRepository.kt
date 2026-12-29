package app.omkar.lockedin.nativeui.ui.ai.mastery

import android.content.Context
import app.omkar.lockedin.nativeui.ai.AiOfflinePolicy
import app.omkar.lockedin.nativeui.ai.AiRestClient
import app.omkar.lockedin.nativeui.ai.ByokConfig
import app.omkar.lockedin.nativeui.ai.ByokVault
import app.omkar.lockedin.nativeui.ai.TutorMode
import app.omkar.lockedin.nativeui.ui.ai.lesson.MiniJson

/** BYOK/offline-gated mastery actions. Strict schemas only; failures are honest. */
object MasteryRepository {
    private const val NO_KEY = "No BYOK key configured. Open Settings -> AI Key / BYOK to add one."
    private const val JSON_RULE = "Return ONLY valid JSON matching the requested schema. No markdown, no prose outside JSON."

    suspend fun explain(context: Context, prompt: String, stream: String = "JEE"): Result<String> {
        val config = ByokVault.getConfigAsync(context)
        val resp = app.omkar.lockedin.nativeui.ai.SenseiRouter.solveDoubtWithFallback(
            context = context,
            config = config,
            streamName = stream,
            subject = "General",
            mode = TutorMode.STEP_BY_STEP,
            question = prompt.take(8_000)
        )
        return if (resp.ok && resp.text.isNotBlank()) Result.success(resp.text)
        else Result.failure(IllegalStateException(AiOfflinePolicy.messageFor(resp)))
    }

    suspend fun practiceQuestions(context: Context, prompt: String): Result<List<PracticeQuestion>> {
        val config = ByokVault.getConfigAsync(context)
        if (!config.isConfigured) return Result.failure(IllegalStateException(NO_KEY))
        val system = "You generate exactly 3 practice MCQs for JEE/NEET students. $JSON_RULE " +
            "Schema: {\"schemaVersion\":1,\"questions\":[{\"id\":\"q1\",\"prompt\":\"...\",\"options\":[\"...\",\"...\"],\"answer_index\":0,\"explanation\":\"...\",\"mistake_tag\":\"\"}]}. " +
            "2-6 options each; answer_index must point at the correct option."
        val user = "Source material:\n${prompt.take(12_000)}"
        return callJson(config, system, user) { raw ->
            PracticeQuestionSchema.parse(raw)
        }.mapCatching { it ?: throw IllegalStateException("AI returned invalid practice questions") }
    }

    suspend fun makeFlashcards(context: Context, prompt: String): Result<List<FlashcardDraft>> {
        val config = ByokVault.getConfigAsync(context)
        if (!config.isConfigured) return Result.failure(IllegalStateException(NO_KEY))
        val system = "You make atomic flashcards for JEE/NEET revision. $JSON_RULE " +
            "Schema: {\"schemaVersion\":1,\"cards\":[{\"id\":\"c1\",\"front\":\"...\",\"back\":\"...\",\"topic\":\"...\"}]}. Max 10 cards."
        val user = "Source material:\n${prompt.take(12_000)}"
        return callJson(config, system, user) { raw -> parseCards(raw) }
            .mapCatching { cards -> MasteryDedupe.dedupe(cards ?: throw IllegalStateException("AI returned invalid flashcards")) }
    }

    suspend fun summarizeNotes(context: Context, notes: List<Pair<Int, String>>): Result<String> {
        val joined = notes.joinToString("\n") { (page, text) -> "[p.$page] ${text.take(2_000)}" }
        return explain(context, "Summarize these study notes into a compact outline with key formulas:\n${joined.take(12_000)}")
    }

    suspend fun feynman(context: Context, explanation: String, topic: String = ""): Result<FeynmanResult> {
        val config = ByokVault.getConfigAsync(context)
        if (!config.isConfigured) return Result.failure(IllegalStateException(NO_KEY))
        val system = "You are a Feynman tutor. The student explains a concept in their own words. " +
            "Identify gaps only. Never give a numeric score. $JSON_RULE " +
            "Schema: {\"schemaVersion\":1,\"topic\":\"...\",\"gaps\":[{\"gap\":\"...\",\"why\":\"...\",\"fix\":\"...\"}],\"follow_up\":\"one question\"}."
        val user = "Topic: ${topic.take(200)}\nStudent explanation:\n${explanation.take(8_000)}"
        return callJson(config, system, user) { raw -> FeynmanSchema.parse(raw) }
            .mapCatching { it ?: throw IllegalStateException("AI returned invalid Feynman feedback") }
    }

    suspend fun digest(
        context: Context,
        videoId: String,
        videoTitle: String,
        notes: List<Pair<Int, String>>,
        transcript: String?,
        transcriptAvailable: Boolean
    ): Result<LectureDigest> {
        val config = ByokVault.getConfigAsync(context)
        if (!config.isConfigured) return Result.failure(IllegalStateException(NO_KEY))
        val hasTranscript = transcriptAvailable && !transcript.isNullOrBlank()
        val system = "You build a lecture digest for JEE/NEET revision. $JSON_RULE " +
            "Schema: {\"schemaVersion\":1,\"transcript_used\":${hasTranscript},\"outline\":[\"...\"]," +
            "\"flashcards\":[{\"id\":\"c1\",\"front\":\"...\",\"back\":\"...\",\"topic\":\"...\",\"source_link\":\"\"}]," +
            "\"recall_prompts\":[{\"text\":\"...\",\"timestamp_sec\":0}]}. Max 5 flashcards, 3 recall prompts. " +
            "Never claim a transcript was used unless one is provided below."
        val user = buildString {
            append("Video: ${videoTitle.take(300)} (id: ${videoId.take(120)})\n\n")
            append("Timestamped student notes:\n")
            notes.forEach { (sec, text) -> append("[${sec}s] ${text.take(1_000)}\n") }
            if (hasTranscript) append("\nTranscript excerpt:\n${transcript.take(12_000)}\n")
            else append("\nNo transcript available; use only the notes above.\n")
        }
        return callJson(config, system, user) { raw ->
            LectureDigestSchema.parse(raw, videoId, hasTranscript)
        }.mapCatching { it ?: throw IllegalStateException("AI returned invalid lecture digest") }
    }

    private fun parseCards(raw: String): List<FlashcardDraft>? {
        val root = MiniJson.obj(MiniJson.parse(raw)) ?: return null
        if (MiniJson.number(root["schemaVersion"], 1.0).toInt() != 1) return null
        val cards = MiniJson.arr(root["cards"])?.mapNotNull { item ->
            val o = MiniJson.obj(item) ?: return@mapNotNull null
            val front = MiniJson.text(o["front"]).take(300)
            val back = MiniJson.text(o["back"]).take(600)
            if (front.isBlank() || back.isBlank()) return@mapNotNull null
            FlashcardDraft(
                id = MiniJson.text(o["id"]).take(64).ifBlank { "card_${front.hashCode()}" },
                front = front, back = back,
                topic = MiniJson.text(o["topic"]).take(80)
            )
        }?.take(10) ?: return null
        return if (cards.isEmpty()) null else cards
    }

    private suspend fun <T> callJson(
        config: ByokConfig,
        system: String,
        user: String,
        parse: (String) -> T?
    ): Result<T?> {
        val first = AiRestClient.generateStructuredJson(config, system, user)
        if (!first.ok) return Result.failure(IllegalStateException(AiOfflinePolicy.messageFor(first)))
        val raw1 = first.text ?: return Result.failure(IllegalStateException("Empty AI response"))
        parse(raw1)?.let { return Result.success(it) }
        val second = AiRestClient.generateStructuredJson(config, system, user + "\nPrevious reply was not valid JSON. Return ONLY corrected JSON.")
        if (!second.ok) return Result.failure(IllegalStateException(AiOfflinePolicy.messageFor(second)))
        val raw2 = second.text ?: return Result.failure(IllegalStateException("Empty AI response"))
        val parsed = parse(raw2)
        return if (parsed != null) Result.success(parsed) else Result.success(null)
    }
}
