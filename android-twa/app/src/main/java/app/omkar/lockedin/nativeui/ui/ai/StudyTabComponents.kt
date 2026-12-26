package app.omkar.lockedin.nativeui.ui.ai

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.content.res.Configuration
import androidx.compose.foundation.layout.displayCutoutPadding
import app.omkar.lockedin.nativeui.adaptive.AdaptiveTwoPane
import app.omkar.lockedin.nativeui.adaptive.LocalWindowSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.ChapterStage
import app.omkar.lockedin.nativeui.data.ChapterStageStore
import app.omkar.lockedin.nativeui.data.LectureCheckpointBookmarkLogic
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles
import app.omkar.lockedin.nativeui.ui.theme.LocalRadius
import app.omkar.lockedin.nativeui.ui.theme.LocalSpacing

private data class StudySegment(
    val key: String,
    val labelRes: Int,
    val icon: ImageVector
)

private val STUDY_SEGMENTS = listOf(
    StudySegment("ai", R.string.study_tab_ai_tutor, Icons.Rounded.AutoAwesome),
    StudySegment("youtube", R.string.study_tab_youtube, Icons.Rounded.PlayArrow),
    StudySegment("pyq", R.string.study_tab_pyq, Icons.Rounded.Quiz),
    StudySegment("mistakes", R.string.study_tab_mistakes, Icons.Rounded.BugReport),
    StudySegment("doubts", R.string.study_tab_doubts, Icons.Rounded.History)
)

