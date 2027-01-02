package app.omkar.lockedin.nativeui.ui.notebook
import app.omkar.lockedin.R
import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.state.ActionableEmptyState
import androidx.compose.ui.semantics.Role

import app.omkar.lockedin.nativeui.ui.theme.LockedInColors

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import app.omkar.lockedin.nativeui.ui.rooms.NotesPowerStore
import app.omkar.lockedin.nativeui.ui.rooms.NotesStorage
import app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LocalRadius
import app.omkar.lockedin.nativeui.ui.theme.LocalSpacing
import java.io.File
import kotlin.math.roundToInt

/* ---------- shared tiny page renderer (used by search, presentation, split view) ---------- */

private fun hydratedPage(deck: NoteDeck?, index: Int): NotePage? {
    val page = deck?.pages?.getOrNull(index) ?: return null
    return NotesStorage.hydratePage(page)
}

@Composable
private fun NotesPageThumb(
    deck: NoteDeck?,
    pageIndex: Int,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    val roles = LocalColorRoles.current
    val radius = LocalRadius.current
    val page = remember(deck, pageIndex) { hydratedPage(deck, pageIndex) }
    androidx.compose.foundation.Canvas(
        modifier
            .clip(RoundedCornerShape(radius.s))
            .background(if (highlight) LockedInColors.MidnightGoldAccent else roles.surface)
            .border(1.dp, if (highlight) LockedInColors.MidnightGoldAccent2 else roles.outline, RoundedCornerShape(radius.s))
    ) {
        val w = size.width
        val h = size.height
        page?.strokes?.forEach { stroke ->
            if (stroke.isEraser || stroke.isTape) return@forEach
            val ink = Color(stroke.colorArgb)
            val pts = stroke.points
            if (pts.size == 1) {
                drawCircle(ink, radius = 1.6f, center = androidx.compose.ui.geometry.Offset(pts[0].x * w, pts[0].y * h))
            } else {
                pts.zipWithNext().forEach { (a, b) ->
                    drawLine(
                        color = ink,
                        start = androidx.compose.ui.geometry.Offset(a.x * w, a.y * h),
                        end = androidx.compose.ui.geometry.Offset(b.x * w, b.y * h),
                        strokeWidth = 1.4f
                    )
                }
            }
        }
    }
}

/* ---------- R3 Step 2: handwriting search ---------- */

