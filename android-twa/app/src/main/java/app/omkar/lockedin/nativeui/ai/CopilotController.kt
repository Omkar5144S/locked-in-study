package app.omkar.lockedin.nativeui.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import app.omkar.lockedin.core.model.CopilotArtifactSummary
import app.omkar.lockedin.core.model.CopilotAvailability
import app.omkar.lockedin.core.model.CopilotContext
import app.omkar.lockedin.core.model.CopilotStateLogic
import app.omkar.lockedin.core.model.CopilotUiState
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CopilotController(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val cache = AiArtifactCache(File(context.cacheDir, "ai_artifacts"))
    private val _state = MutableStateFlow(CopilotUiState())
    val state: StateFlow<CopilotUiState> = _state.asStateFlow()

    fun refreshAvailabilityAndCache(copilotContext: CopilotContext? = null) {
        val cachedCfg = ByokVault.cachedConfig()
        val hasKey = cachedCfg?.isConfigured == true
        val online = isNetworkOnline(context)
        val availability = CopilotStateLogic.resolveAvailability(online, hasKey)
        val cached = cache.listCachedSummaries(limit = 16).map { entry ->
            CopilotArtifactSummary(
                key = entry.key,
                featureLabel = entry.featureLabel,
                title = entry.key.take(18),
                preview = entry.preview,
                cachedAtMs = entry.cachedAtMs
            )
        }
        _state.update { current ->
            current.copy(
                availability = availability,
                context = copilotContext ?: current.context,
                cachedArtifacts = cached
            )
        }
        if (cachedCfg == null) {
            scope.launch {
                val loaded = ByokVault.getConfigAsync(context)
                val updatedAvailability = CopilotStateLogic.resolveAvailability(isNetworkOnline(context), loaded.isConfigured)
                _state.update { current -> current.copy(availability = updatedAvailability) }
            }
        }
    }

    fun open(copilotContext: CopilotContext) {
        refreshAvailabilityAndCache(copilotContext)
        _state.update { it.copy(isOpen = true, errorText = null) }
    }

    fun dismiss() {
        _state.update { it.copy(isOpen = false, isLoading = false) }
    }

    fun toggle(copilotContext: CopilotContext) {
        if (_state.value.isOpen) dismiss() else open(copilotContext)
    }

    fun updateQuery(query: String) {
        _state.update { it.copy(query = query, errorText = null) }
    }

    fun selectArtifact(artifact: CopilotArtifactSummary?) {
        _state.update { it.copy(selectedArtifact = artifact) }
    }

    fun sendPrompt(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        val currentContext = _state.value.context
        refreshAvailabilityAndCache(currentContext)
        _state.update { it.copy(isLoading = true, errorText = null) }
        scope.launch {
            val config = ByokVault.getConfigAsync(context)
            val hasByokKey = config.isConfigured
            val online = isNetworkOnline(context)
            val availability = CopilotStateLogic.resolveAvailability(online, hasByokKey)
            val authUser = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }.getOrNull()
            val route = SenseiRouter.selectRoute(
                hasByokKey = hasByokKey,
                isSignedIn = authUser != null,
                isOnline = online
            )
            if (route == SenseiRouter.Route.OFFLINE_FALLBACK && !CopilotStateLogic.canSendLivePrompt(availability, prompt)) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        availability = availability,
                        errorText = CopilotStateLogic.honestyBanner(availability)
                    )
                }
                return@launch
            }
            if (route == SenseiRouter.Route.FREE_PROXY && authUser != null) {
                val projectId = runCatching {
                    com.google.firebase.FirebaseApp.getInstance().options.projectId.orEmpty()
                }.getOrDefault("")
                val idToken = withContext(Dispatchers.IO) {
                    runCatching {
                        com.google.android.gms.tasks.Tasks.await(authUser.getIdToken(false)).token.orEmpty()
                    }.getOrDefault("")
                }
                val proxyRes = SenseiRouter.callFreeProxy(
                    projectId = projectId,
                    idToken = idToken,
                    prompt = "[Context: ${currentContext.contextBadge()}] $prompt",
                    systemPrompt = "You are Sensei, a concise JEE/NEET study tutor."
                )
                if (proxyRes.ok && proxyRes.text.isNotBlank()) {
                    withContext(Dispatchers.IO) {
                        cache.put(
                            contentId = "${currentContext.destinationRoute}:${prompt.take(80)}",
                            feature = AiArtifactFeature.COPILOT,
                            payload = proxyRes.text
                        )
                    }
                    refreshAvailabilityAndCache(currentContext)
                    _state.update {
                        it.copy(
                            isLoading = false,
                            responseText = proxyRes.text,
                            errorText = null
                        )
                    }
                } else {
                    refreshAvailabilityAndCache(currentContext)
                    _state.update {
                        it.copy(
                            isLoading = false,
                            errorText = proxyRes.errorMessage.ifBlank { "Free AI proxy unavailable." }
                        )
                    }
                }
                return@launch
            }

            val response = withContext(Dispatchers.IO) {
                AiRestClient.solveDoubt(
                    config = config,
                    streamName = "JEE / NEET",
                    subject = currentContext.activeSubject.ifBlank { currentContext.destinationLabel },
                    mode = TutorMode.STEP_BY_STEP,
                    question = "[Context: ${currentContext.contextBadge()}] $prompt",
                    taskHint = TaskHint.DEFAULT_CHAT
                )
            }
            if (response.ok && response.text.isNotBlank()) {
                withContext(Dispatchers.IO) {
                    cache.put(
                        contentId = "${currentContext.destinationRoute}:${prompt.take(80)}",
                        feature = AiArtifactFeature.COPILOT,
                        payload = response.text
                    )
                }
                refreshAvailabilityAndCache(currentContext)
                _state.update {
                    it.copy(
                        isLoading = false,
                        responseText = response.text,
                        errorText = null
                    )
                }
            } else {
                val msg = AiOfflinePolicy.messageFor(
                    response,
                    fallback = response.errorMessage.ifBlank { "Could not reach AI provider." }
                )
                refreshAvailabilityAndCache(currentContext)
                _state.update {
                    it.copy(
                        isLoading = false,
                        errorText = msg
                    )
                }
            }
        }
    }

    private fun isNetworkOnline(ctx: Context): Boolean {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
