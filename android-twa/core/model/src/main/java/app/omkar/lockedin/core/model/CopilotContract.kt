package app.omkar.lockedin.core.model

enum class CopilotAvailability {
    ONLINE_BYOK,
    OFFLINE_CACHED_ONLY,
    NO_KEY_CACHED_ONLY
}

data class CopilotContext(
    val destinationRoute: String,
    val destinationLabel: String,
    val activeSubject: String = "",
    val activeTopic: String = "",
    val isFocusing: Boolean = false
) {
    fun contextBadge(): String {
        val parts = buildList {
            add(destinationLabel)
            if (activeSubject.isNotBlank()) add(activeSubject.trim())
            if (activeTopic.isNotBlank()) add(activeTopic.trim().take(28))
        }
        return parts.joinToString(" • ")
    }
}

data class CopilotQuickAction(
    val id: String,
    val label: String,
    val promptTemplate: String
)

data class CopilotArtifactSummary(
    val key: String,
    val featureLabel: String,
    val title: String,
    val preview: String,
    val cachedAtMs: Long
)

data class CopilotUiState(
    val isOpen: Boolean = false,
    val availability: CopilotAvailability = CopilotAvailability.NO_KEY_CACHED_ONLY,
    val context: CopilotContext = CopilotContext("focus", "Focus"),
    val query: String = "",
    val isLoading: Boolean = false,
    val responseText: String? = null,
    val errorText: String? = null,
    val cachedArtifacts: List<CopilotArtifactSummary> = emptyList(),
    val selectedArtifact: CopilotArtifactSummary? = null
)

/**
 * Pure JVM state & honesty rules for the omnipresent AI Copilot.
 * Never fabricates AI output when offline or missing a BYOK key.
 */
object CopilotStateLogic {
    fun resolveAvailability(isOnline: Boolean, hasByokKey: Boolean): CopilotAvailability = when {
        !hasByokKey -> CopilotAvailability.NO_KEY_CACHED_ONLY
        !isOnline -> CopilotAvailability.OFFLINE_CACHED_ONLY
        else -> CopilotAvailability.ONLINE_BYOK
    }

    fun honestyBanner(availability: CopilotAvailability): String = when (availability) {
        CopilotAvailability.ONLINE_BYOK ->
            "BYOK Gemini ready • Responses are cached locally for offline review."
        CopilotAvailability.OFFLINE_CACHED_ONLY ->
            "Offline • Live AI paused. Browsing cached study artifacts only."
        CopilotAvailability.NO_KEY_CACHED_ONLY ->
            "No BYOK key set • Add a free Gemini key in Settings, or browse cached artifacts."
    }

    fun canSendLivePrompt(availability: CopilotAvailability, query: String): Boolean =
        availability == CopilotAvailability.ONLINE_BYOK && query.trim().isNotEmpty()

    fun quickActionsFor(context: CopilotContext): List<CopilotQuickAction> {
        val topicHint = context.activeTopic.ifBlank { context.activeSubject.ifBlank { "my current topic" } }
        return when (context.destinationRoute) {
            "notes" -> listOf(
                CopilotQuickAction("summarize", "Summarize note", "Summarize key formulas and concepts for $topicHint in 5 bullets."),
                CopilotQuickAction("feynman", "Feynman check", "Give me 1 Feynman recall question to test my understanding of $topicHint."),
                CopilotQuickAction("flashcards", "3 Flashcards", "Create 3 concise Q/A flashcards for $topicHint.")
            )
            "study" -> listOf(
                CopilotQuickAction("solve_hint", "Step-by-step hint", "Give a Socratic hint without spoiling the final answer for $topicHint."),
                CopilotQuickAction("trap", "Common JEE/NEET traps", "List 3 common exam traps students make in $topicHint."),
                CopilotQuickAction("formula", "Formula sheet", "List high-yield formulas for $topicHint.")
            )
            "rooms" -> listOf(
                CopilotQuickAction("sprint_plan", "25m Sprint plan", "Suggest a crisp 25-minute silent study sprint plan for $topicHint."),
                CopilotQuickAction("checkin", "Pod check-in", "Summarize what I should review before my next pod check-in on $topicHint.")
            )
            "insights" -> listOf(
                CopilotQuickAction("repair", "Weak-chapter repair", "Suggest a 3-step repair plan for my weak areas in $topicHint."),
                CopilotQuickAction("audit", "Pace audit", "How can I reduce silly mistakes and improve accuracy in $topicHint?")
            )
            else -> listOf(
                CopilotQuickAction("next_25m", "Plan next 25m", "Give me a focused 25-minute study plan for $topicHint."),
                CopilotQuickAction("concept_check", "Quick recall", "Ask me 2 rapid-fire recall questions on $topicHint.")
            )
        }
    }
}
