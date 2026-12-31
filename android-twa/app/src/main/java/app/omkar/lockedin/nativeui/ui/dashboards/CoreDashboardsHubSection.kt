package app.omkar.lockedin.nativeui.ui.dashboards

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.Application
import app.omkar.lockedin.data.db.DnaProfileLocalEntity
import app.omkar.lockedin.data.db.FormulaBankEntryEntity
import app.omkar.lockedin.data.db.MistakeEventEntity
import app.omkar.lockedin.data.db.SessionEntity
import app.omkar.lockedin.data.db.SyllabusNodeEntity
import app.omkar.lockedin.data.db.SyllabusNodeRollup
import app.omkar.lockedin.nativeui.data.ConceptGraphLogic
import app.omkar.lockedin.nativeui.ui.examprep.ExamEveEngine
import app.omkar.lockedin.nativeui.ui.examprep.ExamEveScreen
import app.omkar.lockedin.nativeui.ui.examprep.ExamEveState
import app.omkar.lockedin.nativeui.ui.examprep.GhostExaminerScreen
import app.omkar.lockedin.nativeui.ui.examprep.MistakeDnaScreen
import app.omkar.lockedin.nativeui.ui.examprep.MistakeDnaUiBuilder
import app.omkar.lockedin.nativeui.ui.examprep.MistakeDnaUiState
import app.omkar.lockedin.nativeui.ui.learning.FormulaGenealogyBuilder
import app.omkar.lockedin.nativeui.ui.learning.FormulaGenealogyTree
import app.omkar.lockedin.nativeui.ui.learning.FormulaGenealogyView
import app.omkar.lockedin.nativeui.ui.learning.InkDnaAnalyzer
import app.omkar.lockedin.nativeui.ui.learning.InkDnaMetrics
import app.omkar.lockedin.nativeui.ui.learning.InkDnaView
import app.omkar.lockedin.nativeui.ui.learning.LectureReplayTimeline
import app.omkar.lockedin.nativeui.ui.learning.LectureReplayView
import app.omkar.lockedin.nativeui.ui.rooms.NotesStorage
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.tools.ConceptThreadBuilder
import app.omkar.lockedin.nativeui.ui.tools.ConceptThreadScreen
import app.omkar.lockedin.nativeui.ui.tools.ConceptThreadState
import app.omkar.lockedin.nativeui.ui.tools.MathSandboxScreen
import app.omkar.lockedin.nativeui.ui.tools.MirrorModeScreen
import app.omkar.lockedin.nativeui.ui.tools.VoiceOverInkScreen
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * Immutable aggregated payload loaded in parallel for Core Dashboards, Learning Aids,
 * Advanced Tools (P3), and Exam Prep (P4).
 */
@Immutable
data class CoreDashboardSnapshot(
    val xRayState: XRayDashboardState = XRayDashboardState(isLoading = true),
    val trapRadarState: TrapRadarDashboardState = TrapRadarDashboardState(isLoading = true),
    val syllabusPulseState: SyllabusPulseState = SyllabusPulseState(isLoading = true),
    val focusCadenceState: FocusCadenceState = FocusCadenceState(isLoading = true),
    val genealogyTree: FormulaGenealogyTree = FormulaGenealogyTree(rootId = ""),
    val conceptThreadState: ConceptThreadState = ConceptThreadState(),
    val mistakeDnaUiState: MistakeDnaUiState = MistakeDnaUiState(),
    val examEveState: ExamEveState = ExamEveEngine.buildDefaultState(),
    val liveStrokes: List<SharedStroke> = emptyList(),
    val inkDnaMetrics: InkDnaMetrics = InkDnaMetrics(),
    val replayTimeline: LectureReplayTimeline = LectureReplayTimeline(emptyList(), 0L)
)

/**
 * v3.6.1 G2: Structured parallel loader executing all 4 independent Room queries and live
 * stroke resolution concurrently inside `coroutineScope { async {} }`.
 * Cancels cleanly with the caller's coroutine scope (zero leaked detached scopes).
 */
