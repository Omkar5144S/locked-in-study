package app.omkar.lockedin.nativeui.habits

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import app.omkar.lockedin.nativeui.ai.ByokVault
import app.omkar.lockedin.nativeui.ai.SenseiContextAssembler
import app.omkar.lockedin.nativeui.ai.SenseiRouter
import app.omkar.lockedin.nativeui.ai.TaskHint
import app.omkar.lockedin.nativeui.ai.TutorMode
import app.omkar.lockedin.nativeui.data.ChapterStageStore
import app.omkar.lockedin.nativeui.data.OfflineStateManager
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.focus.MicroRetroRingBufferStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure JVM-testable cache helper for G4 Sensei proactive suggestion.
 */
object SenseiSuggestionCache {
    const val PREFS_NAME = "lockedin_sensei_suggestion_prefs"
    const val KEY_PREFIX = "sensei_suggestion_"

    fun dateKey(nowMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(nowMs))

    fun keyForDate(dateKey: String): String = "$KEY_PREFIX$dateKey"

    fun sanitizeSuggestion(raw: String): String =
        raw.replace('\n', ' ').replace(Regex("\\s+"), " ").trim().trim('"').take(160)
}

/**
 * G4: One-sentence daily suggestion above Today Hub's deterministic focus block.
 * Calls [SenseiContextAssembler] + [SenseiRouter] with [TaskHint.CLASSIFY] (`ModelTier.CHEAP`).
 * Fails silently and returns null when offline / unconfigured / errored.
 */
object SenseiSuggestionEngine {
    private const val TAG = "SenseiSuggestion"
    private const val PROMPT =
        "Based on this context, suggest one thing the user should work on today in one sentence. Keep it under 20 words."

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(SenseiSuggestionCache.PREFS_NAME, Context.MODE_PRIVATE)

    fun getCachedForToday(context: Context, nowMs: Long = System.currentTimeMillis()): String? {
        val key = SenseiSuggestionCache.keyForDate(SenseiSuggestionCache.dateKey(nowMs))
        return prefs(context).getString(key, null)?.takeIf { it.isNotBlank() }
    }

    fun cacheForToday(context: Context, suggestion: String, nowMs: Long = System.currentTimeMillis()) {
        val clean = SenseiSuggestionCache.sanitizeSuggestion(suggestion)
        if (clean.isBlank()) return
        val key = SenseiSuggestionCache.keyForDate(SenseiSuggestionCache.dateKey(nowMs))
        prefs(context).edit { putString(key, clean) }
    }

    suspend fun getOrFetchDailySuggestion(
        context: Context,
        nowMs: Long = System.currentTimeMillis()
    ): String? {
        getCachedForToday(context, nowMs)?.let { return it }

        if (OfflineStateManager.isOffline.value) return null
        val config = ByokVault.getConfig(context)
        val authUser = runCatching {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
        }.getOrNull()
        if (!config.isConfigured && authUser == null) return null

        val contextBlock = runCatching {
            SenseiContextAssembler.assemble(
                chapterStages = ChapterStageStore.getAllStages(context),
                cards = RevisionDeckStore.loadAllDecks(context).flatMap { it.cards },
                retros = MicroRetroRingBufferStore.load(context),
                nowMs = nowMs
            )
        }.getOrDefault("")

        return try {
            val response = SenseiRouter.solveDoubtWithFallback(
                context = context,
                config = config,
                streamName = "Study",
                subject = "General",
                mode = TutorMode.QUICK_FORMULA,
                question = if (contextBlock.isBlank()) PROMPT else "$contextBlock\n\n$PROMPT",
                systemPrompt = "You are Sensei. Reply with one short actionable sentence under 20 words.",
                taskHint = TaskHint.CLASSIFY
            )
            if (response.ok && response.text.isNotBlank()) {
                val clean = SenseiSuggestionCache.sanitizeSuggestion(response.text)
                if (clean.isNotBlank()) {
                    cacheForToday(context, clean, nowMs)
                    clean
                } else null
            } else {
                Log.d(TAG, "skip: ${response.errorMessage}")
                null
            }
        } catch (t: Throwable) {
            Log.d(TAG, "failed: ${t.message}")
            null
        }
    }
}
