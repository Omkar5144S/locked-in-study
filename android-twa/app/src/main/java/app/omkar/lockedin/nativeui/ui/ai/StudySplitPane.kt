package app.omkar.lockedin.nativeui.ui.ai

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.R
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.audio.UiSoundPlayer
import app.omkar.lockedin.nativeui.data.StudyVideo
import app.omkar.lockedin.nativeui.ui.ai.companion.AiCompanionDrawer
import app.omkar.lockedin.nativeui.ui.ai.companion.CompanionMood
import app.omkar.lockedin.nativeui.ui.ai.companion.CompanionZone
import app.omkar.lockedin.nativeui.ui.ai.companion.RoamingCompanionMascot
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.GeometricFocusOrb
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInMotion
import app.omkar.lockedin.nativeui.ui.theme.rememberLockedInHaptics
import app.omkar.lockedin.nativeui.ui.theme.rememberMotionDurationScale
import java.util.Locale
import java.util.UUID
import kotlin.math.hypot

/** Player presentation mode. Split Study is landscape-only (see [TheaterLayoutLogic.effectiveMode]). */
enum class TheaterMode { CINEMA, SPLIT }

enum class SplitTab(val label: String) {
    NOTES("Notes"),
    SCRATCHPAD("Scratchpad"),
    ASK_AI("Ask AI"),
    COMPANION("AI Guide")
}

/**
 * Pure layout/number rules for Theater mode (v2.0.7). Kept Android-free so the
 * unit tests exercise the real arithmetic: rail widths, drawer sizing, the
 * landscape gate, and timestamp formatting.
 */
object TheaterLayoutLogic {
    const val DRAWER_FRACTION = 0.35f
    const val DRAWER_MIN_WIDTH_DP = 280f
    const val DRAWER_SLIDE_DAMPING = 0.8f
    const val TAB_CROSSFADE_MS = 120
    const val CONTROLS_AUTO_HIDE_MS = 3000L

    /** Drawer is 35% of the container width, never narrower than 280 dp. */
    fun drawerWidthDp(containerWidthDp: Float): Float {
        if (containerWidthDp <= 0f) return DRAWER_MIN_WIDTH_DP
        val width = maxOf(containerWidthDp * DRAWER_FRACTION, DRAWER_MIN_WIDTH_DP)
        return width.coerceAtMost(containerWidthDp)
    }

    /** Split Study exists only in landscape. Portrait always stays Cinema. */
    fun effectiveMode(mode: TheaterMode, isLandscape: Boolean): TheaterMode =
        if (mode == TheaterMode.SPLIT && isLandscape) TheaterMode.SPLIT else TheaterMode.CINEMA

    /** 754 -> "12:34", 3661 -> "1:01:01". Negative input clamps to "0:00". */
    fun formatTimestamp(totalSeconds: Float): String {
        val safe = if (totalSeconds.isFinite()) totalSeconds.coerceAtLeast(0f) else 0f
        val total = safe.toInt()
        val hours = total / 3600
        val minutes = (total % 3600) / 60
        val seconds = total % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }
}

data class TimestampedNote(
    val id: String,
    val videoId: String,
    /** Video second the note was taken at. Tapping a note seeks here. */
    val second: Float,
    val text: String,
    val createdAtMs: Long
)

/**
 * Per-video timestamped notes in SharedPreferences. Line format:
 * `id|second|createdAtMs|escapedText` — the same pipe family as
 * [WhiteboardModel.serializePersonalStrokes], with backslash escaping so note
 * text may contain pipes, backslashes and newlines. No org.json: the unit
 * tests run this codec on the plain JVM.
 */
object TimestampedNotesStore {
    const val PREFS_NAME = "study_split_prefs"

    fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun notesKey(videoId: String) = "notes_$videoId"
    fun scratchKey(videoId: String) = "scratch_$videoId"

    fun load(prefs: SharedPreferences, videoId: String): List<TimestampedNote> =
        decode(prefs.getString(notesKey(videoId), null)).map { it.copy(videoId = videoId) }

    fun save(prefs: SharedPreferences, videoId: String, notes: List<TimestampedNote>) {
        prefs.edit().putString(notesKey(videoId), encode(notes)).apply()
    }

    fun encode(notes: List<TimestampedNote>): String =
        notes.joinToString(separator = "\n") { note ->
            "${note.id}|${note.second}|${note.createdAtMs}|${escape(note.text)}"
        }