object CoreDashboardLoader {
    suspend fun loadAllParallel(
        loadMistakes: suspend () -> Pair<List<MistakeEventEntity>, List<DnaProfileLocalEntity>>,
        loadSyllabus: suspend () -> Pair<List<SyllabusNodeEntity>, List<SyllabusNodeRollup>>,
        loadSessions: suspend () -> List<SessionEntity>,
        loadGenealogySources: suspend () -> Pair<List<ConceptGraphLogic.Edge>, List<FormulaBankEntryEntity>>,
        loadStrokes: suspend () -> List<SharedStroke> = { emptyList() },
        nowMs: Long = System.currentTimeMillis(),
        dispatcher: CoroutineDispatcher = Dispatchers.IO
    ): CoreDashboardSnapshot = withContext(dispatcher) {
        coroutineScope {
            val mistakeDeferred = async {
                runCatching { loadMistakes() }.getOrDefault(emptyList<MistakeEventEntity>() to emptyList())
            }
            val syllabusDeferred = async {
                runCatching { loadSyllabus() }.getOrDefault(emptyList<SyllabusNodeEntity>() to emptyList())
            }
            val sessionsDeferred = async {
                runCatching { loadSessions() }.getOrDefault(emptyList())
            }
            val genealogyDeferred = async {
                runCatching { loadGenealogySources() }
                    .getOrDefault(emptyList<ConceptGraphLogic.Edge>() to emptyList())
            }
            val strokesDeferred = async {
                runCatching { loadStrokes() }.getOrDefault(emptyList())
            }

            val (events, profiles) = mistakeDeferred.await()
            val (nodes, rollups) = syllabusDeferred.await()
            val sessions = sessionsDeferred.await()
            val (edges, formulas) = genealogyDeferred.await()
            val strokes = strokesDeferred.await()

            val rootChapter = formulas.firstOrNull()?.chapter
                ?: edges.firstOrNull()?.source
                ?: ""
            val mistakeUi = MistakeDnaUiBuilder.build(events, profiles, nowMs)
            val topModes = mistakeUi.modes
                .filter { it.eventCount > 0 && !it.isSilenced }
                .take(2)
                .map { it.mode }

            CoreDashboardSnapshot(
                xRayState = DashboardCalculators.buildXRayState(events, profiles, nowMs),
                trapRadarState = DashboardCalculators.buildTrapRadarState(events, profiles, nowMs),
                syllabusPulseState = DashboardCalculators.buildSyllabusPulseState(nodes, rollups, "JEE_MAIN"),
                focusCadenceState = DashboardCalculators.buildFocusCadenceState(sessions),
                genealogyTree = FormulaGenealogyBuilder.buildTree(rootChapter, edges, formulas),
                conceptThreadState = ConceptThreadBuilder.build(rootChapter, edges),
                mistakeDnaUiState = mistakeUi,
                examEveState = ExamEveEngine.buildDefaultState(topFailureModes = topModes),
                liveStrokes = strokes,
                inkDnaMetrics = InkDnaAnalyzer.analyze(strokes),
                replayTimeline = LectureReplayTimeline.fromStrokes(strokes)
            )
        }
    }
}

private enum class HubSectionTab(val label: String) {
    DASHBOARDS("Dashboards"),
    LEARNING("Learning"),
    TOOLS("Tools"),
    EXAM_PREP("Exam Prep")
}

/** Pure cache-invalidation gate so Open/Hide toggles never re-query Room when unchanged. */
object CoreDashboardCachePolicy {
    fun shouldReload(
        expanded: Boolean,
        hasLoaded: Boolean,
        lastLoadedInvalidationSignal: Int,
        currentInvalidationSignal: Int,
        lastLoadedRefreshNonce: Int,
        currentRefreshNonce: Int
    ): Boolean {
        if (!expanded) return false
        if (!hasLoaded) return true
        if (currentInvalidationSignal != lastLoadedInvalidationSignal) return true
        return currentRefreshNonce != lastLoadedRefreshNonce
    }
}

/**
 * v3.6.0 G1/G2 + v3.6.1 G1/G2 + v3.6.6 G4: Expandable entry hub mounted at the bottom of Insights Overview
 * (below fold, preserving all 143 baseline screenshot goldens).
 * Caches [CoreDashboardSnapshot] across Open/Hide toggles and tab switches until explicit Refresh
 * or Room [invalidationSignal] bump.
 */
