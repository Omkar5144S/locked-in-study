package app.omkar.lockedin.nativeui.ui.ai.lesson

import android.content.Context
import app.omkar.lockedin.nativeui.ai.AiOfflinePolicy
import app.omkar.lockedin.nativeui.ai.AiRestClient
import app.omkar.lockedin.nativeui.ai.ByokVault

/**
 * BYOK/offline gating for the 2-pass guided lesson.
 * Returns validated raw JSON so [LessonStateMachine] stays the single source of truth.
 * One bounded repair retry for providers without JSON mode. Never fabricates output.
 */
object LessonRepository {
    private const val NO_KEY = "No BYOK key configured. Open Settings -> AI Key / BYOK to add one."

    suspend fun plan(context: Context, session: LessonSession, stream: String = "JEE"): Result<String> {
        val config = ByokVault.getConfigAsync(context)
        if (!config.isConfigured) return Result.failure(IllegalStateException(NO_KEY))
        val user = LessonPrompts.planUser(
            mode = session.mode,
            subject = session.subject,
            stream = stream,
            question = session.question,
            level = "unknown"
        )
        return callValidated(config, LessonPrompts.PLAN_SYSTEM, user) { raw ->
            LessonSchema.parsePlan(raw) != null
        }
    }

    suspend fun teach(
        context: Context,
        session: LessonSession,
        attempt: String,
        interrupt: String
    ): Result<String> {
        val config = ByokVault.getConfigAsync(context)
        if (!config.isConfigured) return Result.failure(IllegalStateException(NO_KEY))
        val user = LessonPrompts.teachUser(session, attempt, interrupt)
        return callValidated(config, LessonPrompts.TEACH_SYSTEM, user) { raw ->
            LessonSchema.parseTeach(raw) != null
        }
    }

    private suspend fun callValidated(
        config: app.omkar.lockedin.nativeui.ai.ByokConfig,
        system: String,
        user: String,
        validate: (String) -> Boolean
    ): Result<String> {
        val first = AiRestClient.generateStructuredJson(config, system, user)
        if (!first.ok) {
            return Result.failure(IllegalStateException(AiOfflinePolicy.messageFor(first)))
        }
        val raw1 = first.text ?: return Result.failure(IllegalStateException("Empty AI response"))
        if (validate(raw1)) return Result.success(raw1)
        // Providers without JSON mode: exactly one repair retry, then honest failure.
        val second = AiRestClient.generateStructuredJson(config, system, user + LessonPrompts.REPAIR_SUFFIX)
        if (!second.ok) {
            return Result.failure(IllegalStateException(AiOfflinePolicy.messageFor(second)))
        }
        val raw2 = second.text ?: return Result.failure(IllegalStateException("Empty AI response"))
        return if (validate(raw2)) Result.success(raw2)
        else Result.failure(IllegalStateException("AI returned invalid lesson JSON"))
    }
}