    fun decode(raw: String?): List<TimestampedNote> {
        if (raw.isNullOrBlank()) return emptyList()
        return buildList {
            for (line in raw.lineSequence()) {
                if (line.isBlank()) continue
                val parts = splitEscaped(line)
                if (parts.size < 4) continue
                val id = parts[0].trim()
                if (id.isBlank()) continue
                val second = parts[1].toFloatOrNull()?.takeIf { it.isFinite() } ?: continue
                val createdAtMs = parts[2].toLongOrNull() ?: 0L
                add(
                    TimestampedNote(
                        id = id,
                        videoId = "",
                        second = second.coerceAtLeast(0f),
                        text = parts.drop(3).joinToString("|"),
                        createdAtMs = createdAtMs
                    )
                )
            }
        }.sortedWith(compareBy({ it.second }, { it.createdAtMs }))
    }

    private fun escape(text: String): String = buildString(text.length) {
        for (ch in text) {
            when (ch) {
                '\\' -> append("\\\\")
                '|' -> append("\\|")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                else -> append(ch)
            }
        }
    }

    private fun splitEscaped(line: String): List<String> {
        val out = ArrayList<String>()
        val current = StringBuilder()
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '\\' && i + 1 < line.length -> {
                    when (line[i + 1]) {
                        'n' -> current.append('\n')
                        'r' -> current.append('\r')
                        else -> current.append(line[i + 1])
                    }
                    i += 2
                }
                ch == '|' -> {
                    out.add(current.toString())
                    current.setLength(0)
                    i++
                }
                else -> {
                    current.append(ch)
                    i++
                }
            }
        }
        out.add(current.toString())
        return out
    }
}

@Composable
internal fun TheaterModePill(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalLockedInPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) palette.primary else Color.Black.copy(alpha = 0.35f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = Color.White,
            maxLines = 1
        )
    }
}

/**
 * Split Study drawer (v2.0.7 Step 3): Notes / Scratchpad / Ask AI tabs.
 * The video keeps playing beside it; the host owns the player reference and
 * receives seeks via [onSeek].
 */