@Composable
fun NotesSearchPanel(
    decks: List<NoteDeck>,
    onOpenHit: (deckId: String, pageIndex: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    var query by remember { mutableStateOf("") }
    val hits = remember(query, decks) {
        if (query.isBlank()) emptyList() else NotesPowerStore.searchNotebooks(context, query)
    }
    Column(modifier.fillMaxSize().padding(horizontal = Dimens.space3, vertical = 8.dp)) {
        BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.radiusSm))
                .background(palette.surface)
                .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                .padding(Dimens.space3),
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
            decorationBox = { inner ->
                if (query.isBlank()) Text(stringResource(R.string.notes_search_handwriting_hint), color = palette.textSecondary)
                inner()
            }
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(Dimens.space2)) {
            items(
                items = hits,
                key = { "${it.deckId}:${it.pageId}" },
                contentType = { "search_hit" }
            ) { hit ->
                val deck = remember(decks, hit.deckId) { decks.firstOrNull { it.id == hit.deckId } }
                val onHitClick = remember(hit.deckId, hit.pageIndex) {
                    { onOpenHit(hit.deckId, hit.pageIndex) }
                }
                val annotated = buildAnnotatedString {
                    append(hit.snippet)
                    NotesPowerStore.findMatch(hit.snippet, query)?.let { (start, end) ->
                        if (start in 0..end && end <= hit.snippet.length) {
                            withStyle(SpanStyle(background = LockedInColors.TranslucentAmber300, color = LockedInColors.TranslucentBlue90018)) {
                                append(hit.snippet.substring(start, end))
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(palette.surface)
                        .clickable(role = Role.Button, onClick = onHitClick)
                        .padding(Dimens.space2),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NotesPageThumb(deck, hit.pageIndex, Modifier.size(52.dp, 68.dp), highlight = true)
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${hit.deckTitle} · ${hit.folderName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Page ${hit.pageIndex + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                        Text(annotated, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary, maxLines = 3)
                    }
                }
            }
            if (query.isNotBlank() && hits.isEmpty()) {
                item {
                    ActionableEmptyState(
                        title = "No matching notes found",
                        body = "No indexed handwriting or text matched \"$query\". Try fewer keywords or clear the search query.",
                        actionLabel = "Clear Filters",
                        onAction = { query = "" }
                    )
                }
            }
        }
    }
}

/* ---------- R3 Step 3: per-page audio ---------- */

@SuppressLint("MissingPermission")
@Composable
fun PageAudioStrip(
    pageId: String,
    audioPath: String,
    audioDurationMs: Long,
    onAttach: (path: String, durationMs: Long) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    isLocked: Boolean = false
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    if (isLocked) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.radiusSm))
                .background(palette.surface)
                .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                .padding(Dimens.space3),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = "Audio encrypted", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
            Text(
                text = LockedNoteArtifactPolicy.ENCRYPTED_AUDIO_LABEL,
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )
        }
        return
    }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var recording by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var recordedMs by remember { mutableLongStateOf(audioDurationMs) }
    var outFile by remember { mutableStateOf<File?>(null) }
    var currentPath by remember { mutableStateOf(audioPath) }

    LaunchedEffect(audioPath) {
        if (audioPath != currentPath) {
            currentPath = audioPath
            recordedMs = audioDurationMs
        }
    }

    fun startRecording() {
        val now = System.currentTimeMillis()
        val file = File(NotesStorage.mediaDir(context), NotesPowerStore.pageAudioFileName(pageId, now))
        try {
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION") MediaRecorder()
            }
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setAudioSamplingRate(22050)
            rec.setAudioEncodingBitRate(64000)
            rec.setOutputFile(file.absolutePath)
            rec.prepare()
            rec.start()
            recorder = rec
            outFile = file
            recording = true
        } catch (_: Throwable) {
            recorder = null
            recording = false
            if (file.exists()) file.delete()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) return@rememberLauncherForActivityResult
        startRecording()
    }

    fun stopRecording() {
        val rec = recorder ?: return
        try {
            rec.stop()
        } catch (_: Throwable) {
            // Intentional: stop() throws if recorder captured too little data.
        }
        try { rec.release() } catch (_: Throwable) { /* best-effort MediaRecorder cleanup */ }
        recorder = null
        recording = false
        val file = outFile
        outFile = null
        if (file != null && file.exists() && file.length() > 0L) {
            val duration = try {
                val mp = MediaPlayer()
                mp.setDataSource(file.absolutePath)
                mp.prepare()
                val d = mp.duration.toLong()
                mp.release()
                d
            } catch (_: Throwable) { 0L }
            recordedMs = duration
            currentPath = file.absolutePath
            onAttach(file.absolutePath, duration)
        } else {
            file?.delete()
        }
    }

    fun togglePlayback() {
        if (playing) {
            try { player?.pause() } catch (_: Throwable) { /* best-effort pause on teardown */ }
            playing = false
            return
        }
        val path = currentPath
        if (path.isBlank() || !File(path).exists()) return
        try {
            val mp = MediaPlayer()
            mp.setDataSource(path)
            mp.setOnCompletionListener {
                try { it.release() } catch (_: Throwable) { /* best-effort MediaPlayer release */ }
                player = null
                playing = false
                progress = 0f
            }
            mp.prepare()
            mp.start()
            player = mp
            playing = true
            recordedMs = mp.duration.toLong().coerceAtLeast(1L)
        } catch (_: Throwable) {
            player = null
            playing = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try { recorder?.stop() } catch (_: Throwable) { /* may already be stopped */ }
            try { recorder?.release() } catch (_: Throwable) { /* best-effort release */ }
            try { player?.release() } catch (_: Throwable) { /* best-effort release */ }
        }
    }

    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
            .padding(Dimens.space2)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.notes_page_audio_title), style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
            Spacer(Modifier.weight(1f))
            if (recording) {
                IconButton(onClick = { stopRecording() }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Stop, "Stop recording", tint = LockedInColors.Rose400Alt)
                }
            } else {
                IconButton(
                    onClick = {
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                            startRecording()
                        } else {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Mic, "Record page audio", tint = palette.textPrimary)
                }
            }
            if (currentPath.isNotBlank()) {
                IconButton(onClick = { togglePlayback() }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if (playing) "Pause" else "Play",
                        tint = palette.textPrimary
                    )
                }
                IconButton(onClick = { onClear(); currentPath = "" }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, "Delete audio", tint = palette.textSecondary)
                }
            }
        }
        if (currentPath.isNotBlank()) {
            Slider(
                value = progress,
                onValueChange = {
                    progress = it
                    try { player?.seekTo((it * recordedMs).roundToInt()) } catch (_: Throwable) { /* player not prepared */ }
                },
                valueRange = 0f..1f,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "${NotesPowerStore.formatAudioDuration((progress * recordedMs).toLong())} / ${NotesPowerStore.formatAudioDuration(recordedMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        } else if (recording) {
            Text(stringResource(R.string.notes_recording_hint), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
        }
    }
}

