package app.omkar.lockedin.nativeui.ai

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.function.Consumer

/** Calls the saved provider only when a BYOK key is present; failures preserve the local prompt. */
object JarvisCheckInPrompt {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @JvmStatic
    fun request(context: Context, subject: String, distractingApp: String, onPrompt: Consumer<String>) {
        val appContext = context.applicationContext
        scope.launch {
            val config = withContext(Dispatchers.IO) { ByokVault.getConfig(appContext) }
            if (!config.isConfigured) return@launch
            val response = AiRestClient.generateJarvisCheckIn(config, subject, distractingApp)
            val prompt = response.text.trim().take(180)
            if (response.ok && prompt.isNotBlank()) onPrompt.accept(prompt)
        }
    }
}
