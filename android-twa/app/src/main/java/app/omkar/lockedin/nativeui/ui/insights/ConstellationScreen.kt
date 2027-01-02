package app.omkar.lockedin.nativeui.ui.insights
import app.omkar.lockedin.nativeui.motion.Motion

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.premiumPressScale
import app.omkar.lockedin.nativeui.ui.theme.staggeredFadeUp
import app.omkar.lockedin.nativeui.ai.AiOfflinePolicy
import app.omkar.lockedin.nativeui.ai.AiRestClient
import app.omkar.lockedin.nativeui.ai.ByokVault
import app.omkar.lockedin.nativeui.ai.TutorMode
import app.omkar.lockedin.nativeui.data.ConstellationChapterNode
import app.omkar.lockedin.nativeui.data.ConstellationEngine
import app.omkar.lockedin.nativeui.data.ConstellationGraph
import app.omkar.lockedin.nativeui.data.PyqBankStore
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.ui.ai.FormattedMarkdownAnswer
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.rememberMotionDurationScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot

/** Pure mastery tier for Constellation star rendering (W3). */
internal enum class ConstellationStarTier { DIM, FAINT_PULSE, STEADY, BRIGHT, GOLDEN }

internal fun constellationStarTier(attempted: Int, masteryScore: Float): ConstellationStarTier = when {
    attempted <= 0 || masteryScore <= 0f -> ConstellationStarTier.DIM
    masteryScore >= 0.90f -> ConstellationStarTier.GOLDEN
    masteryScore >= 0.70f -> ConstellationStarTier.BRIGHT
    masteryScore >= 0.40f -> ConstellationStarTier.STEADY
    else -> ConstellationStarTier.FAINT_PULSE
}

