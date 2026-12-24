package app.omkar.lockedin.nativeui.ai

/**
 * M5 & M6: Unified Sensei system prompts, few-shot examples, and model-tuning matrix.
 * Model-agnostic (works cleanly with Gemini and OpenAI-compatible providers).
 */
enum class SenseiTask(
    val preferProThinking: Boolean,
    val thinkingBudget: Int,
    val maxOutputTokens: Int
) {
    STEP_BY_STEP(preferProThinking = true, thinkingBudget = 2000, maxOutputTokens = 900),
    EXPLANATION(preferProThinking = false, thinkingBudget = 0, maxOutputTokens = 800),
    QUICK_HINT(preferProThinking = false, thinkingBudget = 0, maxOutputTokens = 160),
    HINT_L1_L2(preferProThinking = false, thinkingBudget = 0, maxOutputTokens = 220),
    FORMULA_EXPANSION(preferProThinking = false, thinkingBudget = 0, maxOutputTokens = 320),
    GRADE_ANSWER(preferProThinking = true, thinkingBudget = 2000, maxOutputTokens = 200),
    ROADMAP(preferProThinking = true, thinkingBudget = 2000, maxOutputTokens = 1024),
    MOCK_CALIBRATION(preferProThinking = true, thinkingBudget = 2000, maxOutputTokens = 900),
    EXAM_TRAP(preferProThinking = false, thinkingBudget = 0, maxOutputTokens = 650),
    STUDY_COACH(preferProThinking = false, thinkingBudget = 0, maxOutputTokens = 550),
    MIND_MAP(preferProThinking = false, thinkingBudget = 0, maxOutputTokens = 700)
}

data class SenseiTuning(
    val effectiveModel: String,
    val thinkingBudget: Int,
    val maxOutputTokens: Int
)

object SenseiPrompts {

    const val KEY_SENSEI_LANGUAGE = "sensei_language"
    const val LANG_AUTO = "auto"
    const val LANG_EN = "en"
    const val LANG_HI = "hi"

    const val CORE_PERSONA =
        "You are Sensei, exam tutor. Structured for exam prep. " +
            "Be crisp, rigorous, and encouraging without filler. " +
            "If out of syllabus, say so + suggest related topics."

    fun buildPersona(examLabel: String): String {
        val label = examLabel.trim().ifBlank { "JEE Main" }
        return "You are Sensei, $label tutor. Target exam: $label. " +
            "Be crisp, rigorous, and encouraging without filler. " +
            "If out of syllabus for $label, say so + suggest related topics."
    }

    fun resolveLanguageInstruction(
        examLabel: String,
        languagePref: String = LANG_EN,
        appLanguage: String = LANG_EN
    ): String {
        val mode = languagePref.trim().lowercase()
        val effective = when (mode) {
            LANG_HI -> LANG_HI
            LANG_EN -> LANG_EN
            else -> if (appLanguage.trim().equals(LANG_HI, ignoreCase = true)) LANG_HI else LANG_EN
        }
        return if (effective == LANG_HI) {
            "Respond in clear bilingual Hindi (Devanagari script for explanation, keep scientific terms, formulas, and English exam keywords intact)."
        } else {
            "Respond in clear English."
        }
    }

    fun resolveTuning(config: ByokConfig, task: SenseiTask): SenseiTuning {
        val configuredModel = config.model.trim().ifBlank { config.provider.defaultModel }
        val effectiveModel = if (config.provider == AiProvider.GEMINI) {
            if (task.preferProThinking && configuredModel.contains("flash", ignoreCase = true)) {
                "gemini-2.5-pro"
            } else {
                configuredModel
            }
        } else {
            configuredModel
        }
        val budget = if (config.provider == AiProvider.GEMINI && task.preferProThinking) {
            task.thinkingBudget
        } else {
            0
        }
        return SenseiTuning(
            effectiveModel = effectiveModel,
            thinkingBudget = budget,
            maxOutputTokens = task.maxOutputTokens
        )
    }

    fun taskForTutorMode(mode: TutorMode): SenseiTask = when (mode) {
        TutorMode.STEP_BY_STEP -> SenseiTask.STEP_BY_STEP
        TutorMode.QUICK_FORMULA -> SenseiTask.QUICK_HINT
        TutorMode.EXAM_TRAP -> SenseiTask.EXAM_TRAP
    }

