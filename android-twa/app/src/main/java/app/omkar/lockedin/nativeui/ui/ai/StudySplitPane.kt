package app.omkar.lockedin.nativeui.ui.ai

import app.omkar.lockedin.nativeui.haptics.hapticClickable

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.widget.Toast
import app.omkar.lockedin.nativeui.data.FlashcardItem
import app.omkar.lockedin.nativeui.data.RevisionDeck
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.data.YouTubeResumeEntry
import app.omkar.lockedin.nativeui.data.YouTubeResumeStorage
import app.omkar.lockedin.nativeui.ui.ai.mastery.LectureDigestScreen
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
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
import kotlinx.coroutines.launch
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.audio.UiSoundPlayer
import app.omkar.lockedin.nativeui.data.StudyVideo
import app.omkar.lockedin.nativeui.ui.ai.companion.AiCompanionDrawer
import app.omkar.lockedin.nativeui.ui.ai.companion.CompanionMood
import app.omkar.lockedin.nativeui.ui.ai.companion.CompanionZone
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
import androidx.core.net.toUri

/** Player presentation mode. Split Study is landscape-only (see [TheaterLayoutLogic.effectiveMode]). */
enum class TheaterMode { CINEMA, SPLIT }

enum class SplitTab(val label: String) {
    NOTES("Notes"),
    SCRATCHPAD("Scratchpad"),
    ASK_AI("Ask AI"),
    COMPANION("AI Guide"),
    RESUME("Resume")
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

enum class NoteTag(val label: String, val wire: String) {
    FORMULA("Formula", "FORMULA"),
    TRAP("Trap", "TRAP"),
    REVISE("Revise", "REVISE");

    companion object {
        fun fromWire(raw: String?): NoteTag? =
            entries.firstOrNull { it.wire.equals(raw?.trim(), ignoreCase = true) }
    }
}

data class TimestampedNote(
    val id: String,
    val videoId: String,
    /** Video second the note was taken at. Tapping a note seeks here. */
    val second: Float,
    val text: String,
    val createdAtMs: Long,
    val tag: NoteTag? = null
)

object TimestampedNoteLogic {
    fun shouldAutoPauseOnDraftChange(
        previousDraft: String,
        newDraft: String,
        isVideoPlaying: Boolean
    ): Boolean = isVideoPlaying && previousDraft.isEmpty() && newDraft.isNotEmpty()

