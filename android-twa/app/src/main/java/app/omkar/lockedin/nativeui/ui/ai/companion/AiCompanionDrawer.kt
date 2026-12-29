package app.omkar.lockedin.nativeui.ui.ai.companion

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.R
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ai.AiOfflinePolicy
import app.omkar.lockedin.nativeui.ai.AiRestClient
import app.omkar.lockedin.nativeui.ai.ByokVault
import app.omkar.lockedin.nativeui.data.StudyVideo
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ai.AiArtifactCache
import app.omkar.lockedin.nativeui.ai.AiArtifactFeature
import app.omkar.lockedin.nativeui.ai.AiUiState
import app.omkar.lockedin.nativeui.ai.AiUiStateLogic
import app.omkar.lockedin.nativeui.ui.theme.GeometricFocusOrb
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInColors
import app.omkar.lockedin.nativeui.ui.theme.rememberMotionDurationScale
import app.omkar.lockedin.nativeui.ui.theme.tabular
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import java.io.File
import kotlin.math.roundToInt
import androidx.compose.material3.TextButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.core.content.edit

private enum class CompanionSubTab(val label: String) {
    ROADMAP("Roadmap"),
    WHITEBOARD("Whiteboard"),
    MIND_MAP("Mind-Map")
}

private object CompanionRoadmapStore {
    private const val PREFS = "lockedin_ai_companion_prefs"

    fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun loadCompleted(prefs: SharedPreferences, videoId: String): Set<String> =
        prefs.getStringSet("done_$videoId", emptySet())?.toSet() ?: emptySet()

    fun saveCompleted(prefs: SharedPreferences, videoId: String, ids: Set<String>) {
        prefs.edit { putStringSet("done_$videoId", ids) }
    }

    fun loadDynamicRoadmapJson(prefs: SharedPreferences, videoId: String): String? =
        prefs.getString("dynamic_roadmap_$videoId", null)?.takeIf { it.isNotBlank() }

    fun saveDynamicRoadmapJson(prefs: SharedPreferences, videoId: String, rawJson: String) {
        if (rawJson.isNotBlank()) {
            prefs.edit { putString("dynamic_roadmap_$videoId", rawJson) }
        }
    }

    fun loadDynamicWhiteboardJson(prefs: SharedPreferences, videoId: String): String? =
        prefs.getString("dynamic_whiteboard_$videoId", null)?.takeIf { it.isNotBlank() }

    fun saveDynamicWhiteboardJson(prefs: SharedPreferences, videoId: String, rawJson: String) {
        if (rawJson.isNotBlank()) {
            prefs.edit { putString("dynamic_whiteboard_$videoId", rawJson) }
        }
    }
}

/**
 * Integrated Split-Study AI Guide drawer combining Pillar 2 (Socratic & Feynman
 * Interactive Whiteboard with 1-attempt Hint/Reveal escape hatch) and Pillar 3
 * (Smart Long-Video Cutter & Study Roadmap with one-tap timestamp seek).
 */