@Composable
fun StudySegmentedControl(
    selectedTab: String,
    onSelectTab: (String) -> Unit,
    primaryColor: Color,
    surfaceColor: Color,
    borderColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    modifier: Modifier = Modifier
) {
    val spacing = LocalSpacing.current
    val radius = LocalRadius.current
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = spacing.m, vertical = 6.dp)
            .heightIn(max = 44.dp)
            .height(44.dp)
            .clip(RoundedCornerShape(radius.l))
            .background(surfaceColor)
            .border(1.dp, borderColor, RoundedCornerShape(radius.l))
            .padding(3.dp)
    ) {
        val useScroll = maxWidth < 430.dp
        val rowModifier = if (useScroll) {
            Modifier
                .fillMaxSize()
                .horizontalScroll(rememberScrollState())
        } else {
            Modifier.fillMaxSize()
        }
        Row(
            modifier = rowModifier,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            STUDY_SEGMENTS.forEach { seg ->
                val selected = selectedTab == seg.key
                val contentColor = if (selected) textPrimary else textSecondary
                val itemModifier = if (useScroll) {
                    Modifier
                        .widthIn(min = 84.dp)
                        .fillMaxHeight()
                } else {
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                }
                Row(
                    modifier = itemModifier
                        .clip(RoundedCornerShape(radius.m))
                        .background(if (selected) primaryColor else Color.Transparent)
                        .clickable { onSelectTab(seg.key) }
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = seg.icon,
                        contentDescription = null, // decorative
                        tint = contentColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Text(
                        text = stringResource(seg.labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun StudyDoubtsHistoryPane(
    history: List<DoubtHistoryEntry>,
    onOpenEntry: (DoubtHistoryEntry) -> Unit,
    onSaveToRevision: (DoubtHistoryEntry) -> Unit,
    onClearHistory: () -> Unit,
    onAskNewDoubt: () -> Unit,
    modifier: Modifier = Modifier
) {
    val roles = LocalColorRoles.current
    val spacing = LocalSpacing.current
    val radius = LocalRadius.current
    val context = LocalContext.current
    val activeChapterKey = remember(history) {
        history.firstOrNull()?.subject?.trim()?.takeIf { it.isNotEmpty() } ?: "General"
    }
    var chapterStage by remember(activeChapterKey) {
        mutableStateOf(ChapterStageStore.getStage(context, activeChapterKey))
    }
    var latestCheckpoint by remember {
        mutableStateOf(
            StudyHistoryStore.getLectureCheckpointsForDate(context).firstOrNull()
        )
    }

    val windowSize = LocalWindowSize.current
    val isLandscape = windowSize.useNavRail
    var selectedEntryId by remember(history) { mutableStateOf(history.firstOrNull()?.id) }
    val selectedEntry = remember(history, selectedEntryId) {
        history.firstOrNull { it.id == selectedEntryId } ?: history.firstOrNull()
    }
    val listPane: @Composable (Modifier) -> Unit = { listMod ->
    LazyColumn(
        modifier = listMod
            .fillMaxSize()
            .then(if (isLandscape) Modifier.displayCutoutPadding() else Modifier),
        contentPadding = PaddingValues(
            start = if (isLandscape) spacing.xl else spacing.l,
            end = spacing.l,
            top = if (isLandscape) spacing.s else spacing.m,
            bottom = if (isLandscape) 96.dp else 120.dp
        ),
        verticalArrangement = Arrangement.spacedBy(if (isLandscape) spacing.s else 10.dp)
    ) {
        item(key = "chapter_stage_toggle") {
            ChapterStageToggle(
                chapterTitle = activeChapterKey,
                stage = chapterStage,
                onSelectStage = { newStage: ChapterStage ->
                    chapterStage = newStage
                    ChapterStageStore.setStage(context, activeChapterKey, newStage)
                    if (newStage == ChapterStage.REVISED) {
                        app.omkar.lockedin.nativeui.habits.AchievementEngine.onChapterCompleted(context, activeChapterKey)
                    }
                }
            )
        }
        item(key = "lecture_checkpoint_resume") {
            LectureCheckpointResumeCard(
                latest = latestCheckpoint,
                onSaveBookmark = { ts, topic, doubt ->
                    val prompt = LectureCheckpointBookmarkLogic.buildCheckpointNote(ts, topic, doubt)
                    latestCheckpoint = StudyHistoryStore.recordLectureCheckpoint(
                        ctx = context,
                        subject = topic.ifBlank { activeChapterKey },
                        elapsedLabel = ts,
                        prompt = prompt
                    )
                }
            )
        }
        if (history.isEmpty()) {
            item(key = "empty_doubts") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null, // decorative
                            tint = roles.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No saved doubts yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = roles.onSurface
                        )
                        Text(
                            text = "Ask a question in AI Tutor to save explanations here for revision.",
                            style = MaterialTheme.typography.bodySmall,
                            color = roles.onSurfaceVariant
                        )
                        Button(onClick = onAskNewDoubt) {
                            Text(stringResource(R.string.study_ask_ai_tutor))
                        }
                    }
                }
            }
        } else {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Doubts (${history.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = roles.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = onClearHistory) {
                    Text(stringResource(R.string.ai_clear), color = roles.onSurfaceVariant)
                }
            }
        }
        items(history, key = { it.id }) { entry ->
            val isSelected = windowSize.supportsTwoPane && selectedEntry?.id == entry.id
            val reducedMotion = app.omkar.lockedin.nativeui.motion.LocalReducedMotion.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(
                        animationSpec = if (reducedMotion) snap() else spring()
                    )
                    .clip(RoundedCornerShape(radius.l))
                    .background(if (isSelected) roles.primary.copy(alpha = 0.10f) else roles.surface)
                    .border(
                        width = 1.dp,
                        color = if (isSelected) roles.primary.copy(alpha = 0.6f) else roles.outline,
                        shape = RoundedCornerShape(radius.l)
                    )
                    .clickable {
                        if (windowSize.supportsTwoPane) {
                            selectedEntryId = entry.id
                        } else {
                            onOpenEntry(entry)
                        }
                    }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${entry.subject} · ${MarkdownLatexParser.formatTutorModeLabel(entry.mode)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = roles.primary
                )
                Text(
                    text = MarkdownLatexParser.stripMarkdownForPreview(entry.question),
                    style = MaterialTheme.typography.titleSmall,
                    color = roles.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = MarkdownLatexParser.stripMarkdownForPreview(entry.answer),
                    style = MaterialTheme.typography.bodySmall,
                    color = roles.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.s)) {
                    OutlinedButton(onClick = { onOpenEntry(entry) }) {
                        Text(stringResource(R.string.study_open))
                    }
                    TextButton(onClick = { onSaveToRevision(entry) }) {
                        Text(stringResource(R.string.study_save_card))
                    }
                }
            }
        }
        }
    }
    }
    if (windowSize.supportsTwoPane && history.isNotEmpty()) {
        AdaptiveTwoPane(
            windowSize = windowSize,
            dividerColor = roles.outline,
            listWeight = 0.44f,
            detailWeight = 0.56f,
            modifier = modifier,
            listPane = listPane,
            detailPane = { detailMod ->
                val detail = selectedEntry
                Column(
                    modifier = detailMod
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = spacing.m),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (detail == null) {
                        Text(
                            text = "Select a saved doubt to preview.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = roles.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "${detail.subject} · ${MarkdownLatexParser.formatTutorModeLabel(detail.mode)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = roles.primary
                        )
                        Text(
                            text = MarkdownLatexParser.stripMarkdownForPreview(detail.question),
                            style = MaterialTheme.typography.titleMedium,
                            color = roles.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = MarkdownLatexParser.stripMarkdownForPreview(detail.answer),
                            style = MaterialTheme.typography.bodyMedium,
                            color = roles.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.s)) {
                            Button(onClick = { onOpenEntry(detail) }) {
                                Text(stringResource(R.string.study_open))
                            }
                            OutlinedButton(onClick = { onSaveToRevision(detail) }) {
                                Text(stringResource(R.string.study_save_card))
                            }
                        }
                    }
                }
            }
        )
    } else {
        listPane(modifier)
    }
}