    fun createNote(
        videoId: String,
        second: Float,
        rawText: String,
        tag: NoteTag?,
        nowMs: Long,
        id: String
    ): TimestampedNote? {
        val clean = rawText.trim()
        val resolvedText = when {
            clean.isNotEmpty() -> clean
            tag != null -> tag.label
            else -> return null
        }
        val safeSecond = if (second.isFinite()) second.coerceAtLeast(0f) else 0f
        return TimestampedNote(
            id = id,
            videoId = videoId,
            second = safeSecond,
            text = resolvedText,
            createdAtMs = nowMs,
            tag = tag
        )
    }
}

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
            val base = "${note.id}|${note.second}|${note.createdAtMs}|${escape(note.text)}"
            if (note.tag != null) "$base|TAG:${note.tag.wire}" else base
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
                val lastPart = parts.last()
                val parsedTag = if (parts.size >= 5 && lastPart.startsWith("TAG:")) {
                    NoteTag.fromWire(lastPart.removePrefix("TAG:"))
                } else {
                    null
                }
                val textParts = if (parts.size >= 5 && lastPart.startsWith("TAG:")) {
                    parts.subList(3, parts.size - 1)
                } else {
                    parts.drop(3)
                }
                add(
                    TimestampedNote(
                        id = id,
                        videoId = "",
                        second = second.coerceAtLeast(0f),
                        text = textParts.joinToString("|"),
                        createdAtMs = createdAtMs,
                        tag = parsedTag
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
    selectedTab: SplitTab? = null,
    onSelectTab: ((SplitTab) -> Unit)? = null,
    onPauseVideo: () -> Unit = {},
    focusNoteTrigger: Int = 0,
    onTextInputFocusChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    val haptics = rememberLockedInHaptics()
    val motionScale = rememberMotionDurationScale()
    val prefs = remember(context) { TimestampedNotesStore.prefs(context) }

    var localTab by remember(video.id) { mutableStateOf(SplitTab.NOTES) }
    val tab = selectedTab ?: localTab
    val setTab: (SplitTab) -> Unit = { next ->
        if (onSelectTab != null) onSelectTab(next) else localTab = next
    }
    var notes by remember(video.id) { mutableStateOf(TimestampedNotesStore.load(prefs, video.id)) }
    // R2 follow-up: Lecture Digest over this video's timestamped notes.
    var showLectureDigest by remember(video.id) { mutableStateOf(false) }

    if (showLectureDigest) {
        LectureDigestScreen(
            videoId = video.id,
            videoTitle = video.title,
            timestampedNotes = notes.map { it.second.toInt() to it.text },
            onBack = { showLectureDigest = false },
            onOpenDeck = { drafts ->
                val byId = LinkedHashMap<String, FlashcardItem>()
                RevisionDeckStore.loadDeck(context, "mastery")?.cards?.forEach { byId[it.id] = it }
                drafts.forEach { draft ->
                    byId[draft.id] = FlashcardItem(
                        id = draft.id,
                        deckId = "mastery",
                        subject = draft.topic.ifBlank { "General" },
                        front = draft.front,
                        back = draft.back,
                        sourceTag = "Lecture Digest"
                    )
                }
                val masteryDeck = RevisionDeck(deckId = "mastery", title = "Mastery Practice", subject = "All", cards = byId.values.toList())
                val appCtx = context.applicationContext
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                    RevisionDeckStore.saveDeck(appCtx, masteryDeck)
                }
                Toast.makeText(context, "Saved ${drafts.size} card(s) to Mastery Practice", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    Column(
        modifier = modifier
            .background(palette.surface3)
            .border(1.dp, palette.border)
            .padding(Dimens.space2),
        verticalArrangement = Arrangement.spacedBy(Dimens.space2)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isNarrowTabs = maxWidth < 340.dp
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (isNarrowTabs) 4.dp else 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SplitTab.entries.forEach { item ->
                    val selected = tab == item
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) palette.primary else palette.elevated)
                            .hapticClickable {
                                if (tab != item) {
                                    setTab(item)
                                    haptics.textureTick()
                                }
                            }
                            .padding(
                                horizontal = if (isNarrowTabs) 9.dp else 12.dp,
                                vertical = if (isNarrowTabs) 6.dp else 7.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = item.label,
                            style = if (isNarrowTabs) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else palette.textSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        androidx.compose.material3.TextButton(
            onClick = { showLectureDigest = true },
            enabled = notes.isNotEmpty()
        ) {
            Text(
                text = "Lecture Digest",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary,
                maxLines = 1,
                softWrap = false
            )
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
                    isVideoPlaying = isVideoPlaying,
                    focusNoteTrigger = focusNoteTrigger,
                    onPauseVideo = onPauseVideo,
                    onTextInputFocusChanged = onTextInputFocusChanged,
                    onSeek = onSeek,
                    onAddNote = { text, tag ->
                        val note = TimestampedNoteLogic.createNote(
                            videoId = video.id,
                            second = currentSecond,
                            rawText = text,
                            tag = tag,
                            nowMs = System.currentTimeMillis(),
                            id = UUID.randomUUID().toString()
                        ) ?: return@TimestampedNotesTab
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

                SplitTab.RESUME -> ResumeTab(
                    video = video,
                    currentSecond = currentSecond,
                    aiViewModel = aiViewModel,
                    onSeek = onSeek,
                    onOpenAskTab = { setTab(SplitTab.ASK_AI) },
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
    isVideoPlaying: Boolean,
    focusNoteTrigger: Int,
    onPauseVideo: () -> Unit,
    onTextInputFocusChanged: (Boolean) -> Unit,
    onSeek: (Float) -> Unit,
    onAddNote: (String, NoteTag?) -> Unit,
    onDeleteNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    var draft by remember { mutableStateOf("") }
    var selectedTag by remember { mutableStateOf<NoteTag?>(null) }
    val stamp = TheaterLayoutLogic.formatTimestamp(currentSecond)
    val noteFocusRequester = remember { FocusRequester() }

    LaunchedEffect(focusNoteTrigger) {
        if (focusNoteTrigger > 0) {
            if (isVideoPlaying) onPauseVideo()
            runCatching { noteFocusRequester.requestFocus() }
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
        OutlinedTextField(
            value = draft,
            onValueChange = { next ->
                if (TimestampedNoteLogic.shouldAutoPauseOnDraftChange(draft, next, isVideoPlaying)) {
                    onPauseVideo()
                }
                draft = next
            },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(noteFocusRequester)
                .onFocusChanged { focusState ->
                    onTextInputFocusChanged(focusState.isFocused)
                    if (focusState.isFocused && isVideoPlaying) {
                        onPauseVideo()
                    }
                },
            placeholder = { Text(stringResource(R.string.study_note_at_placeholder, stamp)) },
            maxLines = 2
        )
        // 1-tap tag chips (Formula / Trap / Revise) — pauses video on tap
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NoteTag.entries.forEach { tag ->
                val active = selectedTag == tag
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (active) palette.primary else palette.elevated)
                        .border(
                            1.dp,
                            if (active) palette.primaryBright else palette.border,
                            RoundedCornerShape(50)
                        )
                        .hapticClickable {
                            if (isVideoPlaying) onPauseVideo()
                            selectedTag = if (active) null else tag
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = tag.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) Color.White else palette.textSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
        Button(
            onClick = {
                val tagToSave = selectedTag
                val clean = draft.trim()
                if (clean.isNotEmpty() || tagToSave != null) {
                    onAddNote(clean, tagToSave)
                    draft = ""
                    selectedTag = null
                }
            },
            enabled = draft.isNotBlank() || selectedTag != null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.study_add_note_at, stamp))
        }
        if (notes.isEmpty()) {
            Text(
                text = "No notes yet. Typing or picking a tag auto-pauses the lecture and stamps the current second.",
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
                            .hapticClickable { onSeek(note.second) }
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
                        note.tag?.let { noteTag ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(palette.accent.copy(alpha = 0.22f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = noteTag.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.accent,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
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
    var lassoMode by remember(videoId) { mutableStateOf(false) }
    var activePoints by remember(videoId) { mutableStateOf<List<NormalizedPoint>>(emptyList()) }
    var lassoPoints by remember(videoId) { mutableStateOf<List<NormalizedPoint>>(emptyList()) }
    var canvasSize by remember(videoId) { mutableStateOf(IntSize.Zero) }

    val latestStrokes by rememberUpdatedState(strokes)
    val latestEraser by rememberUpdatedState(eraser)
    val latestLasso by rememberUpdatedState(lassoMode)
    val penColorArgb = remember(palette.textPrimary) {
        palette.textPrimary.toArgb().toLong() and 0xFFFFFFFFL
    }

    fun persist(updated: List<SharedStroke>) {
        strokes = updated
        prefs.edit()
            .putString(TimestampedNotesStore.scratchKey(videoId), WhiteboardModel.serializePersonalStrokes(updated))
            .apply()
    }

    fun eraseStrokesInsideLasso(polygon: List<NormalizedPoint>) {
        if (polygon.size < 3) return
        val minX = polygon.minOf { it.x }
        val maxX = polygon.maxOf { it.x }
        val minY = polygon.minOf { it.y }
        val maxY = polygon.maxOf { it.y }
        val kept = latestStrokes.filterNot { stroke ->
            stroke.points.any { pt -> pt.x in minX..maxX && pt.y in minY..maxY }
        }
        if (kept.size != latestStrokes.size) persist(kept)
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
        // I-2: Minimal toolbar (Pen / Eraser / Lasso / Undo) isolated from video gesture layer.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = { eraser = false; lassoMode = false },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f)
            ) { Text(if (!eraser && !lassoMode) "● Pen" else "Pen", maxLines = 1, softWrap = false) }
            OutlinedButton(
                onClick = { eraser = !eraser; if (eraser) lassoMode = false },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f)
            ) { Text(if (eraser) "● Eraser" else "Eraser", maxLines = 1, softWrap = false) }
            OutlinedButton(
                onClick = { lassoMode = !lassoMode; if (lassoMode) eraser = false },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f)
            ) { Text(if (lassoMode) "● Lasso" else "Lasso", maxLines = 1, softWrap = false) }
            OutlinedButton(
                onClick = { persist(latestStrokes.dropLast(1)) },
                enabled = strokes.isNotEmpty(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f)
            ) { Text(stringResource(R.string.study_undo), maxLines = 1, softWrap = false) }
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
                    when {
                        latestLasso -> lassoPoints = listOf(pt)
                        latestEraser -> persist(WhiteboardModel.erasePartialStrokes(latestStrokes, pt))
                        else -> activePoints = listOf(pt)
                    }
                },
                onDrag = { change, _ ->
                    change.consume()
                    val pt = toNormalized(change.position)
                    when {
                        latestLasso -> {
                            val last = lassoPoints.lastOrNull()
                            if (last == null || hypot((pt.x - last.x).toDouble(), (pt.y - last.y).toDouble()) >= 0.008) {
                                lassoPoints = lassoPoints + pt
                            }
                        }
                        latestEraser -> persist(WhiteboardModel.erasePartialStrokes(latestStrokes, pt))
                        else -> {
                            val last = activePoints.lastOrNull()
                            if (last == null ||
                                hypot((pt.x - last.x).toDouble(), (pt.y - last.y).toDouble()) >= 0.003
                            ) {
                                activePoints = activePoints + pt
                            }
                        }
                    }
                },
                onDragEnd = {
                    if (latestLasso) {
                        eraseStrokesInsideLasso(lassoPoints)
                        lassoPoints = emptyList()
                    } else {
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
                    }
                },
                onDragCancel = {
                    activePoints = emptyList()
                    lassoPoints = emptyList()
                }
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
                if (lassoPoints.size > 1) {
                    val lp = Path().apply {
                        moveTo(lassoPoints[0].x * w, lassoPoints[0].y * h)
                        for (i in 1 until lassoPoints.size) lineTo(lassoPoints[i].x * w, lassoPoints[i].y * h)
                    }
                    drawPath(lp, color = Color(0xFF6366F1), style = Stroke(width = 2.dp.toPx()))
                }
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
    LaunchedEffect(video.id, currentSecond.toInt()) {
        aiViewModel.setVideoContext(
            videoTitle = video.title,
            channelName = video.channelName,
            subject = video.subject,
            chapter = video.chapter,
            positionSeconds = entrySecond
        )
    }
    AiDoubtScreen(
        uiState = aiState,
        onRefresh = aiViewModel::refreshConfigAndStream,
        onSelectSubject = aiViewModel::selectSubject,
        onSelectMode = aiViewModel::selectMode,
        onQuestionChange = aiViewModel::updateQuestion,
        onSubmitDoubt = aiViewModel::submitDoubt,
        onExplainThisMoment = aiViewModel::explainThisMoment,
        onAttachImage = aiViewModel::attachImage,
        onClearAttachment = aiViewModel::clearAttachment,
        onCancelDoubt = aiViewModel::cancelDoubt,
        onSaveToRevision = aiViewModel::saveEntryToRevisionDeck,
        onOpenHistoryEntry = aiViewModel::openHistoryEntry,
        onClearHistory = aiViewModel::clearHistory,
        onOpenByokSettings = onOpenByokSettings,
        onToggleSearchAllNotesOffline = aiViewModel::setSearchAllNotesOffline,
        modifier = modifier
    )
}

/**
 * Milestone D13: saved YouTube positions with 1-tap Resume / Ask / Clip.
 * Persisted by [YouTubeResumeStorage] so it survives app switches.
 */
@Composable
private fun ResumeTab(
    video: StudyVideo,
    currentSecond: Float,
    aiViewModel: AiDoubtViewModel,
    onSeek: (Float) -> Unit,
    onOpenAskTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    val clipboard = LocalClipboardManager.current
    var entries by remember { mutableStateOf(YouTubeResumeStorage.list(context)) }
    val refresh: () -> Unit = { entries = YouTubeResumeStorage.list(context) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(Dimens.space2),
        verticalArrangement = Arrangement.spacedBy(Dimens.space2)
    ) {
        Button(
            onClick = {
                val now = System.currentTimeMillis()
                YouTubeResumeStorage.save(
                    context,
                    YouTubeResumeEntry(
                        url = YouTubeResumeStorage.watchUrl(video.id, currentSecond.toInt()),
                        title = video.title,
                        chapter = video.chapter,
                        subject = video.subject,
                        savedAtMs = now,
                        lastPlayedMs = now
                    )
                )
                refresh()
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save & Resume @ ${YouTubeResumeStorage.formatTimestamp(currentSecond.toInt())}")
        }
        TextButton(onClick = {
            val raw = clipboard.getText()?.text?.trim().orEmpty()
            if (raw.contains("youtube.com") || raw.contains("youtu.be")) {
                val now = System.currentTimeMillis()
                YouTubeResumeStorage.save(
                    context,
                    YouTubeResumeEntry(
                        url = raw,
                        title = "Pasted lecture",
                        chapter = video.chapter,
                        subject = video.subject,
                        savedAtMs = now,
                        lastPlayedMs = now
                    )
                )
                refresh()
            } else {
                Toast.makeText(context, "No YouTube link in clipboard", Toast.LENGTH_SHORT).show()
            }
        }) { Text("Paste YouTube link") }
        Text(
            text = "Saved lectures",
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary,
            fontWeight = FontWeight.Bold
        )
        if (entries.isEmpty()) {
            Text(
                text = "Nothing saved yet.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
        entries.forEach { entry ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(palette.elevated)
                    .padding(Dimens.space2),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${entry.chapter} · ${YouTubeResumeStorage.formatTimestamp(entry.timestampSec)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space1)) {
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, entry.url.toUri()))
                            YouTubeResumeStorage.markPlayed(context, entry.url)
                            refresh()
                        }
                    }) { Text("Resume") }
                    TextButton(onClick = {
                        onSeek(entry.timestampSec.toFloat())
                        aiViewModel.selectSubject(entry.subject)
                        aiViewModel.updateQuestion(
                            "Explain from ${YouTubeResumeStorage.formatTimestamp(entry.timestampSec)} " +
                                "of \"${entry.title}\" (${entry.chapter}). I got lost at this point."
                        )
                        onOpenAskTab()
                    }) { Text("Ask") }
                    TextButton(onClick = {
                        val card = FlashcardItem(
                            id = "yt_${video.id}_${entry.timestampSec}",
                            deckId = "video_notes",
                            subject = entry.subject.ifBlank { "General" },
                            front = "${entry.title} @ ${YouTubeResumeStorage.formatTimestamp(entry.timestampSec)}",
                            back = "${entry.chapter}\n${entry.url}",
                            sourceTag = "YouTube Resume",
                            sourceId = "yt_${video.id}_${entry.timestampSec}",
                            sourceType = "VIDEO_NOTE"
                        )
                        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                            RevisionDeckStore.addAutoCard(
                                context = context,
                                deckId = "video_notes",
                                card = card,
                                deckTitle = "Video Notes"
                            )
                        }
                        Toast.makeText(context, "Clipped to Video Notes", Toast.LENGTH_SHORT).show()
                    }) { Text("Clip") }
                    TextButton(onClick = {
                        YouTubeResumeStorage.remove(context, entry.url)
                        refresh()
                    }) { Text("Delete") }
                }
            }
        }
    }
}
