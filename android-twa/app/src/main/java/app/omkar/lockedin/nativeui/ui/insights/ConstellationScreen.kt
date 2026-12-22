package app.omkar.lockedin.nativeui.ui.insights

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import app.omkar.lockedin.nativeui.ui.theme.IndigoBright
import app.omkar.lockedin.nativeui.ui.theme.IndigoPrimary
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.SlateSurface
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.rememberMotionDurationScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot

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

    var isLoading by remember { mutableStateOf(true) }
    var graph by remember { mutableStateOf(ConstellationGraph(emptyList(), 0, 0, emptyList())) }
    var selectedSubjectFilter by remember { mutableStateOf("All") }
    var selectedNode by remember { mutableStateOf<ConstellationChapterNode?>(null) }

    var clusterSummary by remember { mutableStateOf<String?>(null) }
    var clusterSummaryError by remember { mutableStateOf<String?>(null) }
    var isGeneratingSummary by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val built = withContext(Dispatchers.IO) {
            val classConfig = app.omkar.lockedin.nativeui.data.ClassLevelFilter.readConfig(context)
            val questions = app.omkar.lockedin.nativeui.data.ClassLevelFilter.filterQuestions(
                runCatching { PyqBankStore.loadBundled(context) }.getOrDefault(emptyList()),
                classConfig
            )
            val stats = PyqBankStore.getStats(context)
            val mistakes = runCatching { StudyHistoryStore.getAllFlaggedMistakes(context).mistakes }.getOrDefault(emptyList())
            val cards = runCatching { RevisionDeckStore.loadAllDecks(context).flatMap { it.cards } }.getOrDefault(emptyList())
            ConstellationEngine.buildGraph(
                questions = questions,
                statsById = stats,
                mistakes = mistakes,
                cards = cards,
                nowMs = System.currentTimeMillis()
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
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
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
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = IndigoBright) // decorative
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
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedSubjectFilter == "All",
                    onClick = { selectedSubjectFilter = "All" },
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

        item(key = "constellation_canvas") {
            val bgTop = ObsidianBg
            val bgBottom = SlateSurface
            val lineCol = SlateBorder
            val hubCol = IndigoBright
            val masteredCol = EmeraldFocus
            val midCol = AmberStreak
            val weakCol = CrimsonAlert
            val idleCol = TextMuted

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(Dimens.radiusLg))
                    .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusLg))
                    .pointerInput(visibleChapters) {
                        detectTapGestures { tapOffset ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            var best: ConstellationChapterNode? = null
                            var bestDist = Float.MAX_VALUE
                            visibleChapters.forEach { node ->
                                val nx = node.x * w
                                val ny = node.y * h
                                val d = hypot(tapOffset.x - nx, tapOffset.y - ny)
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
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(brush = Brush.verticalGradient(listOf(bgTop, bgBottom)))

                    // Subtle deterministic background starfield
                    for (i in 0 until 28) {
                        val sx = ((i * 73 + 19) % 100) / 100f * size.width
                        val sy = ((i * 41 + 11) % 100) / 100f * size.height
                        drawCircle(
                            color = Color.White.copy(alpha = 0.12f),
                            radius = if (i % 3 == 0) 2.2f else 1.2f,
                            center = Offset(sx, sy)
                        )
                    }

                    // Constellation edges + chapter stars
                    visibleSubjects.forEach { subj ->
                        val hubCenter = Offset(subj.x * size.width, subj.y * size.height)
                        subj.chapters.forEach { chap ->
                            val chapCenter = Offset(chap.x * size.width, chap.y * size.height)
                            drawLine(
                                color = lineCol.copy(alpha = 0.45f + chap.glowIntensity * 0.4f),
                                start = hubCenter,
                                end = chapCenter,
                                strokeWidth = if (selectedNode?.id == chap.id) 3f else 1.5f
                            )
                            val nodeColor = when {
                                chap.attempted == 0 && chap.unresolvedMistakes == 0 && chap.cardCount == 0 -> idleCol
                                chap.masteryScore >= 0.7f -> masteredCol
                                chap.masteryScore >= 0.4f -> midCol
                                else -> weakCol
                            }
                            val baseRadius = 7f + chap.glowIntensity * 9f
                            if (chap.glowIntensity > 0.1f) {
                                drawCircle(
                                    color = nodeColor.copy(alpha = 0.22f * chap.glowIntensity),
                                    radius = baseRadius * 1.9f * pulsePhase,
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
                                    color = Color.White,
                                    radius = baseRadius + 4f,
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

        selectedNode?.let { node ->
            item(key = "selected_node_${node.id}") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusLg))
                        .background(SlateSurface)
                        .border(1.dp, IndigoPrimary.copy(alpha = 0.5f), RoundedCornerShape(Dimens.radiusLg))
                        .padding(14.dp),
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
                                color = TextPrimary
                            )
                            Text(
                                text = "Mastery ${(node.masteryScore * 100).toInt()}% • Recency ${(node.recencyScore * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = IndigoBright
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
                        trackColor = SlateElevated
                    )
                    Text(
                        text = "PYQs: ${node.correct}/${node.attempted} (${node.totalQuestions} banked) • Mistakes: ${node.unresolvedMistakes} • Cards due: ${node.dueCardCount}/${node.cardCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    if (node.concepts.isNotEmpty()) {
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            node.concepts.forEach { concept ->
                                val pct = if (concept.attempted > 0) "${(concept.masteryScore * 100).toInt()}%" else "new"
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(Dimens.radiusXs))
                                        .background(SlateElevated)
                                        .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusXs))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${concept.tag} · $pct",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextPrimary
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
                            colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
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
                                val cfg = withContext(Dispatchers.IO) { ByokVault.getConfig(context) }
                                if (!cfg.isConfigured) {
                                    clusterSummaryError = "Add a free BYOK API key in Settings -> AI Key to generate cluster summaries."
                                    isGeneratingSummary = false
                                    return@launch
                                }
                                val prompt = ConstellationEngine.buildClusterSummaryPrompt(node)
                                val res = AiRestClient.solveDoubt(
                                    config = cfg,
                                    streamName = "JEE / NEET",
                                    subject = node.subject,
                                    mode = TutorMode.STEP_BY_STEP,
                                    question = prompt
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
            items(visibleChapters, key = { it.id }) { chap ->
                val isSel = selectedNode?.id == chap.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusMd))
                        .background(if (isSel) SlateElevated else SlateSurface)
                        .border(1.dp, if (isSel) IndigoBright else SlateBorder, RoundedCornerShape(Dimens.radiusMd))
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
                                append("${chap.subject} • ${chap.totalQuestions} PYQs")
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