@Composable
fun StudySplitPane(
    video: StudyVideo,
    currentSecond: Float,
    onSeek: (Float) -> Unit,
    aiViewModel: AiDoubtViewModel,
    onOpenByokSettings: () -> Unit = {},
    companionVisible: Boolean = true,
    companionDocked: Boolean = true,
    companionMood: CompanionMood = CompanionMood.IDLE,
    companionZone: CompanionZone = CompanionZone.DOCK,
    companionCue: String? = null,
    onCompanionDockToggle: (Boolean) -> Unit = {},
    onCompanionSignal: (CompanionZone, CompanionMood, String?) -> Unit = { _, _, _ -> },
    isVideoPlaying: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    val haptics = rememberLockedInHaptics()
    val motionScale = rememberMotionDurationScale()
    val prefs = remember(context) { TimestampedNotesStore.prefs(context) }

    var tab by remember(video.id) { mutableStateOf(SplitTab.NOTES) }
    var notes by remember(video.id) { mutableStateOf(TimestampedNotesStore.load(prefs, video.id)) }

    Column(
        modifier = modifier
            .background(palette.surface3)
            .border(1.dp, palette.border)
            .padding(Dimens.space2),
        verticalArrangement = Arrangement.spacedBy(Dimens.space2)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SplitTab.entries.forEach { item ->
                val selected = tab == item
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) palette.primary else palette.elevated)
                        .clickable {
                            if (tab != item) {
                                tab = item
                                haptics.textureTick()
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.White else palette.textSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        if (companionVisible) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(palette.surface1)
                    .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (companionDocked || isVideoPlaying) {
                    GeometricFocusOrb(
                        size = 28.dp,
                        active = companionMood != CompanionMood.IDLE || isVideoPlaying,
                        reducedMotion = motionScale == 0f
                    )
                }
                RoamingCompanionMascot(
                    visible = true,
                    docked = companionDocked,
                    mood = companionMood,
                    zone = companionZone,
                    customCue = companionCue,
                    onDockToggle = onCompanionDockToggle
                )
            }
        }

        val crossfadeMs = LockedInMotion.duration(TheaterLayoutLogic.TAB_CROSSFADE_MS, motionScale)
        AnimatedContent(
            targetState = tab,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                (fadeIn(animationSpec = tween(crossfadeMs)) togetherWith
                    fadeOut(animationSpec = tween(crossfadeMs)))
            },
            label = "split_drawer_tab"
        ) { selected ->
            when (selected) {
                SplitTab.NOTES -> TimestampedNotesTab(
                    notes = notes,
                    currentSecond = currentSecond,
                    onSeek = onSeek,
                    onAddNote = { text ->
                        val note = TimestampedNote(
                            id = UUID.randomUUID().toString(),
                            videoId = video.id,
                            second = currentSecond.coerceAtLeast(0f),
                            text = text,
                            createdAtMs = System.currentTimeMillis()
                        )
                        val updated = (notes + note).sortedBy { it.second }
                        notes = updated
                        TimestampedNotesStore.save(prefs, video.id, updated)
                        UiSoundPlayer.playNoteSaved(context)
                        haptics.confirm()
                    },
                    onDeleteNote = { id ->
                        val updated = notes.filterNot { it.id == id }
                        notes = updated
                        TimestampedNotesStore.save(prefs, video.id, updated)
                    },
                    modifier = Modifier.fillMaxSize()
                )

                SplitTab.SCRATCHPAD -> ScratchpadTab(
                    videoId = video.id,
                    prefs = prefs,
                    modifier = Modifier.fillMaxSize()
                )

                SplitTab.ASK_AI -> AskAiTab(
                    video = video,
                    currentSecond = currentSecond,
                    aiViewModel = aiViewModel,
                    onOpenByokSettings = onOpenByokSettings,
                    modifier = Modifier.fillMaxSize()
                )

                SplitTab.COMPANION -> AiCompanionDrawer(
                    video = video,
                    onSeek = onSeek,
                    onCompanionSignal = onCompanionSignal,
                    currentSecond = currentSecond,
                    isVideoPlaying = isVideoPlaying,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun TimestampedNotesTab(
    notes: List<TimestampedNote>,
    currentSecond: Float,
    onSeek: (Float) -> Unit,
    onAddNote: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    var draft by remember { mutableStateOf("") }
    val stamp = TheaterLayoutLogic.formatTimestamp(currentSecond)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.study_note_at_placeholder, stamp)) },
            maxLines = 2
        )
        Button(
            onClick = {
                val clean = draft.trim()
                if (clean.isNotEmpty()) {
                    onAddNote(clean)
                    draft = ""
                }
            },
            enabled = draft.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.study_add_note_at, stamp))
        }
        if (notes.isEmpty()) {
            Text(
                text = "No notes yet. A note stores the current video second — tap one later to seek back to it.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = Dimens.space1),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(notes, key = { it.id }) { note ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(palette.elevated)
                            .clickable { onSeek(note.second) }
                            .padding(horizontal = Dimens.space2, vertical = Dimens.space2),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.primary.copy(alpha = 0.28f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = TheaterLayoutLogic.formatTimestamp(note.second),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = note.text,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = { onDeleteNote(note.id) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Delete note",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
    }
}

/**
 * Small ink canvas for quick workings beside the video. Strokes are created
 * and serialized through [WhiteboardModel] and persisted per video ID, so the
 * scratchpad reopens exactly as the student left it.
 */
@Composable
private fun ScratchpadTab(videoId: String, prefs: SharedPreferences, modifier: Modifier = Modifier) {
    val palette = LocalLockedInPalette.current
    var strokes by remember(videoId) {
        mutableStateOf(
            WhiteboardModel.deserializePersonalStrokes(prefs.getString(TimestampedNotesStore.scratchKey(videoId), null))
        )
    }
    var eraser by remember(videoId) { mutableStateOf(false) }
    var activePoints by remember(videoId) { mutableStateOf<List<NormalizedPoint>>(emptyList()) }
    var canvasSize by remember(videoId) { mutableStateOf(IntSize.Zero) }

    val latestStrokes by rememberUpdatedState(strokes)
    val latestEraser by rememberUpdatedState(eraser)
    val penColorArgb = remember(palette.textPrimary) {
        palette.textPrimary.toArgb().toLong() and 0xFFFFFFFFL
    }

    fun persist(updated: List<SharedStroke>) {
        strokes = updated
        prefs.edit()
            .putString(TimestampedNotesStore.scratchKey(videoId), WhiteboardModel.serializePersonalStrokes(updated))
            .apply()
    }

    fun toNormalized(offset: Offset): NormalizedPoint {
        val w = canvasSize.width.coerceAtLeast(1).toFloat()
        val h = canvasSize.height.coerceAtLeast(1).toFloat()
        return NormalizedPoint(
            x = (offset.x / w).coerceIn(0f, 1f),
            y = (offset.y / h).coerceIn(0f, 1f)
        )
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = { persist(latestStrokes.dropLast(1)) },
                enabled = strokes.isNotEmpty(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f)
            ) { Text(stringResource(R.string.study_undo), maxLines = 1, softWrap = false) }
            OutlinedButton(
                onClick = { eraser = !eraser },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f)
            ) { Text(if (eraser) "Pen" else "Eraser", maxLines = 1, softWrap = false) }
            OutlinedButton(
                onClick = { persist(emptyList()) },
                enabled = strokes.isNotEmpty(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f)
            ) { Text(stringResource(R.string.ai_clear), maxLines = 1, softWrap = false) }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.radiusSm))
                .background(palette.elevated)
                .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                .onSizeChanged { canvasSize = it }
                .pointerInput(videoId) {
            detectDragGestures(
                onDragStart = { offset ->
                    val pt = toNormalized(offset)
                    if (latestEraser) {
                        persist(WhiteboardModel.erasePartialStrokes(latestStrokes, pt))
                    } else {
                        activePoints = listOf(pt)
                    }
                },
                onDrag = { change, _ ->
                    change.consume()
                    val pt = toNormalized(change.position)
                    if (latestEraser) {
                        persist(WhiteboardModel.erasePartialStrokes(latestStrokes, pt))
                    } else {
                        val last = activePoints.lastOrNull()
                        if (last == null ||
                            hypot((pt.x - last.x).toDouble(), (pt.y - last.y).toDouble()) >= 0.003
                        ) {
                            activePoints = activePoints + pt
                        }
                    }
                },
                onDragEnd = {
                    val points = activePoints
                    if (points.isNotEmpty()) {
                        val stroke = WhiteboardModel.newStroke(
                            colorArgb = penColorArgb,
                            thickness = 6f,
                            points = points
                        )
                        persist(latestStrokes + stroke)
                    }
                    activePoints = emptyList()
                },
                onDragCancel = { activePoints = emptyList() }
            )
        }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                fun drawStroke(pts: List<NormalizedPoint>, colorArgb: Long, thickness: Float) {
                    if (pts.isEmpty()) return
                    val color = Color(colorArgb.toInt())
                    val widthPx = thickness.coerceIn(1f, 24f)
                    if (pts.size == 1) {
                        drawCircle(
                            color = color,
                            radius = widthPx / 2f,
                            center = Offset(pts[0].x * w, pts[0].y * h)
                        )
                        return
                    }
                    val path = Path().apply {
                        moveTo(pts[0].x * w, pts[0].y * h)
                        for (i in 1 until pts.size) {
                            lineTo(pts[i].x * w, pts[i].y * h)
                        }
                    }
                    drawPath(
                        path = path,
                        color = color,
                        style = Stroke(width = widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                for (stroke in strokes) {
                    if (!stroke.isEraser) drawStroke(stroke.points, stroke.colorArgb, stroke.thickness)
                }
                drawStroke(activePoints, penColorArgb, 6f)
            }
            if (strokes.isEmpty() && activePoints.isEmpty()) {
                Text(
                    text = "Draw workings here — saved for this lecture.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    modifier = Modifier.align(Alignment.Center).padding(Dimens.space3)
                )
            }
        }
    }
}

@Composable
private fun AskAiTab(
    video: StudyVideo,
    currentSecond: Float,
    aiViewModel: AiDoubtViewModel,
    onOpenByokSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aiState by aiViewModel.uiState.collectAsState()
    val entrySecond by rememberUpdatedState(currentSecond)
    LaunchedEffect(video.id) {
        aiViewModel.prefillFromVideo(video.title, video.channelName, entrySecond)
    }
    AiDoubtScreen(
        uiState = aiState,
        onRefresh = aiViewModel::refreshConfigAndStream,
        onSelectSubject = aiViewModel::selectSubject,
        onSelectMode = aiViewModel::selectMode,
        onQuestionChange = aiViewModel::updateQuestion,
        onSubmitDoubt = aiViewModel::submitDoubt,
        onCancelDoubt = aiViewModel::cancelDoubt,
        onSaveToRevision = aiViewModel::saveEntryToRevisionDeck,
        onOpenHistoryEntry = aiViewModel::openHistoryEntry,
        onClearHistory = aiViewModel::clearHistory,
        onOpenByokSettings = onOpenByokSettings,
        modifier = modifier
    )
}