/* ---------- R3 Step 6: version history ---------- */

@Composable
private fun VersionPreview(deckId: String, versionId: String) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    val preview = remember(deckId, versionId) {
        val raw = NotesPowerStore.readVersion(context, deckId, versionId)
        val deck = raw?.let(NotesPowerStore::restoreVersion)
        val text = deck?.pages?.firstNotNullOfOrNull { it.recognizedText.takeIf(String::isNotBlank) }
        Triple(deck?.title.orEmpty(), deck?.pages?.size ?: 0, text.orEmpty())
    }
    Column {
        Text(preview.first.ifBlank { "Untitled notebook" }, color = palette.textPrimary, style = MaterialTheme.typography.bodySmall)
        Text(stringResource(R.string.notes_page_count, preview.second), color = palette.textSecondary, style = MaterialTheme.typography.labelSmall)
        if (preview.third.isNotBlank()) {
            Text(
                preview.third.take(80),
                color = palette.textSecondary,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun NotesVersionHistoryPanel(
    viewModel: NotebookViewModel,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    var versions by remember { mutableStateOf(viewModel.listNoteVersions()) }
    val deckId = remember { viewModel.state.value.activeDeck?.id.orEmpty() }
    Column(modifier.fillMaxWidth().padding(Dimens.space3)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.notes_version_history_title), style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close", tint = palette.textPrimary) }
        }
        Text(stringResource(R.string.notes_version_history_subtitle), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(
                items = versions,
                key = { it.id },
                contentType = { "version_item" }
            ) { version ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusXs))
                        .background(palette.surface)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(NotesPowerStore.versionLabel(version.createdAtMs), color = palette.textPrimary)
                        Text(stringResource(R.string.notes_snapshot_kb, version.byteSize / 1024), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        VersionPreview(deckId, version.id)
                    }
                    TextButton(onClick = {
                        if (viewModel.restoreNoteVersion(version.id)) {
                            versions = viewModel.listNoteVersions()
                            onDismiss()
                        }
                    }) { Text(stringResource(R.string.notes_restore)) }
                }
            }
        }
    }
}

/* ---------- R3 Step 5: presentation mode ---------- */

@Composable
fun NotesPresentationDialog(
    deck: NoteDeck,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val pulses = remember { mutableStateListOf<Triple<Float, Float, Long>>() }
    val pagerState = rememberPagerState(initialPage = deck.safePageIndex, pageCount = { deck.pages.size })

    DisposableEffect(Unit) {
        val window = (context as? android.app.Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previousBrightness = window?.attributes?.screenBrightness
        if (window != null && controller != null) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            window.attributes = window.attributes.apply {
                screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
            }
        }
        onDispose {
            if (window != null && controller != null) {
                controller.show(WindowInsetsCompat.Type.systemBars())
                if (previousBrightness != null) {
                    window.attributes = window.attributes.apply { screenBrightness = previousBrightness }
                }
            }
        }
    }
    BackHandler(enabled = true) { onExit() }

    Dialog(
        onDismissRequest = onExit,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true)
    ) {
        Box(
            modifier
                .fillMaxSize()
                .background(LockedInColors.TranslucentBlue90014)
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        val x = change.position.x / size.width.toFloat().coerceAtLeast(1f)
                        val y = change.position.y / size.height.toFloat().coerceAtLeast(1f)
                        pulses.add(Triple(x, y, System.currentTimeMillis()))
                    }
                }
        ) {
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { pageIndex ->
                PresentationPage(deck, pageIndex)
            }
            pulses.forEach { (x, y, born) ->
                LaunchedEffect(born) {
                    kotlinx.coroutines.delay(650L)
                    pulses.removeAll { it.third == born }
                }
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    drawCircle(
                        color = LockedInColors.TranslucentPink400,
                        radius = 14f,
                        center = androidx.compose.ui.geometry.Offset(x * size.width, y * size.height)
                    )
                    drawCircle(
                        color = LockedInColors.TranslucentPink400,
                        radius = 30f,
                        center = androidx.compose.ui.geometry.Offset(x * size.width, y * size.height),
                        style = Stroke(width = 2f)
                    )
                }
            }
            IconButton(
                onClick = onExit,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(Dimens.space3)
                    .size(48.dp)
                    .clip(RoundedCornerShape(Dimens.radiusLg))
                    .background(LockedInColors.TranslucentSlate9004)
            ) {
                Icon(Icons.Rounded.Close, "Exit presentation", tint = Color.White)
            }
            Text(
                "Swipe pages · drag for laser · back to exit",
                style = MaterialTheme.typography.labelSmall,
                color = LockedInColors.PureWhite,
                modifier = Modifier.align(Alignment.BottomCenter).padding(Dimens.space4)
            )
        }
    }
}

