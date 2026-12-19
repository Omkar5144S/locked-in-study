package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.nativeui.ai.AiKeyStore
import org.json.JSONObject

/**
 * Milestone C13: adaptive hint ladder (BYOK AI).
 *
 * L1: one-sentence nudge. L2: formula/principle hint. L3: full step-by-step solution.
 * Escalation is always explicit ("Next hint"). Responses cached by (questionId, level).
 * Fallback: no key -> hide button; AI failure -> L1/L2 generic nudge, L3 question.solution.
 */
object HintLadderLogic {
    enum class Level(val number: Int, val tag: String) {
        L1(1, "L1"), L2(2, "L2"), L3(3, "L3");

        fun next(): Level = when (this) {
            L1 -> L2
            L2 -> L3
            L3 -> L3
        }
    }

    data class LadderState(
        val questionId: String,
        val level: Level = Level.L1,
        val revealed: Boolean = false
    )

    fun start(questionId: String): LadderState = LadderState(questionId = questionId)

    /** Explicit escalation: user tapped "Next hint". */
    fun escalate(state: LadderState): LadderState =
        state.copy(level = state.level.next(), revealed = true)

    fun revealFirst(state: LadderState): LadderState = state.copy(revealed = true)

    fun cacheKey(questionId: String, level: Level): String = "${questionId}_L${level.number}"

    fun canUseHints(keyStore: AiKeyStore): Boolean = keyStore.hasAnyKey()

    const val TUTOR_SYSTEM_PROMPT: String =
        "You are a JEE tutor. Do not solve at L1/L2. Provide hint only. At L3, solve step-by-step."

    fun systemPrompt(studentContextJson: String): String =
        "STUDENT CONTEXT (JSON):\n$studentContextJson\n$TUTOR_SYSTEM_PROMPT"

    fun userPrompt(questionText: String, options: List<String>, level: Level): String {
        val levelRule = when (level) {
            Level.L1 -> "Give one short nudge sentence. Do not solve or reveal the answer."
            Level.L2 -> "Give the relevant formula or principle only. Do not give the full solution."
            Level.L3 -> "Give the complete solution step by step with the final answer."
        }
        val opts = options.mapIndexed { i, o -> "${'A' + i}. $o" }.joinToString("\n")
        return "$levelRule\n\nQuestion:\n$questionText\n\nOptions:\n$opts"
    }

    /** Fallback when AI is unavailable/fails. */
    fun fallback(level: Level, solution: String): String = when (level) {
        Level.L3 -> solution.ifBlank { "Re-read the question and check each step." }
        Level.L1 -> "Re-read the question and write down what is given and what is asked."
        Level.L2 -> "Recall the core formula or principle for this chapter before substituting values."
    }

    fun parseCached(cache: Map<String, String>, questionId: String, level: Level): String? =
        cache[cacheKey(questionId, level)]?.takeIf { it.isNotBlank() }

    fun storeCache(cache: MutableMap<String, String>, questionId: String, level: Level, text: String) {
        if (text.isNotBlank()) cache[cacheKey(questionId, level)] = text
    }
}