@Composable
fun CoreDashboardsHubSection(
    liveStrokesProvider: () -> List<SharedStroke> = { emptyList() },
    invalidationSignal: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    var expanded by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(HubSectionTab.DASHBOARDS) }
    var snapshot by remember { mutableStateOf(CoreDashboardSnapshot()) }
    var hasLoadedSnapshot by remember { mutableStateOf(false) }
    var lastLoadedInvalidation by remember { mutableIntStateOf(-1) }
    var refreshNonce by remember { mutableIntStateOf(0) }
    var lastLoadedRefreshNonce by remember { mutableIntStateOf(-1) }

    LaunchedEffect(expanded, invalidationSignal, refreshNonce) {
        if (!CoreDashboardCachePolicy.shouldReload(
                expanded = expanded,
                hasLoaded = hasLoadedSnapshot,
                lastLoadedInvalidationSignal = lastLoadedInvalidation,
                currentInvalidationSignal = invalidationSignal,
                lastLoadedRefreshNonce = lastLoadedRefreshNonce,
                currentRefreshNonce = refreshNonce
            )
        ) {
            return@LaunchedEffect
        }
        val db = (context.applicationContext as? Application)?.getContainer()?.database
        val mistakeDao = db?.mistakeDnaDao()
        val syllabusDao = db?.syllabusNodeDao()
        val sessionDao = db?.sessionEntityDao()
        val formulaDao = db?.formulaBankDao()

        snapshot = CoreDashboardLoader.loadAllParallel(
            loadMistakes = {
                val events = mistakeDao?.getAllEventsChronological().orEmpty()
                val profiles = mistakeDao?.getAllProfiles().orEmpty()
                events to profiles
            },
            loadSyllabus = {
                val nodes = syllabusDao?.getNodesForExam("JEE_MAIN", "2026.1").orEmpty()
                    .ifEmpty { syllabusDao?.getNodesForExam("JEE_MAIN", "2026").orEmpty() }
                    .ifEmpty { syllabusDao?.getAllNodes().orEmpty() }
                val rollups = if (nodes.isNotEmpty()) {
                    syllabusDao?.getRollupsForAncestors(nodes.map { it.nodeId }).orEmpty()
                } else {
                    emptyList()
                }
                nodes to rollups
            },
            loadSessions = {
                sessionDao?.getRecent(200).orEmpty()
            },
            loadGenealogySources = {
                val edges = ConceptGraphLogic.loadEdges(context)
                val formulas = formulaDao?.getRecent(100).orEmpty()
                edges to formulas
            },
            loadStrokes = {
                val live = liveStrokesProvider()
                if (live.isNotEmpty()) {
                    live
                } else {
                    NotesStorage.loadAllExistingDecks(context, hydrateAllPages = false)
                        .asSequence()
                        .sortedByDescending { it.updatedAtMs }
                        .map { it.activePage.strokes }
                        .firstOrNull { it.isNotEmpty() }
                        .orEmpty()
                }
            }
        )
        hasLoadedSnapshot = true
        lastLoadedInvalidation = invalidationSignal
        lastLoadedRefreshNonce = refreshNonce
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Core Dashboards & Learning Aids",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = "Dashboards · Learning · Tools · Exam Prep",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            Text(
                text = if (expanded) "Hide" else "Open",
                style = MaterialTheme.typography.labelMedium,
                color = palette.primary,
                fontWeight = FontWeight.Bold
            )
        }

        if (expanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HubSectionTab.entries.forEach { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text(tab.label) }
                    )
                }
                FilterChip(
                    selected = false,
                    onClick = { refreshNonce++ },
                    label = { Text("Refresh") }
                )
            }

            when (activeTab) {
                HubSectionTab.DASHBOARDS -> {
                    XRayDashboardScreen(state = snapshot.xRayState)
                    TrapRadarDashboardScreen(state = snapshot.trapRadarState)
                    SyllabusPulseDashboardScreen(state = snapshot.syllabusPulseState)
                    FocusCadenceDashboardScreen(state = snapshot.focusCadenceState)
                }
                HubSectionTab.LEARNING -> {
                    FormulaGenealogyView(tree = snapshot.genealogyTree)
                    InkDnaView(metrics = snapshot.inkDnaMetrics)
                    LectureReplayView(timeline = snapshot.replayTimeline)
                }
                HubSectionTab.TOOLS -> {
                    MathSandboxScreen()
                    VoiceOverInkScreen(strokes = snapshot.liveStrokes)
                    MirrorModeScreen(strokes = snapshot.liveStrokes)
                    ConceptThreadScreen(state = snapshot.conceptThreadState)
                }
                HubSectionTab.EXAM_PREP -> {
                    MistakeDnaScreen(state = snapshot.mistakeDnaUiState)
                    ExamEveScreen(initialState = snapshot.examEveState)
                    GhostExaminerScreen()
                }
            }
        }
    }
}