@Composable
fun AiCompanionDrawer(
    video: StudyVideo,
    onSeek: (Float) -> Unit,
    onCompanionSignal: (CompanionZone, CompanionMood, String?) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier,
    currentSecond: Float = 0f,
    isVideoPlaying: Boolean = false
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    val prefs = remember(context) { CompanionRoadmapStore.prefs(context) }
    val artifactCache = remember(context) { AiArtifactCache(File(context.filesDir, "ai_artifact_cache")) }
    val contentKey = remember(video.id, video.title) { "${video.id}|${video.title}" }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val motionScale = rememberMotionDurationScale()
    val reducedMotion = motionScale == 0f

    val lectureTags = remember(video.chapter, video.channelName) {
        listOfNotNull(
            video.chapter.takeIf { it.isNotBlank() },
            video.channelName.takeIf { it.isNotBlank() }
        )
    }
    var subTab by remember(video.id) { mutableStateOf(CompanionSubTab.ROADMAP) }
    val safeDuration = if (video.durationSec > 0) video.durationSec else 3600
    var roadmap by remember(video.id, video.title, video.subject, video.durationSec, lectureTags) {
        mutableStateOf(
            (artifactCache.get(contentKey, AiArtifactFeature.ROADMAP)
                ?: CompanionRoadmapStore.loadDynamicRoadmapJson(prefs, video.id))?.let { cachedJson ->
                VideoRoadmapPlanner.parseDynamicRoadmapJson(
                    rawJson = cachedJson,
                    videoId = video.id,
                    title = video.title,
                    subject = video.subject,
                    durationSec = safeDuration,
                    tags = lectureTags
                )
            }
        )
    }
    var completedIds by remember(video.id) {
        mutableStateOf(CompanionRoadmapStore.loadCompleted(prefs, video.id))
    }

    var deck by remember(video.id, video.title, video.subject, lectureTags) {
        mutableStateOf(
            (artifactCache.get(contentKey, AiArtifactFeature.WHITEBOARD)
                ?: CompanionRoadmapStore.loadDynamicWhiteboardJson(prefs, video.id))?.let { cachedJson ->
                SocraticWhiteboardEngine.parseDynamicWhiteboardJson(
                    rawJson = cachedJson,
                    title = video.title,
                    subject = video.subject,
                    tags = lectureTags
                )
            }
        )
    }
    var mindMap by remember(video.id, video.title, video.subject) {
        mutableStateOf(
            artifactCache.get(contentKey, AiArtifactFeature.MIND_MAP)?.let { cachedJson ->
                MindMapParser.parseDynamicMindMapJson(
                    rawJson = cachedJson,
                    title = video.title,
                    subject = video.subject
                )
            }
        )
    }
    var selectedMindMapNode by remember(video.id, mindMap) {
        mutableStateOf(mindMap?.nodes?.firstOrNull())
    }
    var isGeneratingMindMap by remember(video.id) { mutableStateOf(false) }
    var mindMapError by remember(video.id) { mutableStateOf<String?>(null) }
    var streamedExplanation by remember(video.id) { mutableStateOf("") }
    var isStreamingExplanation by remember(video.id) { mutableStateOf(false) }
    var stepIndex by remember(video.id) { mutableIntStateOf(0) }
    var stepStates by remember(video.id, deck?.id) {
        mutableStateOf(deck?.steps?.map { SocraticStepState() }.orEmpty())
    }
    var draftAnswer by remember(video.id, deck?.id, stepIndex) {
        mutableStateOf(stepStates.getOrNull(stepIndex)?.lastAnswer.orEmpty())
    }
    var doubtInput by remember(video.id) { mutableStateOf("") }
    var isGeneratingBoard by remember(video.id) { mutableStateOf(false) }
    var isGeneratingRoadmap by remember(video.id) { mutableStateOf(false) }
    var roadmapJob by remember(video.id) { mutableStateOf<Job?>(null) }
    var mindMapJob by remember(video.id) { mutableStateOf<Job?>(null) }
    var roadmapProgressText by remember(video.id) { mutableStateOf<String?>(null) }
    var expandedBlockIds by remember(video.id) { mutableStateOf<Set<String>>(emptySet()) }
    var spatialTeachingActive by remember(video.id) { mutableStateOf(false) }
    var aiError by remember(video.id) { mutableStateOf<String?>(null) }
    var roadmapError by remember(video.id) { mutableStateOf<String?>(null) }
    var lastSuccessfulDeck by remember(video.id) { mutableStateOf<WhiteboardDeck?>(null) }
    val cachedByok by ByokVault.configFlow.collectAsState()
    LaunchedEffect(context) { ByokVault.getConfigAsync(context) }

    fun generateRoadmap() {
        if (isGeneratingRoadmap) return
        val byok = cachedByok ?: app.omkar.lockedin.nativeui.ai.ByokConfig(isEncrypted = false)
        if (!byok.isConfigured) {
            // I-1: Instant offline/timestamp fallback when no API key is configured.
            roadmap = VideoRoadmapPlanner.parseChaptersFromText(
                text = video.title,
                videoId = video.id,
                title = video.title,
                subject = video.subject,
                durationSec = safeDuration,
                tags = lectureTags
            ) ?: VideoRoadmapPlanner.buildRoadmap(
                videoId = video.id,
                title = video.title,
                subject = video.subject,
                durationSec = safeDuration,
                tags = lectureTags
            )
            roadmapError = "Offline roadmap shown. Add API key in Settings for AI chapters."
            return
        }
        isGeneratingRoadmap = true
        roadmapError = null
        roadmapProgressText = null
        val job = scope.launch {
            try {
                // I-1: For long videos (>90 min), progressively load 30-min chunks (maxOutputTokens=300).
                if (safeDuration > 5400) {
                    val ranges = VideoRoadmapPlanner.segmentRanges(safeDuration, chunkMinutes = 30)
                    val initialBatches = ranges.take(6) // 2-3h immediate progressive load, cap API calls
                    val accumulated = mutableListOf<RoadmapBlock>()
                    var lastSummary = ""
                    var anyAiOk = false
                    for ((idx, range) in initialBatches.withIndex()) {
                        roadmapProgressText = "Chunk ${idx + 1}/${initialBatches.size} (${VideoRoadmapPlanner.formatTimestamp(range.first)})..."
                        val (sys, usr) = AiCompanionDynamicPrompts.roadmapChunkPrompt(
                            videoId = video.id,
                            title = video.title,
                            subject = video.subject,
                            rangeStartSec = range.first,
                            rangeEndSec = range.second,
                            partOffset = accumulated.size
                        )
                        val res = AiRestClient.generateStructuredJson(byok, sys, usr, maxOutputTokens = 300)
                        if (res.ok) {
                            val parsed = VideoRoadmapPlanner.parseDynamicRoadmapJson(
                                rawJson = res.text,
                                videoId = video.id,
                                title = video.title,
                                subject = video.subject,
                                durationSec = safeDuration,
                                tags = lectureTags
                            )
                            if (parsed != null && parsed.blocks.isNotEmpty()) {
                                anyAiOk = true
                                lastSummary = parsed.summary
                                accumulated += parsed.blocks
                                roadmap = StudyRoadmap(
                                    videoId = video.id,
                                    title = video.title,
                                    subject = parsed.subject,
                                    durationSec = safeDuration,
                                    blocks = accumulated.toList(),
                                    source = "gemini",
                                    summary = lastSummary.ifBlank { "Progressive AI roadmap" }
                                )
                            }
                        }
                    }
                    // Append remaining offline slots for ultra-long 4h-14h videos so timeline is 100% covered.
                    if (ranges.size > initialBatches.size) {
                        val rest = ranges.drop(initialBatches.size)
                        rest.forEachIndexed { rIdx, (start, end) ->
                            val part = initialBatches.size + rIdx + 1
                            accumulated += RoadmapBlock(
                                id = "${video.id}_slot_$part",
                                type = RoadmapBlockType.VIDEO_CHUNK,
                                partNumber = part,
                                title = "Part $part: ${VideoRoadmapPlanner.formatTimestamp(start)} segment",
                                rangeLabel = "${VideoRoadmapPlanner.formatTimestamp(start)} – ${VideoRoadmapPlanner.formatTimestamp(end)}",
                                startSec = start,
                                endSec = end,
                                focusHint = "Jump to ${VideoRoadmapPlanner.formatTimestamp(start)} to continue."
                            )
                        }
                    }
                    if (anyAiOk && accumulated.isNotEmpty()) {
                        roadmap = StudyRoadmap(
                            videoId = video.id,
                            title = video.title,
                            subject = video.subject,
                            durationSec = safeDuration,
                            blocks = accumulated.toList(),
                            source = "gemini",
                            summary = lastSummary.ifBlank { "Long-video roadmap (${accumulated.size} blocks)" }
                        )
                    } else {
                        roadmap = VideoRoadmapPlanner.buildRoadmap(video.id, video.title, video.subject, safeDuration, lectureTags)
                        roadmapError = "AI unavailable — showing segmented offline roadmap."
                    }
                } else {
                    val (sys, usr) = AiCompanionDynamicPrompts.roadmapPrompt(
                        videoId = video.id,
                        title = video.title,
                        channel = video.channelName,
                        subject = video.subject,
                        durationSec = safeDuration,
                        currentSec = currentSecond.roundToInt(),
                        examTarget = "JEE / NEET",
                        weakSubjects = emptyList()
                    )
                    val res = AiRestClient.generateStructuredJson(byok, sys, usr, maxOutputTokens = 350)
                    if (res.ok) {
                        val parsed = VideoRoadmapPlanner.parseDynamicRoadmapJson(
                            rawJson = res.text,
                            videoId = video.id,
                            title = video.title,
                            subject = video.subject,
                            durationSec = safeDuration,
                            tags = lectureTags
                        )
                        if (parsed != null) {
                            artifactCache.put(contentKey, AiArtifactFeature.ROADMAP, res.text)
                            CompanionRoadmapStore.saveDynamicRoadmapJson(prefs, video.id, res.text)
                            roadmap = parsed
                        } else {
                            roadmap = VideoRoadmapPlanner.buildRoadmap(video.id, video.title, video.subject, safeDuration, lectureTags)
                            roadmapError = "Could not parse AI roadmap — offline fallback shown."
                        }
                    } else {
                        roadmap = VideoRoadmapPlanner.buildRoadmap(video.id, video.title, video.subject, safeDuration, lectureTags)
                        roadmapError = AiOfflinePolicy.messageFor(res, fallback = "Request failed — offline roadmap shown.")
                    }
                }
            } catch (_: CancellationException) {
                roadmapError = null
            } finally {
                isGeneratingRoadmap = false
                roadmapProgressText = null
                roadmapJob = null
            }
        }
        roadmapJob = job
    }

    fun generateMindMap() {
        if (isGeneratingMindMap) return
        val byok = cachedByok ?: app.omkar.lockedin.nativeui.ai.ByokConfig(isEncrypted = false)
        if (!byok.isConfigured) {
            mindMap = MindMapParser.fallbackOutline("", video.title, video.subject)
            mindMapError = "Offline outline shown. Add API key in Settings for AI Mind-Map."
            return
        }
        isGeneratingMindMap = true
        mindMapError = null
        val job = scope.launch {
            try {
                val sys = "You are a concise study architect. Return ONLY valid JSON with keys: title, subject, nodes (array of {id, label, summary, timestampSec, x, y} with x,y in 0.1..0.9), edges (array of {fromId, toId, label})."
                val usr = "Create a 5-7 node concept mind-map for lecture \"${video.title}\" (${video.subject}). Include realistic timestampSec values within 0..$safeDuration."
                val res = AiRestClient.generateStructuredJson(byok, sys, usr, maxOutputTokens = 450)
                if (res.ok) {
                    val parsed = MindMapParser.parseDynamicMindMapJson(res.text, video.title, video.subject)
                        ?: MindMapParser.fallbackOutline(res.text, video.title, video.subject)
                    if (parsed.source == "gemini") {
                        artifactCache.put(contentKey, AiArtifactFeature.MIND_MAP, res.text)
                    } else {
                        mindMapError = "AI returned malformed JSON — outline fallback shown."
                    }
                    mindMap = parsed
                    selectedMindMapNode = parsed.nodes.firstOrNull()
                } else {
                    mindMap = MindMapParser.fallbackOutline("", video.title, video.subject)
                    mindMapError = AiOfflinePolicy.messageFor(res, fallback = "Request failed — outline fallback shown.")
                }
            } catch (_: CancellationException) {
                mindMapError = null
            } finally {
                isGeneratingMindMap = false
                mindMapJob = null
            }
        }
        mindMapJob = job
    }

    fun streamActiveNodeExplanation(nodeLabel: String, nodeSummary: String) {
        if (isStreamingExplanation) return
        val byok = cachedByok ?: app.omkar.lockedin.nativeui.ai.ByokConfig(isEncrypted = false)
        if (!byok.isConfigured) return
        isStreamingExplanation = true
        streamedExplanation = ""
        spatialTeachingActive = true
        scope.launch {
            try {
                val sys = "You are a concise Socratic tutor. Explain this single concept node in 3-4 crisp sentences with key formula/insight."
                val usr = "Lecture: \"${video.title}\" (${video.subject}). Node: $nodeLabel. Context: $nodeSummary"
                val res = AiRestClient.streamExplanation(byok, sys, usr, maxOutputTokens = 400) { delta ->
                    streamedExplanation += delta
                }
                if (res.ok && streamedExplanation.isBlank()) {
                    // Non-streaming provider returned full text at once
                    streamedExplanation = res.text
                } else if (!res.ok) {
                    streamedExplanation = AiOfflinePolicy.messageFor(res, fallback = "Could not stream explanation.")
                }
            } catch (_: CancellationException) {
                // Ignore cancellation
            } finally {
                isStreamingExplanation = false
            }
        }
    }

    fun generateWhiteboard() {
        if (isGeneratingBoard) return
        val byok = cachedByok ?: app.omkar.lockedin.nativeui.ai.ByokConfig(isEncrypted = false)
        if (!byok.isConfigured) {
            aiError = "Add your API key in Settings"
            return
        }
        isGeneratingBoard = true
        aiError = null
        scope.launch {
            try {
                val (sys, usr) = AiCompanionDynamicPrompts.whiteboardPrompt(
                    title = video.title,
                    channel = video.channelName,
                    subject = video.subject,
                    currentSec = currentSecond.roundToInt(),
                    examTarget = "JEE / NEET",
                    weakSubjects = emptyList(),
                    doubtText = doubtInput
                )
                val res = AiRestClient.generateStructuredJson(byok, sys, usr, maxOutputTokens = 1400)
                if (res.ok) {
                    val parsed = SocraticWhiteboardEngine.parseDynamicWhiteboardJson(
                        rawJson = res.text,
                        title = video.title,
                        subject = video.subject,
                        tags = lectureTags
                    )
                    if (parsed != null) {
                        artifactCache.put(contentKey, AiArtifactFeature.WHITEBOARD, res.text)
                        lastSuccessfulDeck = parsed
                        deck = parsed
                        stepIndex = 0
                    } else {
                        aiError = "Request failed."
                    }
                } else {
                    aiError = AiOfflinePolicy.messageFor(res, fallback = "Request failed.")
                    lastSuccessfulDeck?.let { deck = it }
                }
            } catch (_: CancellationException) {
                aiError = null
            } finally {
                isGeneratingBoard = false
            }
        }
    }

    LaunchedEffect(isVideoPlaying) {
        if (isVideoPlaying) {
            spatialTeachingActive = false
        }
    }

    LaunchedEffect(video.id) {
        if (roadmap == null) {
            generateRoadmap()
        }
    }

    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var containerRootOffset by remember { mutableStateOf(Offset.Zero) }
    var anchorOffsetInContainer by remember { mutableStateOf(Offset.Zero) }
    var anchorSize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = modifier.onGloballyPositioned { coords ->
            containerSize = coords.size
            containerRootOffset = coords.positionInRoot()
        }
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(Dimens.space2)
        ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CompanionSubTab.entries.forEach { tab ->
                val selected = subTab == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) LockedInColors.Sky600 else palette.elevated)
                        .clickable {
                            subTab = tab
                            if (tab == CompanionSubTab.WHITEBOARD) {
                                onCompanionSignal(CompanionZone.WHITEBOARD_STEP, CompanionMood.EXPLAINING, null)
                            } else {
                                onCompanionSignal(CompanionZone.ROADMAP_NEXT, CompanionMood.ROADMAP, null)
                            }
                        }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.White else palette.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        if (subTab == CompanionSubTab.ROADMAP) {
            val currentRoadmap = roadmap
            if (currentRoadmap == null) {
                val hasKey = cachedByok?.isConfigured == true
                Column(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    HonestAiEmptyCard(
                        title = if (isGeneratingRoadmap) "Generating AI Roadmap..." else "AI Lecture Roadmap",
                        message = when {
                            isGeneratingRoadmap -> roadmapProgressText ?: "Building timestamped checkpoints with Gemini..."
                            !hasKey -> "Add your Gemini/AI API key in Settings → AI Key / BYOK to generate a live roadmap for this lecture."
                            else -> roadmapError ?: "Needs internet to generate AI Roadmap. Cached roadmaps stay available offline."
                        },
                        isLoading = isGeneratingRoadmap,
                        showRetry = hasKey && !isGeneratingRoadmap,
                        onRetry = { generateRoadmap() },
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                    if (isGeneratingRoadmap) {
                        TextButton(onClick = {
                            roadmapJob?.cancel()
                            roadmapJob = null
                            isGeneratingRoadmap = false
                            roadmapProgressText = null
                        }) {
                            Text("Cancel", color = palette.textSecondary)
                        }
                    }
                }
            } else {
            val summary = VideoRoadmapPlanner.summarizeProgress(currentRoadmap, completedIds)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(palette.elevated)
                    .padding(Dimens.space2),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GeometricFocusOrb(size = 22.dp, active = summary.doneCount > 0)
                        Text(
                            text = "${currentRoadmap.subject} Roadmap",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        SourceStatusBadge(isGeminiLive = currentRoadmap.source == "gemini")
                    }
                    Text(
                        text = "${summary.doneCount}/${summary.totalCount} (${summary.percent}%)",
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = LockedInColors.Emerald400,
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { summary.percent / 100f },
                    modifier = Modifier.fillMaxWidth().height(5.dp),
                    color = LockedInColors.Emerald400,
                    trackColor = palette.border
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(currentRoadmap.blocks, key = { it.id }) { block ->
                    val done = block.id in completedIds
                    val isRecall = block.type == RoadmapBlockType.ACTIVE_RECALL
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(if (isRecall) LockedInColors.Amber400.copy(alpha = 0.13f) else palette.elevated)
                            .border(
                                1.dp,
                                if (done) LockedInColors.Emerald400 else if (isRecall) LockedInColors.Amber400.copy(alpha = 0.40f) else palette.border,
                                RoundedCornerShape(Dimens.radiusSm)
                            )
                            .padding(8.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Checkbox(
                            checked = done,
                            onCheckedChange = { checked ->
                                val next = if (checked) completedIds + block.id else completedIds - block.id
                                completedIds = next
                                CompanionRoadmapStore.saveCompleted(prefs, video.id, next)
                                if (checked) {
                                    onCompanionSignal(
                                        CompanionZone.ROADMAP_NEXT,
                                        CompanionMood.CELEBRATING,
                                        "Shabash! ${block.rangeLabel} block locked in!"
                                    )
                                }
                            }
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = block.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "${block.rangeLabel} · ${block.focusHint}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (!isRecall) {
                                    OutlinedButton(
                                        onClick = {
                                            onSeek(block.startSec.toFloat())
                                            onCompanionSignal(
                                                CompanionZone.VIDEO_PAUSE,
                                                CompanionMood.EXPLAINING,
                                                "Jumped to ${VideoRoadmapPlanner.formatTimestamp(block.startSec)}!"
                                            )
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(stringResource(R.string.companion_jump_sec, VideoRoadmapPlanner.formatTimestamp(block.startSec)), style = MaterialTheme.typography.labelSmall)
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = {
                                            subTab = CompanionSubTab.WHITEBOARD
                                            onCompanionSignal(CompanionZone.RECALL_GATE, CompanionMood.THINKING, null)
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(stringResource(R.string.companion_open_feynman), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
        } else if (subTab == CompanionSubTab.MIND_MAP) {
            val currentMap = mindMap
            val hasKey = cachedByok?.isConfigured == true
            if (currentMap == null) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(Dimens.space3),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
                ) {
                    GeometricFocusOrb(size = 28.dp, active = isGeneratingMindMap)
                    Text(
                        text = if (isGeneratingMindMap) "Generating Mind-Map..." else "AI Concept Mind-Map",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = when {
                            isGeneratingMindMap -> "Mapping key concepts, edges, and timestamps with Gemini..."
                            !hasKey -> "Add your Gemini/AI API key in Settings -> AI Key / BYOK to generate a live Mind-Map."
                            else -> mindMapError ?: "Tap Generate to build an interactive concept Mind-Map."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    if (isGeneratingMindMap) {
                        TextButton(onClick = {
                            mindMapJob?.cancel()
                            mindMapJob = null
                            isGeneratingMindMap = false
                        }) {
                            Text("Cancel", color = palette.textSecondary)
                        }
                    } else if (hasKey) {
                        Button(onClick = { generateMindMap() }) {
                            Text("Generate Mind-Map")
                        }
                    }
                }
            } else {
                MindMapPanel(
                    graph = currentMap,
                    selectedNode = selectedMindMapNode,
                    onSelectNode = { selectedMindMapNode = it },
                    onJumpToTimestamp = { sec -> onSeek(sec.toFloat()) },
                    onRegenerate = { generateMindMap() },
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }
        } else {
            val currentDeck = deck
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Dimens.space2)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = doubtInput,
                        onValueChange = { doubtInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.companion_ask_moment_placeholder),
                                maxLines = 2
                            )
                        },
                        maxLines = 2
                    )
                    Button(
                        enabled = !isGeneratingBoard,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            spatialTeachingActive = true
                            onCompanionSignal(CompanionZone.WHITEBOARD_STEP, CompanionMood.EXPLAINING, null)
                            generateWhiteboard()
                        }
                    ) {
                        Text(
                            text = if (isGeneratingBoard) "Generating..." else "Explain This Moment",
                            maxLines = 1
                        )
                    }
                }

                if (currentDeck == null || currentDeck.steps.isEmpty()) {
                    val hasKey = cachedByok?.isConfigured == true
                    HonestAiEmptyCard(
                        title = if (isGeneratingBoard) "Generating Whiteboard..." else "Socratic Whiteboard",
                        message = when {
                            isGeneratingBoard -> "Building a step-by-step explanation for this moment..."
                            !hasKey -> "Add your Gemini/AI API key in Settings → AI Key / BYOK to generate a Socratic whiteboard."
                            aiError != null -> aiError!!
                            else -> "Enter a doubt or tap Explain This Moment to generate a live Socratic whiteboard."
                        },
                        isLoading = isGeneratingBoard,
                        showRetry = hasKey && !isGeneratingBoard && aiError != null,
                        onRetry = { generateWhiteboard() },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                val safeIdx = stepIndex.coerceIn(0, currentDeck.steps.lastIndex)
                val step = currentDeck.steps[safeIdx]
                val st = stepStates.getOrElse(safeIdx) { SocraticStepState() }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${step.badge} (${safeIdx + 1}/${currentDeck.steps.size})",
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = LockedInColors.Sky400,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SourceStatusBadge(isGeminiLive = currentDeck.source == "gemini")
                        Text(
                            text = currentDeck.subject,
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberStreak,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    modifier = Modifier.onGloballyPositioned { coords ->
                        anchorOffsetInContainer = coords.positionInRoot() - containerRootOffset
                        anchorSize = coords.size
                    }
                )

                // Labeled Visual Diagram Canvas (strictly non-empty nodes)
                val detectedSubject = remember(currentDeck.title, currentDeck.subject, lectureTags) {
                    SubjectDetector.detect(currentDeck.title, currentDeck.subject, lectureTags)
                }
                val validatedNodes = remember(step.diagramNodes, detectedSubject) {
                    SocraticWhiteboardEngine.validateDiagramNodes(step.diagramNodes, detectedSubject)
                }
                WhiteboardDiagramCanvas(
                    kind = step.diagramKind,
                    nodes = validatedNodes,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(LockedInColors.TranslucentBlue90016)
                        .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                )

                // Formula callout
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(LockedInColors.Sky400.copy(alpha = 0.12f))
                        .border(1.dp, LockedInColors.Sky400.copy(alpha = 0.30f), RoundedCornerShape(Dimens.radiusSm))
                        .padding(8.dp)
                ) {
                    Text(
                        text = step.formula,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        color = LockedInColors.Sky100
                    )
                }

                Text(
                    text = step.callout,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )

                // Active-Recall Gate
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(LockedInColors.Indigo500.copy(alpha = 0.12f))
                        .border(1.dp, app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright.copy(alpha = 0.33f), RoundedCornerShape(Dimens.radiusSm))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Active-Recall Gate",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = LockedInColors.Indigo200
                    )
                    Text(
                        text = step.gate.prompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary
                    )
                    OutlinedTextField(
                        value = draftAnswer,
                        onValueChange = { draftAnswer = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.companion_explain_1line_placeholder)) },
                        maxLines = 2
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = {
                                val (updated, result) = SocraticWhiteboardEngine.submitAttempt(st, step.gate, draftAnswer)
                                stepStates = stepStates.toMutableList().apply { set(stepIndex, updated) }
                                if (result.passed) {
                                    onCompanionSignal(CompanionZone.WHITEBOARD_STEP, CompanionMood.CELEBRATING, null)
                                } else {
                                    onCompanionSignal(CompanionZone.RECALL_GATE, CompanionMood.HINT, null)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.companion_check))
                        }
                        if (st.escapeHatchReady) {
                            OutlinedButton(
                                onClick = {
                                    val updated = SocraticWhiteboardEngine.unlockHint(st)
                                    stepStates = stepStates.toMutableList().apply { set(stepIndex, updated) }
                                }
                            ) {
                                Text(stringResource(R.string.companion_hint))
                            }
                        }
                    }

                    if (st.feedback.isNotBlank()) {
                        Text(
                            text = st.feedback,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (st.unlocked) LockedInColors.TranslucentTeal400 else LockedInColors.Amber200
                        )
                    }
                    if (st.hintShown) {
                        Text(
                            text = "Hint: ${step.gate.hint}",
                            style = MaterialTheme.typography.bodySmall,
                            color = LockedInColors.Amber200
                        )
                    }
                    if (st.revealed) {
                        Text(
                            text = "Answer: ${step.gate.revealAnswer}",
                            style = MaterialTheme.typography.bodySmall,
                            color = LockedInColors.Emerald200
                        )
                    }
                    if (st.escapeHatchReady) {
                        OutlinedButton(
                            onClick = {
                                val updated = SocraticWhiteboardEngine.revealAndUnlock(st)
                                stepStates = stepStates.toMutableList().apply { set(stepIndex, updated) }
                                onCompanionSignal(
                                    CompanionZone.WHITEBOARD_STEP,
                                    CompanionMood.EXPLAINING,
                                    "Answer unlocked! Chalo next step pe."
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.companion_reveal_unlock))
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { if (stepIndex > 0) stepIndex-- },
                        enabled = stepIndex > 0,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.nb_prev))
                    }
                    Button(
                        onClick = {
                            if (safeIdx < currentDeck.steps.lastIndex) {
                                stepIndex++
                                spatialTeachingActive = true
                                onCompanionSignal(CompanionZone.WHITEBOARD_STEP, CompanionMood.EXPLAINING, null)
                            } else {
                                spatialTeachingActive = false
                                subTab = CompanionSubTab.ROADMAP
                                onCompanionSignal(CompanionZone.ROADMAP_NEXT, CompanionMood.CELEBRATING, null)
                            }
                        },
                        enabled = st.unlocked,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (safeIdx < currentDeck.steps.lastIndex) "Next Step" else "Finish")
                    }
                }
                }
            }
        }
        }

        val showSpatialOrb = subTab == CompanionSubTab.WHITEBOARD && spatialTeachingActive && !isVideoPlaying && containerSize.width > 0
        if (showSpatialOrb) {
            val orbPx = with(density) { 36.dp.toPx() }
            val padPx = with(density) { 8.dp.toPx() }
            val maxX = (containerSize.width - orbPx - padPx).coerceAtLeast(padPx)
            val maxY = (containerSize.height - orbPx - padPx).coerceAtLeast(padPx)
            val targetX = if (anchorSize.width > 0) {
                (anchorOffsetInContainer.x + anchorSize.width - orbPx).coerceIn(padPx, maxX)
            } else {
                maxX
            }
            val targetY = if (anchorSize.height > 0) {
                (anchorOffsetInContainer.y).coerceIn(padPx, maxY)
            } else {
                padPx
            }
            val animatedPos by animateOffsetAsState(
                targetValue = Offset(targetX, targetY),
                animationSpec = if (reducedMotion) snap() else spring(
                    dampingRatio = 0.78f,
                    stiffness = 320f
                ),
                label = "spatial_teaching_orb"
            )
            val pulseScale by rememberInfiniteTransition(label = "orb_wave_pulse").animateFloat(
                initialValue = 1f,
                targetValue = if (isStreamingExplanation && !reducedMotion) 1.18f else 1f,
                animationSpec = infiniteRepeatable(
                    animation = androidx.compose.animation.core.tween(420),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "orb_scale"
            )
            SpatialTeachingOrb(
                isSpeaking = isGeneratingBoard || isStreamingExplanation || spatialTeachingActive,
                modifier = Modifier
                    .offset { IntOffset(animatedPos.x.roundToInt(), animatedPos.y.roundToInt()) }
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                    }
            )
        }
    }
}