@Composable
private fun PresentationPage(deck: NoteDeck, pageIndex: Int) {
    val page = remember(deck, pageIndex) { hydratedPage(deck, pageIndex) }
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val scale = minOf(w / 1000f, h / 1414f).coerceAtMost(1.6f)
        val ox = (w - 1000f * scale) / 2f
        val oy = (h - 1414f * scale) / 2f
        drawRect(LockedInColors.TranslucentAmber50, androidx.compose.ui.geometry.Offset(ox, oy), androidx.compose.ui.geometry.Size(1000f * scale, 1414f * scale))
        page?.strokes?.forEach { stroke ->
            if (stroke.isEraser) return@forEach
            val ink = Color(stroke.colorArgb)
            val pts = stroke.points
            if (stroke.isTape || stroke.shape == "tape") {
                if (pts.size >= 2) {
                    val a = pts.first()
                    val b = pts.last()
                    drawRect(
                        ink,
                        androidx.compose.ui.geometry.Offset(ox + minOf(a.x, b.x) * 1000f * scale, oy + minOf(a.y, b.y) * 1414f * scale),
                        androidx.compose.ui.geometry.Size(
                            kotlin.math.abs(b.x - a.x) * 1000f * scale,
                            kotlin.math.abs(b.y - a.y) * 1414f * scale
                        )
                    )
                }
                return@forEach
            }
            if (pts.size == 1) {
                drawCircle(ink, radius = 2f, center = androidx.compose.ui.geometry.Offset(ox + pts[0].x * 1000f * scale, oy + pts[0].y * 1414f * scale))
            } else {
                pts.zipWithNext().forEach { (a, b) ->
                    drawLine(
                        ink,
                        androidx.compose.ui.geometry.Offset(ox + a.x * 1000f * scale, oy + a.y * 1414f * scale),
                        androidx.compose.ui.geometry.Offset(ox + b.x * 1000f * scale, oy + b.y * 1414f * scale),
                        strokeWidth = (stroke.thickness * scale).coerceAtLeast(1.5f)
                    )
                }
            }
        }
    }
}

/* ---------- R3 Step 8: split view (notes + PDF on wide screens) ---------- */