@Composable
fun ConstellationScreen(
    onPracticeChapter: (subject: String, chapter: String) -> Unit,
    onOpenNotes: () -> Unit,
    onAskDoubt: (subject: String, chapter: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val motionScale = rememberMotionDurationScale()
    val reduceEffects = remember(context, motionScale) {
        motionScale <= 0f || app.omkar.lockedin.nativeui.ui.theme.PerformanceMode.shouldReduceEffects(context)
    }
    val palette = LocalLockedInPalette.current

    var isLoading by remember { mutableStateOf(true) }
    var graph by remember { mutableStateOf(ConstellationGraph(emptyList(), 0, 0, emptyList())) }
    var selectedSubjectFilter by remember { mutableStateOf("All") }
    // Default to showing ALL imported chapters (e.g., 99/99) so Constellation matches syllabus import.
    var showAllClasses by remember { mutableStateOf(true) }
    var listViewMode by remember { mutableStateOf(false) }
    var selectedNode by remember { mutableStateOf<ConstellationChapterNode?>(null) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    var clusterSummary by remember { mutableStateOf<String?>(null) }
    var clusterSummaryError by remember { mutableStateOf<String?>(null) }
    var isGeneratingSummary by remember { mutableStateOf(false) }

    LaunchedEffect(showAllClasses) {
        val built = withContext(Dispatchers.IO) {
            val baseConfig = app.omkar.lockedin.nativeui.data.ClassLevelFilter.readConfig(context)
            val classConfig = baseConfig.copy(showAllClasses = showAllClasses)
            // Single source of truth: read imported syllabus chapters & subjects directly from Room DAO.
            val db = runCatching {
                (context.applicationContext as app.omkar.lockedin.Application).getContainer().database
            }.getOrNull()
            val allSyllabusSubjects = runCatching { db?.syllabusSubjectDao()?.getAll().orEmpty() }.getOrDefault(emptyList())
            val allSyllabusChapters = runCatching { db?.syllabusChapterDao()?.getAll().orEmpty() }.getOrDefault(emptyList())
            val visibleSyllabusChapters = app.omkar.lockedin.nativeui.data.ClassLevelFilter.filterChapters(
                allSyllabusChapters,
                classConfig
            )
            val rawQuestions = runCatching { PyqBankStore.loadBundled(context) }.getOrDefault(emptyList())
            val questions = if (allSyllabusChapters.isEmpty()) {
                app.omkar.lockedin.nativeui.data.ClassLevelFilter.filterQuestions(rawQuestions, classConfig)
            } else {
                rawQuestions.filter { q ->
                    visibleSyllabusChapters.any { ch ->
                        app.omkar.lockedin.data.ChapterClassCatalog.normChapter(ch.name) ==
                            app.omkar.lockedin.data.ChapterClassCatalog.normChapter(q.chapter)
                    }
                }
            }
            val stats = PyqBankStore.getStats(context)
            val mistakes = runCatching { StudyHistoryStore.getAllFlaggedMistakes(context).mistakes }.getOrDefault(emptyList())
            val cards = runCatching { RevisionDeckStore.loadAllDecks(context).flatMap { it.cards } }.getOrDefault(emptyList())
            ConstellationEngine.buildGraph(
                questions = questions,
                statsById = stats,
                mistakes = mistakes,
                cards = cards,
                nowMs = System.currentTimeMillis(),
                syllabusChapters = visibleSyllabusChapters,
                syllabusSubjects = allSyllabusSubjects
            )
        }
        graph = built
        selectedNode = built.weakChapters.firstOrNull()
            ?: built.subjects.firstOrNull()?.chapters?.firstOrNull()
        isLoading = false
    }

    val visibleSubjects = remember(graph, selectedSubjectFilter) {
        if (selectedSubjectFilter == "All") graph.subjects
        else graph.subjects.filter { it.subject.equals(selectedSubjectFilter, ignoreCase = true) }
    }
    val visibleChapters = remember(visibleSubjects) {
        visibleSubjects.flatMap { it.chapters }
    }

    val pulsePhase = if (motionScale > 0f) {
        val transition = rememberInfiniteTransition(label = "constellation_pulse")
        transition.animateFloat(
            initialValue = 0.75f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glow_pulse"
        ).value
    } else {
        1f
    }

    if (isLoading) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            app.omkar.lockedin.nativeui.ui.theme.ShimmerBox(
                modifier = Modifier.fillMaxWidth().height(92.dp)
            )
            app.omkar.lockedin.nativeui.ui.theme.ShimmerBox(
                modifier = Modifier.fillMaxWidth().height(180.dp)
            )
            app.omkar.lockedin.nativeui.ui.theme.ShimmerBox(
                modifier = Modifier.fillMaxWidth().height(72.dp)
            )
        }
        return
    }

    Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = Motion.SPACE_8),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "constellation_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = palette.secondary) // decorative
                    Column {
                        Text(
                            text = "Constellation Knowledge Map",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        val touchedCount = remember(graph) {
                            graph.subjects.sumOf { s -> s.chapters.count { it.attempted > 0 } }
                        }
                        Text(
                            text = "${touchedCount}/${graph.totalChapters} touched · ${graph.masteredChapters}/${graph.totalChapters} mastered • Tap a star to inspect",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        item(key = "subject_filter_chips") {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
            ) {
                val chipColors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.primary,
                    selectedLabelColor = palette.textPrimary,
                    containerColor = palette.surface2,
                    labelColor = palette.textSecondary
                )
                FilterChip(
                    selected = !listViewMode,
                    onClick = { listViewMode = false },
                    colors = chipColors,
                    label = { Text("Stars", style = MaterialTheme.typography.labelSmall) }
                )
                FilterChip(
                    selected = listViewMode,
                    onClick = { listViewMode = true },
                    colors = chipColors,
                    label = { Text("List view", style = MaterialTheme.typography.labelSmall) }
                )
                FilterChip(
                    selected = showAllClasses,
                    onClick = {
                        val next = !showAllClasses
                        showAllClasses = next
                        app.omkar.lockedin.nativeui.data.ClassLevelFilter.setShowAllClasses(context, next)
                    },
                    colors = chipColors,
                    label = { Text("All classes", style = MaterialTheme.typography.labelSmall) }
                )
                FilterChip(
                    selected = selectedSubjectFilter == "All",
                    onClick = { selectedSubjectFilter = "All" },
                    colors = chipColors,
                    label = { Text("All", style = MaterialTheme.typography.labelSmall) }
                )
                graph.subjects.forEach { subj ->
                    FilterChip(
                        selected = selectedSubjectFilter == subj.subject,
                        onClick = {
                            selectedSubjectFilter = subj.subject
                            selectedNode = subj.chapters.firstOrNull()
                            clusterSummary = null
                            clusterSummaryError = null
                        },
                        label = {
                            Text(
                                "${subj.subject} (${(subj.masteryScore * 100).toInt()}%)",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }
            }
        }

        val totalTouched = graph.subjects.sumOf { s -> s.chapters.count { it.attempted > 0 } }
        if (totalTouched == 0) {
            item(key = "constellation_empty_hint") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusMd))
                        .background(palette.surface1)
                        .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
                        .padding(horizontal = 12.dp, vertical = Motion.SPACE_8)
                ) {
                    Text(
                        text = "Complete a chapter to light its star",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        }

        if (!listViewMode) {
        item(key = "constellation_canvas") {
            val bgTop = palette.surface0
            val bgBottom = palette.surface1
            val lineCol = palette.border
            val hubCol = palette.primary
            val masteredCol = palette.success
            val goldenCol = Color(0xFFFBBF24)
            val midCol = AmberStreak
            val weakCol = palette.error
            val idleCol = palette.textMuted
            val starfieldSeeds = remember {
                Array(36) { i ->
                    val fx = ((i * 73 + 19) % 100) / 100f
                    val fy = ((i * 41 + 11) % 100) / 100f
                    Triple(fx, fy, if (i % 3 == 0) 2.2f else 1.2f)
                }
            }
            val driftOffset = if (!reduceEffects) (pulsePhase - 0.95f) * 8f else 0f

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
                    .clip(RoundedCornerShape(Dimens.radiusLg))
                    .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusLg))
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (zoomScale * zoom).coerceIn(1f, 3f)
                            zoomScale = nextScale
                            if (nextScale <= 1.02f) {
                                panX = 0f
                                panY = 0f
                            } else {
                                val maxPanX = size.width * (nextScale - 1f) * 0.5f
                                val maxPanY = size.height * (nextScale - 1f) * 0.5f
                                panX = (panX + pan.x).coerceIn(-maxPanX, maxPanX)
                                panY = (panY + pan.y).coerceIn(-maxPanY, maxPanY)
                            }
                        }
                    }
                    .pointerInput(visibleChapters, zoomScale, panX, panY) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (zoomScale > 1.2f) {
                                    zoomScale = 1f
                                    panX = 0f
                                    panY = 0f
                                } else {
                                    zoomScale = 1.9f
                                }
                            },
                            onTap = { tapOffset ->
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val cx = w / 2f
                                val cy = h / 2f
                                val localX = (tapOffset.x - cx - panX) / zoomScale + cx
                                val localY = (tapOffset.y - cy - panY) / zoomScale + cy
                                var best: ConstellationChapterNode? = null
                                var bestDist = Float.MAX_VALUE
                                visibleChapters.forEach { node ->
                                    val nx = node.x * w
                                    val ny = node.y * h
                                    val d = hypot(localX - nx, localY - ny)
                                    if (d < 56f && d < bestDist) {
                                        bestDist = d
                                        best = node
                                    }
                                }
                                if (best != null) {
                                    selectedNode = best
                                    clusterSummary = null
                                    clusterSummaryError = null
                                }
                            }
                        )
                    }
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoomScale
                            scaleY = zoomScale
                            translationX = panX
                            translationY = panY
                        }
                ) {
                    drawRect(brush = Brush.verticalGradient(listOf(bgTop, bgBottom)))

                    // Precomputed starfield with subtle drift (static when reduced motion)
                    val starColor = if (palette.isLight) palette.textMuted.copy(alpha = 0.28f) else palette.textSecondary.copy(alpha = 0.36f)
                    for (i in starfieldSeeds.indices) {
                        val (fx, fy, radius) = starfieldSeeds[i]
                        val sx = fx * size.width + (if (i % 2 == 0) driftOffset else -driftOffset)
                        val sy = fy * size.height
                        drawCircle(
                            color = starColor,
                            radius = radius,
                            center = Offset(sx, sy)
                        )
                    }

                    // Constellation edges + chapter stars
                    visibleSubjects.forEach { subj ->
                        val hubCenter = Offset(subj.x * size.width, subj.y * size.height)
                        subj.chapters.forEach { chap ->
                            val chapCenter = Offset(chap.x * size.width, chap.y * size.height)
                            val tier = constellationStarTier(chap.attempted, chap.masteryScore)
                            drawLine(
                                color = lineCol.copy(alpha = 0.45f + chap.glowIntensity * 0.4f),
                                start = hubCenter,
                                end = chapCenter,
                                strokeWidth = if (selectedNode?.id == chap.id) 3f else 1.5f
                            )
                            val nodeColor = when (tier) {
                                ConstellationStarTier.DIM -> idleCol
                                ConstellationStarTier.FAINT_PULSE -> weakCol
                                ConstellationStarTier.STEADY -> midCol
                                ConstellationStarTier.BRIGHT -> masteredCol
                                ConstellationStarTier.GOLDEN -> goldenCol
                            }
                            val baseRadius = when (tier) {
                                ConstellationStarTier.DIM -> 5.5f
                                ConstellationStarTier.FAINT_PULSE -> 7.5f
                                ConstellationStarTier.STEADY -> 9f
                                ConstellationStarTier.BRIGHT -> 11f
                                ConstellationStarTier.GOLDEN -> 13f
                            }
                            val pulseFactor = if (tier == ConstellationStarTier.FAINT_PULSE || tier == ConstellationStarTier.GOLDEN) pulsePhase else 1f
                            if (tier != ConstellationStarTier.DIM) {
                                drawCircle(
                                    color = nodeColor.copy(alpha = if (tier == ConstellationStarTier.GOLDEN) 0.34f else 0.22f),
                                    radius = baseRadius * 1.9f * pulseFactor,
                                    center = chapCenter
                                )
                            }
                            drawCircle(
                                color = nodeColor,
                                radius = baseRadius,
                                center = chapCenter
                            )
                            if (selectedNode?.id == chap.id) {
                                drawCircle(
                                    color = palette.textPrimary,
                                    radius = baseRadius + 4.5f,
                                    center = chapCenter,
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5f)
                                )
                            }
                        }
                        // Subject hub star
                        drawCircle(
                            color = hubCol.copy(alpha = 0.24f),
                            radius = 22f * pulsePhase,
                            center = hubCenter
                        )
                        drawCircle(
                            color = hubCol,
                            radius = 12f,
                            center = hubCenter
                        )
                    }
                }
            }
        }
        }

        selectedNode?.let { node ->
            item(key = "selected_node_${node.id}") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusLg))
                        .background(palette.surface1)
                        .border(1.dp, palette.primary.copy(alpha = 0.5f), RoundedCornerShape(Dimens.radiusLg))
                        .padding(Motion.SPACE_12),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${node.subject} • ${node.chapter}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Mastery ${(node.masteryScore * 100).toInt()}% • Recency ${(node.recencyScore * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primaryBright
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { node.masteryScore.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = when {
                            node.masteryScore >= 0.7f -> EmeraldFocus
                            node.masteryScore >= 0.4f -> AmberStreak
                            else -> CrimsonAlert
                        },
                        trackColor = palette.surface2
                    )
                    Text(
                        text = "PYQs: ${node.correct}/${node.attempted} (${node.totalQuestions} banked) • Mistakes: ${node.unresolvedMistakes} • Cards due: ${node.dueCardCount}/${node.cardCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )

                    if (node.concepts.isNotEmpty()) {
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4),
                            verticalArrangement = Arrangement.spacedBy(Motion.SPACE_4)
                        ) {
                            node.concepts.forEach { concept ->
                                val pct = if (concept.attempted > 0) "${(concept.masteryScore * 100).toInt()}%" else "new"
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(Dimens.radiusXs))
                                        .background(palette.surface2)
                                        .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusXs))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${concept.tag} · $pct",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onPracticeChapter(node.subject, node.chapter) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                            shape = RoundedCornerShape(Dimens.radiusSm)
                        ) {
                            Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(15.dp)) // decorative
                            Spacer(Modifier.width(4.dp))
                            Text("Practice", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenNotes,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(Dimens.radiusSm)
                        ) {
                            Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(15.dp)) // decorative
                            Spacer(Modifier.width(4.dp))
                            Text("Notes", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onAskDoubt(node.subject, node.chapter) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(Dimens.radiusSm)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp)) // decorative
                            Spacer(Modifier.width(4.dp))
                            Text("Doubt", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            if (isGeneratingSummary) return@OutlinedButton
                            scope.launch {
                                isGeneratingSummary = true
                                clusterSummaryError = null
                                val cfg = ByokVault.getConfigAsync(context)
                                val contextBlock = withContext(Dispatchers.IO) {
                                    runCatching {
                                        app.omkar.lockedin.nativeui.ai.SenseiContextAssembler.loadLiveBlock(context)
                                    }.getOrDefault("")
                                }
                                val prompt = ConstellationEngine.buildClusterSummaryPrompt(node)
                                val res = app.omkar.lockedin.nativeui.ai.SenseiRouter.solveDoubtWithFallback(
                                    context = context,
                                    config = cfg,
                                    streamName = "JEE / NEET",
                                    subject = node.subject,
                                    mode = TutorMode.STEP_BY_STEP,
                                    question = prompt,
                                    studentContextSummary = contextBlock.takeIf { it.isNotBlank() }
                                )
                                if (res.ok && res.text.isNotBlank()) {
                                    clusterSummary = res.text
                                } else {
                                    clusterSummaryError = AiOfflinePolicy.messageFor(res, "Could not generate cluster summary.")
                                }
                                isGeneratingSummary = false
                            }
                        },
                        enabled = !isGeneratingSummary,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(Dimens.radiusSm)
                    ) {
                        Text(
                            text = if (isGeneratingSummary) "Generating BYOK Cluster Summary..." else "Optional BYOK Cluster Summary",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    clusterSummaryError?.let { err ->
                        Text(text = err, style = MaterialTheme.typography.labelSmall, color = AmberStreak)
                    }
                    clusterSummary?.let { summary ->
                        FormattedMarkdownAnswer(markdown = summary)
                    }
                }
            }
        }

        if (visibleChapters.isNotEmpty()) {
            item(key = "chapters_list_title") {
                Text(
                    text = "Chapter Nodes (${visibleChapters.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            }
            itemsIndexed(visibleChapters, key = { _, it -> it.id }) { index, chap ->
                val isSel = selectedNode?.id == chap.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredFadeUp(index)
                        .clip(RoundedCornerShape(Dimens.radiusMd))
                        .background(if (isSel) palette.surface2 else palette.surface1)
                        .border(1.dp, if (isSel) palette.primary else palette.border, RoundedCornerShape(Dimens.radiusMd))
                        .premiumPressScale(onClick = {
                            selectedNode = chap
                            clusterSummary = null
                            clusterSummaryError = null
                        })
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = chap.chapter,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                val classLabel = when (chap.classLevel) {
                                    "11" -> "Class 11"
                                    "12" -> "Class 12"
                                    else -> "Class 11 & 12"
                                }
                                append("${chap.subject} • $classLabel • ${chap.totalQuestions} PYQs")
                                if (chap.unresolvedMistakes > 0) {
                                    append(" • ${chap.unresolvedMistakes} ${if (chap.unresolvedMistakes == 1) "mistake" else "mistakes"}")
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Text(
                        text = if (chap.attempted > 0) "${(chap.masteryScore * 100).toInt()}%" else "—",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            chap.attempted == 0 -> TextMuted
                            chap.masteryScore >= 0.7f -> EmeraldFocus
                            chap.masteryScore >= 0.4f -> AmberStreak
                            else -> TextMuted
                        }
                    )
                }
            }
        }
    }
    app.omkar.lockedin.nativeui.ui.theme.EdgeGradientScrim(
        backgroundColor = LocalLockedInPalette.current.bg,
        isTop = true,
        modifier = Modifier.align(Alignment.TopCenter)
    )
    app.omkar.lockedin.nativeui.ui.theme.EdgeGradientScrim(
        backgroundColor = LocalLockedInPalette.current.bg,
        isTop = false,
        modifier = Modifier.align(Alignment.BottomCenter)
    )
    }
}
