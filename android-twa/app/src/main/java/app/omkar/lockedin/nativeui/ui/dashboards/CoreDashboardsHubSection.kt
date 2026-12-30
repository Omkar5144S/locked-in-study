package app.omkar.lockedin.nativeui.ui.dashboards

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import app.omkar.lockedin.nativeui.data.ConceptGraphLogic
import app.omkar.lockedin.nativeui.ui.learning.FormulaGenealogyBuilder
import app.omkar.lockedin.nativeui.ui.learning.FormulaGenealogyTree
import app.omkar.lockedin.nativeui.ui.learning.FormulaGenealogyView
import app.omkar.lockedin.nativeui.ui.learning.InkDnaAnalyzer
import app.omkar.lockedin.nativeui.ui.learning.InkDnaMetrics
import app.omkar.lockedin.nativeui.ui.learning.InkDnaView
import app.omkar.lockedin.nativeui.ui.learning.LectureReplayTimeline
import app.omkar.lockedin.nativeui.ui.learning.LectureReplayView
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * v3.6.0 G1/G2: Expandable entry hub mounted at the bottom of Insights Overview (below fold,
 * preserving all 143 baseline screenshot goldens). Loads live data from Room DAOs on Dispatchers.IO.
 */
@Composable
fun CoreDashboardsHubSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    var expanded by remember { mutableStateOf(false) }

    var xRayState by remember { mutableStateOf(XRayDashboardState(isLoading = true)) }
    var trapRadarState by remember { mutableStateOf(TrapRadarDashboardState(isLoading = true)) }
    var syllabusPulseState by remember { mutableStateOf(SyllabusPulseState(isLoading = true)) }
    var focusCadenceState by remember { mutableStateOf(FocusCadenceState(isLoading = true)) }
    var genealogyTree by remember { mutableStateOf(FormulaGenealogyTree(rootId = "")) }
    var inkDnaMetrics by remember { mutableStateOf(InkDnaMetrics()) }
    var replayTimeline by remember { mutableStateOf(LectureReplayTimeline(emptyList(), 0L)) }

    LaunchedEffect(expanded) {
        if (!expanded) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            val db = (context.applicationContext as? Application)?.getContainer()?.database
            val nowMs = System.currentTimeMillis()

            val mistakeDao = db?.mistakeDnaDao()
            val events = runCatching { mistakeDao?.getAllEventsChronological().orEmpty() }.getOrDefault(emptyList())
            val profiles = runCatching { mistakeDao?.getAllProfiles().orEmpty() }.getOrDefault(emptyList())
            xRayState = DashboardCalculators.buildXRayState(events, profiles, nowMs)
            trapRadarState = DashboardCalculators.buildTrapRadarState(events, profiles, nowMs)

            val syllabusDao = db?.syllabusNodeDao()
            val nodes = runCatching {
                syllabusDao?.getNodesForExam("JEE_MAIN", "2026.1").orEmpty()
                    .ifEmpty { syllabusDao?.getNodesForExam("JEE_MAIN", "2026").orEmpty() }
            }.getOrDefault(emptyList())
            val rollups = if (nodes.isNotEmpty()) {
                runCatching { syllabusDao?.getRollupsForAncestors(nodes.map { it.nodeId }).orEmpty() }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            syllabusPulseState = DashboardCalculators.buildSyllabusPulseState(nodes, rollups, "JEE_MAIN")

            val sessions = runCatching { db?.sessionEntityDao()?.getRecent(200).orEmpty() }.getOrDefault(emptyList())
            focusCadenceState = DashboardCalculators.buildFocusCadenceState(sessions)

            val edges = runCatching { ConceptGraphLogic.loadEdges(context) }.getOrDefault(emptyList())
            val formulas = runCatching { db?.formulaBankDao()?.getRecent(100).orEmpty() }.getOrDefault(emptyList())
            val rootChapter = formulas.firstOrNull()?.chapter
                ?: edges.firstOrNull()?.source
                ?: ""
            genealogyTree = FormulaGenealogyBuilder.buildTree(rootChapter, edges, formulas)

            inkDnaMetrics = InkDnaAnalyzer.analyze(emptyList())
            replayTimeline = LectureReplayTimeline.fromStrokes(emptyList())
        }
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
                    text = "X-Ray · Trap Radar · Syllabus Pulse · Focus Cadence",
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
            XRayDashboardScreen(state = xRayState)
            TrapRadarDashboardScreen(state = trapRadarState)
            SyllabusPulseDashboardScreen(state = syllabusPulseState)
            FocusCadenceDashboardScreen(state = focusCadenceState)
            FormulaGenealogyView(tree = genealogyTree)
            InkDnaView(metrics = inkDnaMetrics)
            LectureReplayView(timeline = replayTimeline)
        }
    }
}