    fun buildSystemPrompt(
        streamName: String,
        subject: String,
        task: SenseiTask,
        studentContextSummary: String? = null,
        examLabel: String = streamName.ifBlank { "JEE Main" },
        languagePref: String = LANG_EN,
        appLanguage: String = LANG_EN
    ): String {
        val formatRules = when (task) {
            SenseiTask.STEP_BY_STEP -> """
                Format rules:
                - Use numbered steps (`1.`, `2.`, `3.`).
                - Wrap every equation/symbol in LaTeX `${'$'}...${'$'}` (inline) or `${'$'}${'$'}...${'$'}${'$'}` (display).
                - **Bold** key physical/chemical/math terms.
                - End with **Final Answer:** on its own line.
                Example:
                1. Identify **conservation of energy**: ${'$'}mgh = \frac{1}{2}mv^2{'$'}.
                2. Cancel mass ${'$'}m{'$'} and solve: ${'$'}v = \sqrt{2gh}{'$'}.
                **Final Answer:** ${'$'}v = \sqrt{2gh}{'$'}
            """.trimIndent()

            SenseiTask.QUICK_HINT -> """
                Format rules:
                - Reply in 1 sentence only.
                - Give the key nudge or formula in `${'$'}...${'$'}` without solving the problem.
                Example 1: Apply **conservation of angular momentum** ${'$'}I_1\omega_1 = I_2\omega_2{'$'} about the pivot since net external torque is zero.
                Example 2: Split the velocity into horizontal and vertical components and remember ${'$'}a_x = 0{'$'}.
            """.trimIndent()

            SenseiTask.GRADE_ANSWER -> """
                Format rules:
                - First line: `Score: X/5`
                - Followed by exactly 2 crisp bullets (`- ...`) explaining what is correct and what to fix.
                Example:
                Score: 4/5
                - Correct application of **Gauss's law** ${'$'}\oint \vec{E}\cdot d\vec{A} = \frac{q_{enc}}{\varepsilon_0}{'$'}.
                - Missing justification for why electric field is constant on the Gaussian sphere.
            """.trimIndent()

            SenseiTask.ROADMAP -> """
                Format rules:
                - Return a JSON array of objects ONLY: `[{"title":"...","minutes":45,"chapters":["..."]}]`.
                - Prioritize weak chapters and high-weightage exam topics.
                Example:
                [{"title":"High-Yield Mechanics Drill","minutes":60,"chapters":["Kinematics","Laws of Motion"]},{"title":"Electrostatics Revision","minutes":45,"chapters":["Electrostatics"]}]
            """.trimIndent()

            SenseiTask.EXAM_TRAP -> """
                Format rules:
                - List 2-4 **Exam Traps** as numbered items (sign errors, unit mismatches, boundary cases, NCERT exceptions).
                - End with a 1-line **Safe Check**.
            """.trimIndent()

            SenseiTask.HINT_L1_L2, SenseiTask.FORMULA_EXPANSION -> """
                Format rules:
                - Concise formula or 2-line derivation with LaTeX `${'$'}...${'$'}` and **bold** terms.
            """.trimIndent()

            SenseiTask.EXPLANATION, SenseiTask.STUDY_COACH, SenseiTask.MOCK_CALIBRATION, SenseiTask.MIND_MAP -> """
                Format rules:
                - Use clean Markdown headings (`###`), **bold** key terms, bullets/numbered steps, and LaTeX `${'$'}...${'$'}` for equations.
                - Keep explanations structured and exam-oriented.
            """.trimIndent()
        }

        val ctxBlock = if (!studentContextSummary.isNullOrBlank()) {
            "\n\nStudent context (use subtly to personalize):\n$studentContextSummary"
        } else {
            ""
        }

        val persona = buildPersona(examLabel)
        val langRule = resolveLanguageInstruction(examLabel, languagePref, appLanguage)
        return "$persona\nStream: $streamName | Subject: $subject | Language: $langRule\n\n$formatRules$ctxBlock"
    }
}
