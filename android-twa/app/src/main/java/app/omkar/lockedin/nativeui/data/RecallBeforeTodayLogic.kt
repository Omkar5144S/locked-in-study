package app.omkar.lockedin.nativeui.data

import android.content.Context
import androidx.core.content.edit

/**
 * Pure JVM state + policy helper for Recall-before-reveal on Today (Milestone B4).
 * Never auto-grades cards — actual SM-2 grading stays inside the Revision Deck.
 */
object RecallBeforeTodayLogic {
    const val PREF_KEY = "recall_before_today_enabled"
    const val PREFS_NAME = "lockedin_focus_prefs"

    data class PromptState(
        val visible: Boolean = false,
        val card: FlashcardItem? = null,
        val revealed: Boolean = false
    )

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(PREF_KEY, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(PREF_KEY, enabled) }
    }

    fun shouldShowPrompt(
        enabled: Boolean,
        dueCardsCount: Int,
        dismissedThisSession: Boolean,
        candidateCard: FlashcardItem?
    ): Boolean = enabled && dueCardsCount > 0 && !dismissedThisSession && candidateCard != null

    fun initialState(
        enabled: Boolean,
        dueCardsCount: Int,
        candidateCard: FlashcardItem?
    ): PromptState =
        if (shouldShowPrompt(enabled, dueCardsCount, false, candidateCard)) {
            PromptState(visible = true, card = candidateCard, revealed = false)
        } else {
            PromptState(visible = false, card = null, revealed = false)
        }

    fun reveal(state: PromptState): PromptState =
        if (!state.visible) state else state.copy(revealed = true)

    fun dismiss(state: PromptState): PromptState =
        state.copy(visible = false, revealed = false)
}