@Composable
fun NotesSplitViewPanel(
    deck: NoteDeck,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    var pdfPaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var pdfPage by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        loading = true
        pdfPaths = emptyList()
        // Offline-first: render locally through Android PdfRenderer into mediaDir.
        val rendered = mutableListOf<String>()
        for (i in 0 until 40) {
            val path = NotesStorage.importPdfPageAsMedia(context, uri, i, maxDimensionPx = 1400) ?: break
            rendered.add(path)
        }
        pdfPaths = rendered
        loading = false
        pdfPage = 0
    }

    Column(modifier.fillMaxSize().background(palette.bg).padding(Dimens.space3)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.notes_split_view_title), style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Spacer(Modifier.weight(1f))
            Button(onClick = { pdfLauncher.launch("application/pdf") }) { Text(stringResource(R.string.notes_open_pdf)) }
            IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close split view", tint = palette.textPrimary) }
        }
        Row(
            modifier = Modifier.fillMaxSize().padding(top = Dimens.space2),
            horizontalArrangement = Arrangement.spacedBy(Dimens.space3)
        ) {
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Text(stringResource(R.string.notes_split_notebook_label, deck.title), color = palette.textSecondary, style = MaterialTheme.typography.labelMedium)
                val noteBitmap = remember(deck.id, deck.safePageIndex) {
                    NotesStorage.renderNotePageToBitmap(context, deck, deck.safePageIndex)
                }
                if (noteBitmap != null) {
                    androidx.compose.foundation.Image(
                        bitmap = noteBitmap,
                        contentDescription = "Notebook page ${deck.safePageIndex + 1}",
                        modifier = Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(Dimens.radiusXs)),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    NotesPageThumb(deck, deck.safePageIndex, Modifier.fillMaxWidth().height(320.dp))
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Text("PDF", color = palette.textSecondary, style = MaterialTheme.typography.labelMedium)
                when {
                    loading -> CircularProgressIndicator(Modifier.padding(Dimens.space4))
                    pdfPaths.isEmpty() -> Text(stringResource(R.string.notes_split_pick_pdf_hint), color = palette.textSecondary)
                    else -> {
                        val path = pdfPaths[pdfPage.coerceIn(0, pdfPaths.lastIndex)]
                        val bitmap = remember(path) { NotesStorage.loadDownsampledImageBitmap(context, path, maxDimensionPx = 1200) }
                        if (bitmap != null) {
                            androidx.compose.foundation.Image(
                                bitmap = bitmap,
                                contentDescription = "PDF page ${pdfPage + 1}",
                                modifier = Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(Dimens.radiusXs)),
                                contentScale = ContentScale.Fit
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space2), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            pdfPaths.forEachIndexed { idx, _ ->
                                TextButton(onClick = { pdfPage = idx }) { Text("${idx + 1}") }
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ---------- compact power-tool bar injected into the notebook header ---------- */

@Composable
fun NotesPowerBar(
    syncStatus: NotesSyncStatus,
    onMerge: () -> Unit,
    onPresent: () -> Unit,
    onVersions: () -> Unit,
    onAudio: () -> Unit,
    onSplit: (() -> Unit)?,
    onScan: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val compactPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 2.dp)
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        NotesSyncChip(syncStatus, onMerge, Modifier.padding(end = 2.dp))
        TextButton(onClick = onPresent, contentPadding = compactPadding) {
            Text(stringResource(R.string.notes_action_present), style = MaterialTheme.typography.labelSmall, color = palette.primaryBright, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        TextButton(onClick = onVersions, contentPadding = compactPadding) {
            Text(stringResource(R.string.notes_action_history), style = MaterialTheme.typography.labelSmall, color = palette.primaryBright, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        TextButton(onClick = onAudio, contentPadding = compactPadding) {
            Text(stringResource(R.string.notes_action_audio), style = MaterialTheme.typography.labelSmall, color = palette.primaryBright, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        if (onSplit != null) {
            TextButton(onClick = onSplit, contentPadding = compactPadding) {
                Text(stringResource(R.string.notes_action_split), style = MaterialTheme.typography.labelSmall, color = palette.primaryBright, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
        if (onScan != null) {
            TextButton(onClick = onScan, contentPadding = compactPadding) {
                Text("Scan", style = MaterialTheme.typography.labelSmall, color = palette.primaryBright, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
    }
}

/* ---------- Step 7: visible sync state chip ---------- */

@Composable
fun NotesSyncChip(status: NotesSyncStatus, onMerge: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalLockedInPalette.current
    val tint = when (status.state) {
        NotesSyncState.SYNCED -> LockedInColors.Green400
        NotesSyncState.SYNCING -> LockedInColors.MidnightGoldAccent2
        NotesSyncState.CONFLICT -> LockedInColors.TranslucentAmber4002
        NotesSyncState.OFFLINE -> palette.textSecondary
    }
    Row(
        modifier
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
            .clickable(onClick = onMerge)
            .padding(horizontal = Dimens.space2, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.space1)
    ) {
        if (status.state == NotesSyncState.SYNCING) {
            CircularProgressIndicator(Modifier.size(12.dp), color = tint, strokeWidth = 1.5.dp)
        }
        Text(NotesPowerSync.statusLabel(status.state), color = tint, style = MaterialTheme.typography.labelSmall)
    }
}