@Composable
private fun MindMapPanel(
    graph: MindMapGraph,
    selectedNode: MindMapNode?,
    onSelectNode: (MindMapNode) -> Unit,
    onJumpToTimestamp: (Int) -> Unit,
    onRegenerate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    var zoom by remember(graph.title) { mutableFloatStateOf(1f) }
    var panOffset by remember(graph.title) { mutableStateOf(Offset.Zero) }
    var expandedIds by remember(graph.title) { mutableStateOf(graph.nodes.firstOrNull()?.let { setOf(it.id) } ?: emptySet()) }
    val nodeAccent = remember(graph.subject) {
        when {
            graph.subject.contains("Chem", ignoreCase = true) -> Color(0xFF10B981)
            graph.subject.contains("Math", ignoreCase = true) -> Color(0xFFF59E0B)
            graph.subject.contains("Bio", ignoreCase = true) -> Color(0xFF2DD4BF)
            else -> Color(0xFF6366F1)
        }
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${graph.subject} Mind-Map (${graph.nodes.size} nodes)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (zoom != 1f || panOffset != Offset.Zero) {
                    TextButton(onClick = { zoom = 1f; panOffset = Offset.Zero }) {
                        Text("Reset", style = MaterialTheme.typography.labelSmall)
                    }
                }
                TextButton(onClick = onRegenerate) {
                    Text("Regenerate", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        // I-3: Radial zoom/pan interactive graph canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(Dimens.radiusSm))
                .background(palette.elevated)
                .border(1.dp, nodeAccent.copy(alpha = 0.35f), RoundedCornerShape(Dimens.radiusSm))
                .pointerInput(graph.title) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        zoom = (zoom * gestureZoom).coerceIn(0.7f, 2.5f)
                        panOffset += pan
                    }
                }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        translationX = panOffset.x
                        translationY = panOffset.y
                    }
            ) {
                val w = size.width
                val h = size.height
                val posMap = graph.nodes.associate { it.id to Offset(it.xFraction * w, it.yFraction * h) }
                graph.edges.forEach { edge ->
                    val from = posMap[edge.fromId] ?: return@forEach
                    val to = posMap[edge.toId] ?: return@forEach
                    drawLine(
                        color = nodeAccent.copy(alpha = 0.5f),
                        start = from,
                        end = to,
                        strokeWidth = 2.dp.toPx()
                    )
                }
                graph.nodes.forEach { node ->
                    val p = posMap[node.id] ?: return@forEach
                    val selected = selectedNode?.id == node.id
                    drawCircle(
                        color = if (selected) nodeAccent else nodeAccent.copy(alpha = 0.35f),
                        radius = if (selected) 10.dp.toPx() else 7.dp.toPx(),
                        center = p
                    )
                }
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(graph.nodes, key = { it.id }) { node ->
                val isSelected = selectedNode?.id == node.id
                val isExpanded = node.id in expandedIds
                val outgoing = graph.edges.filter { it.fromId == node.id }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(if (isSelected) nodeAccent.copy(alpha = 0.14f) else palette.elevated)
                        .border(
                            1.dp,
                            if (isSelected) nodeAccent else palette.border,
                            RoundedCornerShape(Dimens.radiusSm)
                        )
                        .clickable {
                            onSelectNode(node)
                            expandedIds = if (isExpanded) expandedIds - node.id else expandedIds + node.id
                        }
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${if (isExpanded) "▾" else "▸"} ${node.label}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        if (node.timestampSec > 0) {
                            TextButton(onClick = { onJumpToTimestamp(node.timestampSec) }) {
                                Text(
                                    text = "▶ ${VideoRoadmapPlanner.formatTimestamp(node.timestampSec)}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                    if (isExpanded || isSelected) {
                        Text(
                            text = node.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        if (outgoing.isNotEmpty()) {
                            Text(
                                text = "Links: " + outgoing.joinToString(", ") { e ->
                                    val targetLabel = graph.nodes.firstOrNull { it.id == e.toId }?.label ?: e.toId
                                    if (e.label.isNotBlank()) "${e.label} -> $targetLabel" else targetLabel
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = nodeAccent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceStatusBadge(isGeminiLive: Boolean) {
    val bg = if (isGeminiLive) LockedInColors.EmeraldFocus.copy(alpha = 0.14f) else LockedInColors.TextSecondary2.copy(alpha = 0.12f)
    val border = if (isGeminiLive) LockedInColors.Emerald400.copy(alpha = 0.44f) else LockedInColors.TextSecondary2.copy(alpha = 0.27f)
    val fg = if (isGeminiLive) LockedInColors.TranslucentTeal400 else LockedInColors.Slate300
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(50))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = if (isGeminiLive) "Gemini Live" else "Offline Guide",
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun SpatialTeachingOrb(
    isSpeaking: Boolean,
    modifier: Modifier = Modifier
) {
    val motionScale = app.omkar.lockedin.nativeui.ui.theme.rememberMotionDurationScale()
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(
            lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
        )
    }
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            isResumed = when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> true
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE, androidx.lifecycle.Lifecycle.Event.ON_STOP -> false
                else -> isResumed
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val haloScale: Float
    val haloAlpha: Float
    if (isSpeaking && motionScale != 0f && isResumed) {
        val pulse = rememberInfiniteTransition(label = "orb_audio_halo")
        haloScale = pulse.animateFloat(
            initialValue = 0.9f,
            targetValue = 1.45f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100),
                repeatMode = RepeatMode.Restart
            ),
            label = "orb_halo_scale"
        ).value
        haloAlpha = pulse.animateFloat(
            initialValue = 0.65f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100),
                repeatMode = RepeatMode.Restart
            ),
            label = "orb_halo_alpha"
        ).value
    } else {
        haloScale = 1f
        haloAlpha = 0f
    }

    Box(
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(LockedInColors.Slate9002.copy(alpha = 0.90f))
            .border(1.5.dp, LockedInColors.Sky400.copy(alpha = 0.75f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (isSpeaking) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = haloScale
                        scaleY = haloScale
                        alpha = haloAlpha
                    }
            ) {
                drawCircle(
                    color = LockedInColors.Sky400,
                    radius = size.minDimension / 2f,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }
        GeometricFocusOrb(size = 24.dp, active = isSpeaking)
    }
}

@Composable
private fun WhiteboardDiagramCanvas(
    kind: WhiteboardDiagramKind,
    nodes: List<String>,
    modifier: Modifier = Modifier
) {
    if (kind == WhiteboardDiagramKind.CAUSE_EFFECT) {
        val safeNodes = SocraticWhiteboardEngine.validateDiagramNodes(nodes)
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawLine(LockedInColors.Emerald400, Offset(w * 0.28f, h * 0.5f), Offset(w * 0.36f, h * 0.5f), strokeWidth = 3f)
                drawLine(LockedInColors.Emerald400, Offset(w * 0.64f, h * 0.5f), Offset(w * 0.72f, h * 0.5f), strokeWidth = 3f)
            }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val nodeColors = listOf(
                    LockedInColors.Sky400 to LockedInColors.Sky400.copy(alpha = 0.16f),
                    app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright to LocalLockedInPalette.current.primary.copy(alpha = 0.20f),
                    LockedInColors.Emerald400 to LockedInColors.Emerald400.copy(alpha = 0.16f)
                )
                safeNodes.take(3).forEachIndexed { idx, label ->
                    val (strokeColor, fillColor) = nodeColors[idx % nodeColors.size]
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(fillColor)
                            .border(1.5.dp, strokeColor, RoundedCornerShape(10.dp))
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = LockedInColors.Slate100,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        return
    }
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            when (kind) {
                WhiteboardDiagramKind.INCLINE -> {
                    val ramp = Path().apply {
                        moveTo(w * 0.10f, h * 0.84f)
                        lineTo(w * 0.88f, h * 0.84f)
                        lineTo(w * 0.88f, h * 0.16f)
                        close()
                    }
                    drawPath(ramp, color = LockedInColors.Sky400.copy(alpha = 0.13f))
                    drawPath(ramp, color = LockedInColors.Sky400, style = Stroke(width = 3f))
                    drawCircle(color = app.omkar.lockedin.core.design.VividTokens.current.accentPrimary.copy(alpha = 0.27f), radius = h * 0.17f, center = Offset(w * 0.56f, h * 0.42f))
                    drawCircle(color = LockedInColors.Indigo300, radius = h * 0.17f, center = Offset(w * 0.56f, h * 0.42f), style = Stroke(width = 3f))
                    drawLine(LockedInColors.Red400, Offset(w * 0.56f, h * 0.42f), Offset(w * 0.56f, h * 0.80f), strokeWidth = 3f, pathEffect = dash)
                    drawLine(LockedInColors.Emerald400, Offset(w * 0.59f, h * 0.58f), Offset(w * 0.72f, h * 0.47f), strokeWidth = 3.5f)
                }
                WhiteboardDiagramKind.SPHERE -> {
                    drawCircle(LockedInColors.Amber400.copy(alpha = 0.20f), radius = h * 0.20f, center = Offset(w * 0.5f, h * 0.46f))
                    drawCircle(LockedInColors.Amber400, radius = h * 0.20f, center = Offset(w * 0.5f, h * 0.46f), style = Stroke(width = 3f))
                    drawCircle(LockedInColors.Sky400, radius = h * 0.36f, center = Offset(w * 0.5f, h * 0.46f), style = Stroke(width = 3f, pathEffect = dash))
                    drawLine(LockedInColors.Emerald400, Offset(w * 0.5f, h * 0.46f), Offset(w * 0.78f, h * 0.46f), strokeWidth = 3f)
                    drawLine(LockedInColors.Emerald400, Offset(w * 0.5f, h * 0.46f), Offset(w * 0.5f, h * 0.10f), strokeWidth = 3f)
                }
                else -> {
                    drawLine(Color.White.copy(alpha = 0.45f), Offset(w * 0.12f, h * 0.78f), Offset(w * 0.90f, h * 0.78f), strokeWidth = 2.5f)
                    drawLine(Color.White.copy(alpha = 0.45f), Offset(w * 0.12f, h * 0.14f), Offset(w * 0.12f, h * 0.78f), strokeWidth = 2.5f)
                    val curve = Path().apply {
                        moveTo(w * 0.12f, h * 0.78f)
                        lineTo(w * 0.45f, h * 0.24f)
                        quadraticTo(w * 0.64f, h * 0.40f, w * 0.86f, h * 0.70f)
                    }
                    drawPath(curve, color = LockedInColors.Sky400, style = Stroke(width = 4f))
                    drawCircle(LockedInColors.Emerald400, radius = 6f, center = Offset(w * 0.45f, h * 0.24f))
                }
            }
        }
        val safeNodes = SocraticWhiteboardEngine.validateDiagramNodes(nodes)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(LockedInColors.TranslucentBlue90016.copy(alpha = 0.80f))
                .padding(horizontal = 6.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            safeNodes.take(3).forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = LockedInColors.Slate300,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun HonestAiEmptyCard(
    title: String,
    message: String,
    isLoading: Boolean,
    showRetry: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.elevated)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(Dimens.space4),
        verticalArrangement = Arrangement.spacedBy(Dimens.space2),
        horizontalAlignment = Alignment.Start
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GeometricFocusOrb(size = 24.dp, active = isLoading)
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )
        if (isLoading) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(4.dp),
                color = LockedInColors.Sky400,
                trackColor = palette.border
            )
        }
        if (showRetry) {
            OutlinedButton(onClick = onRetry) {
                Text("Retry")
            }
        }
    }
}
