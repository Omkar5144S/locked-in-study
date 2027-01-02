package app.omkar.lockedin.nativeui.ui.ai

import app.omkar.lockedin.nativeui.haptics.hapticClickable
import app.omkar.lockedin.core.design.VividTokens
import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.R

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import app.omkar.lockedin.nativeui.adaptive.LocalWindowSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.omkar.lockedin.BuildConfig
import app.omkar.lockedin.nativeui.data.StudyVideo
import app.omkar.lockedin.nativeui.data.YouTubeCatalog
import app.omkar.lockedin.nativeui.data.YouTubeStudyCatalogStore
import app.omkar.lockedin.nativeui.data.YouTubeStudyLogic
import app.omkar.lockedin.nativeui.ui.ai.companion.CompanionMood
import app.omkar.lockedin.nativeui.ui.ai.companion.CompanionZone
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInMotion
import app.omkar.lockedin.nativeui.ui.theme.adaptiveLayoutMetrics
import app.omkar.lockedin.nativeui.haptics.rememberLockedInHaptics
import app.omkar.lockedin.nativeui.ui.theme.rememberMotionDurationScale
import coil.compose.SubcomposeAsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import androidx.core.net.toUri

@Composable
fun YouTubeStudyScreen(
    modifier: Modifier = Modifier,
    initialVideoId: String? = null,
    onInitialVideoHandled: () -> Unit = {},
    onOpenVideo: ((StudyVideo, List<StudyVideo>) -> Unit)? = null
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    val store = remember(context) { YouTubeStudyCatalogStore(context.applicationContext) }
    val prefs = remember(context) { context.getSharedPreferences("youtube_study", Context.MODE_PRIVATE) }

    var catalog by remember { mutableStateOf(YouTubeCatalog(0, emptyList(), emptyList())) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    var selectedCategory by remember { mutableStateOf("All") }
    var selectedChannelId by remember { mutableStateOf<String?>(null) }
    var searchExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var selectedVideo by remember { mutableStateOf<StudyVideo?>(null) }
    var watchedSeconds by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var progressVersion by remember { mutableIntStateOf(0) }

    val gridState = rememberLazyGridState()

    LaunchedEffect(reloadKey) {
        loadError = null
        catalog = runCatching { store.loadBundled() }.getOrElse { e ->
            loadError = e.message ?: e::class.simpleName ?: "Unknown error"
            YouTubeCatalog(0, emptyList(), emptyList())
        }
        store.refreshIfDue(BuildConfig.YOUTUBE_CATALOG_URL)?.let {
            catalog = it
            loadError = null
        }
    }

    LaunchedEffect(initialVideoId, catalog.videos) {
        if (!initialVideoId.isNullOrBlank() && catalog.videos.isNotEmpty()) {
            val target = catalog.videos.firstOrNull { it.id == initialVideoId }
            if (target != null) {
                YouTubeStudyLogic.saveLastWatched(prefs, target)
                watchedSeconds = YouTubeStudyLogic.progress(prefs, target.id)
                if (onOpenVideo != null) {
                    onOpenVideo(target, YouTubeStudyLogic.nextInChapterList(catalog.videos, target))
                } else {
                    selectedVideo = target
                }
            }
            onInitialVideoHandled()
        }
    }

    val visibleVideos = remember(catalog.videos) {
        YouTubeStudyLogic.filterUnclassified(catalog.videos, showUnclassified = false)
    }
    val subjects = remember(visibleVideos) { YouTubeStudyLogic.subjects(visibleVideos) }
    val chips = remember(subjects) { listOf("All", "PYQ", "Continue") + subjects }
    val visibleChannels = remember(catalog.channels, selectedCategory) {
        when {
            selectedCategory.equals("All", true) ||
                selectedCategory.equals("PYQ", true) ||
                selectedCategory.equals("Continue", true) -> catalog.channels
            else -> catalog.channels.filter { it.subject.equals(selectedCategory, ignoreCase = true) }
        }
    }

    val categoryFiltered = remember(visibleVideos, selectedCategory, selectedChannelId, progressVersion) {
        val byCat = YouTubeStudyLogic.filterByCategory(visibleVideos, selectedCategory) { id ->
            YouTubeStudyLogic.progress(prefs, id)
        }
        val chId = selectedChannelId
        if (chId.isNullOrBlank()) byCat else byCat.filter { it.channelId == chId }
    }
    val searchedVideos = remember(categoryFiltered, query) {
        YouTubeStudyLogic.search(categoryFiltered, query)
    }
    val continueWatching = remember(searchedVideos, progressVersion) {
        YouTubeStudyLogic.continueWatching(searchedVideos) { id ->
            YouTubeStudyLogic.progress(prefs, id)
        }
    }
    val recommendedVideos = remember(searchedVideos, continueWatching, context) {
        if (selectedCategory.equals("Continue", ignoreCase = true)) {
            emptyList()
        } else {
            val continueIds = continueWatching.mapTo(HashSet()) { it.id }
            val remaining = searchedVideos.filterNot { it.id in continueIds }
            val profilePrefs = context.getSharedPreferences("lockedin_prefs", Context.MODE_PRIVATE)
            val streamPrefs = context.getSharedPreferences("academic_streams_prefs", Context.MODE_PRIVATE)
            val examTarget = profilePrefs.getString("student_target", "JEE").orEmpty()
            val streamId = streamPrefs.getString(
                app.omkar.lockedin.nativeui.data.AcademicStreams.KEY_ACADEMIC_STREAM,
                app.omkar.lockedin.nativeui.data.AcademicStreamId.SCIENCE_JEE_NEET.id
            ).orEmpty()
            YouTubeStudyLogic.rankForExamStream(remaining, examTarget, streamId)
        }
    }

    fun openVideo(video: StudyVideo) {
        YouTubeStudyLogic.saveLastWatched(prefs, video)
        watchedSeconds = YouTubeStudyLogic.progress(prefs, video.id)
        if (onOpenVideo != null) {
            onOpenVideo(video, YouTubeStudyLogic.nextInChapterList(catalog.videos, video))
        } else {
            selectedVideo = video
        }
    }

    val windowSize = LocalWindowSize.current
    val isLandscape = windowSize.widthDp > windowSize.heightDp
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        // Top bar with expandable search
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .then(
                    if (isLandscape && !searchExpanded) {
                        Modifier.heightIn(max = 44.dp)
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = Dimens.space4, vertical = if (isLandscape) 2.dp else Dimens.space2),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (searchExpanded) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(stringResource(R.string.yt_search_hint)) },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = {
                            if (query.isNotEmpty()) {
                                query = ""
                            } else {
                                searchExpanded = false
                            }
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                )
            } else {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "YouTube Study",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Catalog only · No rabbit holes",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
                IconButton(onClick = { searchExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search lectures",
                        tint = palette.textPrimary
                    )
                }
            }
        }

        // Category chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = Dimens.space4, vertical = Dimens.space1),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            chips.forEach { chip ->
                val isSelected = selectedCategory == chip
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (isSelected) palette.primary else palette.elevated)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) palette.primary else palette.border,
                            shape = RoundedCornerShape(50)
                        )
                        .hapticClickable {
                            selectedCategory = chip
                            selectedChannelId = null
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = chip,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) Color.White else palette.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        // Curated study channels strip (data-driven from assets/youtube-catalog.json)
        if (visibleChannels.isNotEmpty() && !searchExpanded) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                contentPadding = PaddingValues(horizontal = Dimens.space4),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visibleChannels, key = { "ch_${it.id}" }) { channel ->
                    val chSelected = selectedChannelId == channel.id
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(if (chSelected) palette.primaryDim else palette.surface1)
                            .border(
                                width = 1.dp,
                                color = if (chSelected) palette.primaryBright else palette.border,
                                shape = RoundedCornerShape(Dimens.radiusSm)
                            )
                            .hapticClickable {
                                selectedChannelId = if (chSelected) null else channel.id
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "${channel.name} · ${channel.subject}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (chSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (chSelected) palette.textPrimary else palette.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        when {
            loadError != null && catalog.videos.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(Dimens.space4),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null, // decorative
                        tint = palette.primaryBright,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Could not load lectures",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = loadError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { reloadKey++ }) {
                            Text(stringResource(R.string.yt_retry))
                        }
                        OutlinedButton(onClick = {
                            val diag = "YouTubeStudy catalog load failed: ${loadError.orEmpty()}\nversion=${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.yt_diagnostics_title), diag))
                            Toast.makeText(context, "Diagnostics copied", Toast.LENGTH_SHORT).show()
                        }) {
                            Text(stringResource(R.string.yt_copy_diagnostics))
                        }
                    }
                }
            }

            searchedVideos.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(Dimens.space4),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null, // decorative
                        tint = palette.primaryBright,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (query.isNotBlank()) "No lectures match" else "No lectures here yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (query.isNotBlank()) {
                            "Try a different keyword or clear search."
                        } else if (selectedCategory == "Continue") {
                            "Start watching a lecture to resume it here."
                        } else {
                            "Check another subject."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    if (query.isNotBlank() || selectedCategory != "All") {
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = {
                            query = ""
                            searchExpanded = false
                            selectedCategory = "All"
                        }) {
                            Text(stringResource(R.string.yt_clear_search))
                        }
                    }
                }
            }

            else -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val metrics = adaptiveLayoutMetrics(maxWidth.value.toInt())
                    val columns = if (isLandscape && maxWidth >= 480.dp) {
                        maxOf(metrics.gridColumns, 3)
                    } else {
                        metrics.gridColumns
                    }
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = metrics.horizontalPaddingDp.dp,
                            end = metrics.horizontalPaddingDp.dp,
                            top = Dimens.space2,
                            bottom = 96.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(metrics.gutterDp.dp),
                        verticalArrangement = Arrangement.spacedBy(metrics.gutterDp.dp)
                    ) {
                        if (continueWatching.isNotEmpty()) {
                            item(span = { GridItemSpan(columns) }) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Continue watching",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(continueWatching, key = { "cw_${it.id}" }) { video ->
                                            val savedSec = YouTubeStudyLogic.progress(prefs, video.id)
                                            val fraction = YouTubeStudyLogic.progressFraction(savedSec, video.durationSec)
                                            VideoFeedCard(
                                                video = video,
                                                progressFraction = fraction,
                                                onClick = { openVideo(video) },
                                                modifier = Modifier.width(220.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (recommendedVideos.isNotEmpty()) {
                            item(span = { GridItemSpan(columns) }) {
                                Text(
                                    text = "Recommended for you",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = if (continueWatching.isNotEmpty()) 4.dp else 0.dp)
                                )
                            }
                            items(recommendedVideos, key = { it.id }) { video ->
                                val savedSec = YouTubeStudyLogic.progress(prefs, video.id)
                                val fraction = YouTubeStudyLogic.progressFraction(savedSec, video.durationSec)
                                VideoFeedCard(
                                    video = video,
                                    progressFraction = fraction,
                                    onClick = { openVideo(video) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val activeVideo = selectedVideo
    if (activeVideo != null) {
        val nextList = remember(catalog.videos, activeVideo.id) {
            YouTubeStudyLogic.nextInChapterList(catalog.videos, activeVideo)
        }
        Dialog(
            onDismissRequest = {
                selectedVideo = null
                progressVersion++
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            StudyPlayer(
                video = activeVideo,
                nextVideos = nextList,
                startSeconds = watchedSeconds,
                onProgress = { seconds ->
                    watchedSeconds = seconds
                    YouTubeStudyLogic.saveLastWatched(prefs, activeVideo)
                    prefs.edit().putFloat(YouTubeStudyLogic.progressKey(activeVideo.id), seconds).apply()
                },
                onSelectVideo = { next ->
                    YouTubeStudyLogic.saveLastWatched(prefs, next)
                    selectedVideo = next
                    watchedSeconds = YouTubeStudyLogic.progress(prefs, next.id)
                },
                onBack = {
                    selectedVideo = null
                    progressVersion++
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun VideoFeedCard(
    video: StudyVideo,
    progressFraction: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val durationLabel = remember(video.durationSec) { YouTubeStudyLogic.formatDuration(video.durationSec) }
    val thumbUrl = remember(video.id) { YouTubeStudyLogic.thumbnailUrl(video.id) }
    val fallbackColor = subjectColor(video.subject)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(palette.elevated)
        ) {
            val cardContext = LocalContext.current
            val cardThumbRequest = remember(thumbUrl) {
                ImageRequest.Builder(cardContext)
                    .data(thumbUrl)
                    .size(480, 270)
                    .crossfade(180)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .build()
            }
            SubcomposeAsyncImage(
                model = cardThumbRequest,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.elevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null, // decorative
                            tint = palette.textMuted,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                },
                error = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(fallbackColor.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null, // decorative
                                tint = fallbackColor,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = video.subject,
                                style = MaterialTheme.typography.labelSmall,
                                color = fallbackColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            )

            // Duration badge bottom-right (only when numeric duration is known; "Lecture" lives below thumbnail)
            if (video.durationSec > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.78f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = durationLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Watch progress bar across bottom of thumbnail
            if (progressFraction > 0f) {
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.dp),
                    color = palette.primary,
                    trackColor = Color.Black.copy(alpha = 0.45f)
                )
            }
        }

        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (video.durationSec <= 0) {
                    "${video.channelName} · ${video.chapter} · Lecture"
                } else {
                    "${video.channelName} · ${video.chapter}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun subjectColor(subject: String): Color = when (subject.trim().lowercase()) {
    "physics" -> VividTokens.current.accentPrimary
    "chemistry" -> EmeraldFocus
    "maths", "mathematics" -> AmberStreak
    "biology" -> VividTokens.current.deepFocus
    else -> VividTokens.current.accentPrimary
}

@Composable
fun StudyPlayer(
    video: StudyVideo,
    nextVideos: List<StudyVideo>,
    startSeconds: Float,
    onProgress: (Float) -> Unit,
    onSelectVideo: (StudyVideo) -> Unit,
    onBack: () -> Unit,
    aiViewModel: AiDoubtViewModel? = null,
    onOpenByokSettings: () -> Unit = {},
    selectedSplitTab: SplitTab? = null,
    onSelectSplitTab: ((SplitTab) -> Unit)? = null,
    videoPlayPauseToggleToken: Int = 0,
    openTimestampNoteToken: Int = 0,
    onTextInputFocusChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    val windowSize = LocalWindowSize.current
    val isLandscape = windowSize.widthDp > windowSize.heightDp

    var offline by remember(video.id) { mutableStateOf(!isOnline(context)) }
    var ended by remember(video.id) { mutableStateOf(false) }
    var blocked by remember(video.id) { mutableStateOf(false) }

    // v2.0.7 Theater: mode, auto-hiding overlay controls, live position for
    // timestamped notes, and the player handle used to seek from the drawer.
    val haptics = rememberLockedInHaptics()
    val motionScale = rememberMotionDurationScale()
    val fallbackAiViewModel: AiDoubtViewModel = viewModel()
    val effectiveAiViewModel = aiViewModel ?: fallbackAiViewModel
    var theaterMode by remember(video.id) { mutableStateOf(TheaterMode.CINEMA) }
    var controlsVisible by remember(video.id) { mutableStateOf(true) }
    var controlsTimerKey by remember(video.id) { mutableIntStateOf(0) }
    val pokeControls: () -> Unit = {
        controlsVisible = true
        controlsTimerKey++
    }
    var currentSecond by remember(video.id) { mutableFloatStateOf(startSeconds) }
    var activePlayer by remember(video.id) { mutableStateOf<YouTubePlayer?>(null) }
    var isPlayerPaused by remember(video.id) { mutableStateOf(false) }
    var companionVisible by remember(video.id) { mutableStateOf(false) }
    var companionDocked by remember(video.id) { mutableStateOf(true) }
    var companionMood by remember(video.id) { mutableStateOf(CompanionMood.IDLE) }
    var companionZone by remember(video.id) { mutableStateOf(CompanionZone.DOCK) }
    var companionCue by remember(video.id) { mutableStateOf<String?>(null) }
    var focusNoteTrigger by remember(video.id) { mutableIntStateOf(0) }

    LaunchedEffect(videoPlayPauseToggleToken) {
        if (videoPlayPauseToggleToken > 0) {
            val player = activePlayer ?: return@LaunchedEffect
            if (isPlayerPaused) {
                player.play()
                isPlayerPaused = false
            } else {
                player.pause()
                isPlayerPaused = true
            }
        }
    }

    LaunchedEffect(openTimestampNoteToken) {
        if (openTimestampNoteToken > 0) {
            if (isLandscape && theaterMode != TheaterMode.SPLIT) {
                theaterMode = TheaterMode.SPLIT
            }
            activePlayer?.pause()
            isPlayerPaused = true
            onSelectSplitTab?.invoke(SplitTab.NOTES)
            focusNoteTrigger++
        }
    }

    LaunchedEffect(controlsVisible, controlsTimerKey, video.id) {
        if (controlsVisible) {
            delay(TheaterLayoutLogic.CONTROLS_AUTO_HIDE_MS)
            controlsVisible = false
        }
    }

    // Player entrance (Step 4): subtle scale/fade settled with an 0.8-damping
    // spring; instant when ANIMATOR_DURATION_SCALE is 0.
    var entered by remember(video.id) { mutableStateOf(false) }
    LaunchedEffect(video.id) { entered = true }
    val enterScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.96f,
        animationSpec = if (motionScale == 0f) {
            snap()
        } else {
            spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
        },
        label = "theater_player_enter_scale"
    )
    val enterAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = if (motionScale == 0f) {
            snap()
        } else {
            tween(durationMillis = LockedInMotion.duration(180, motionScale))
        },
        label = "theater_player_enter_alpha"
    )
    val controlsAlpha by animateFloatAsState(
        targetValue = if (controlsVisible) 1f else 0f,
        animationSpec = if (motionScale == 0f) {
            snap()
        } else {
            tween(durationMillis = LockedInMotion.duration(180, motionScale))
        },
        label = "theater_controls_alpha"
    )

    BackHandler(onBack = onBack)

    DisposableEffect(Unit) {
        val activity = app.omkar.lockedin.nativeui.ui.home.ZenLandscapePolicy.findActivity(context)
        val oldOrientation = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR
        onDispose {
            if (activity != null && oldOrientation != null) {
                activity.requestedOrientation = oldOrientation
            }
        }
    }

    LaunchedEffect(video.id) {
        offline = !isOnline(context)
        ended = false
        blocked = false
    }

    val drawerWidthDp = TheaterLayoutLogic.drawerWidthDp(
        windowSize.widthDp.toFloat()
    )
    val effectiveMode = TheaterLayoutLogic.effectiveMode(theaterMode, isLandscape)

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
            .graphicsLayer {
                scaleX = enterScale
                scaleY = enterScale
                alpha = enterAlpha
            }
    ) {
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
    ) {
        Box(
            modifier = (if (isLandscape) {
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            } else {
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
            }).pointerInput(video.id) {
                detectTapGestures {
                    if (controlsVisible) controlsVisible = false else pokeControls()
                }
            },
            contentAlignment = Alignment.Center
        ) {
            if (offline) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Internet needed to play",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White
                    )
                }
            } else {
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    val containerRatio = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else (16f / 9f)
                    val videoModifier = if (containerRatio >= 16f / 9f) {
                        Modifier
                            .fillMaxHeight()
                            .aspectRatio(16f / 9f)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    }
                    androidx.compose.runtime.key(video.id) {
                        AndroidView(
                            modifier = videoModifier,
                            factory = { ctx ->
                                val options = IFramePlayerOptions.Builder()
                                    .controls(1)
                                    .rel(0)
                                    .fullscreen(0)
                                    // YouTube rejects embeds whose Referer is youtube.com itself
                                    // (error 152-4). The library uses this origin as the WebView
                                    // base URL, so it must be a real site we control.
                                    .origin(PLAYER_ORIGIN)
                                    .build()
                                YouTubePlayerView(ctx).apply {
                                    enableAutomaticInitialization = false
                                    initialize(object : AbstractYouTubePlayerListener() {
                                        override fun onReady(youTubePlayer: YouTubePlayer) {
                                            activePlayer = youTubePlayer
                                            val resumeAt = if (startSeconds > 0f) {
                                                YouTubeStudyLogic.resumePosition(startSeconds, video.durationSec)
                                            } else {
                                                0f
                                            }
                                            youTubePlayer.loadVideo(video.id, resumeAt)
                                        }

                                        override fun onCurrentSecond(youTubePlayer: YouTubePlayer, second: Float) {
                                            currentSecond = second
                                            onProgress(second)
                                        }

                                        override fun onStateChange(
                                            youTubePlayer: YouTubePlayer,
                                            state: PlayerConstants.PlayerState
                                        ) {
                                            when (state) {
                                                PlayerConstants.PlayerState.ENDED -> ended = true
                                                PlayerConstants.PlayerState.PAUSED -> {
                                                    isPlayerPaused = true
                                                    companionVisible = true
                                                    companionMood = CompanionMood.PAUSED
                                                    companionZone = CompanionZone.VIDEO_PAUSE
                                                    companionCue = null
                                                }
                                                PlayerConstants.PlayerState.PLAYING -> {
                                                    isPlayerPaused = false
                                                    companionDocked = true
                                                    companionMood = CompanionMood.IDLE
                                                    companionZone = CompanionZone.DOCK
                                                    companionCue = null
                                                }
                                                else -> Unit
                                            }
                                        }

                                        override fun onError(
                                            youTubePlayer: YouTubePlayer,
                                            error: PlayerConstants.PlayerError
                                        ) {
                                            offline = !isOnline(ctx)
                                            // 152/153 arrive as UNKNOWN in this library version,
                                            // so any error while online means the embed was refused.
                                            if (!offline) blocked = true
                                        }
                                    }, true, options)
                                }
                            }
                        )
                    }
                }
            }

            // Back button overlay (safeDrawing applied only to overlay controls)
            if (controlsVisible) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(10.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            }

            // Title + channel in a top gradient scrim (Cinema, Step 2). Fades
            // with the other overlay controls and auto-hides with them.
            if (controlsVisible) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .graphicsLayer { alpha = controlsAlpha }
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.82f), Color.Transparent)
                            )
                        )
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(start = 56.dp, end = Dimens.space4, top = Dimens.space3, bottom = Dimens.space6)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${video.channelName} · ${video.chapter}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Mode switcher (Step 3). Split Study is landscape-only; in
            // portrait the player stays Cinema and this switcher is hidden.
            if (controlsVisible && isLandscape) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = Dimens.space3)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .graphicsLayer { alpha = controlsAlpha }
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TheaterModePill(
                        label = "Cinema",
                        selected = theaterMode == TheaterMode.CINEMA,
                        onClick = {
                            if (theaterMode != TheaterMode.CINEMA) {
                                theaterMode = TheaterMode.CINEMA
                                haptics.confirm()
                            }
                            pokeControls()
                        }
                    )
                    TheaterModePill(
                        label = "Split Study",
                        selected = theaterMode == TheaterMode.SPLIT,
                        onClick = {
                            if (theaterMode != TheaterMode.SPLIT) {
                                theaterMode = TheaterMode.SPLIT
                                companionVisible = true
                                companionDocked = false
                                companionMood = CompanionMood.ROADMAP
                                companionZone = CompanionZone.ROADMAP_NEXT
                                haptics.confirm()
                            }
                            pokeControls()
                        }
                    )
                    TheaterModePill(
                        label = if (effectiveMode == TheaterMode.SPLIT && !companionDocked && companionVisible) "Dock AI" else "AI Guide",
                        selected = effectiveMode == TheaterMode.SPLIT && companionVisible && !companionDocked,
                        onClick = {
                            if (theaterMode != TheaterMode.SPLIT) {
                                theaterMode = TheaterMode.SPLIT
                                companionVisible = true
                                companionDocked = false
                                companionMood = if (isPlayerPaused) CompanionMood.PAUSED else CompanionMood.EXPLAINING
                                companionZone = if (isPlayerPaused) CompanionZone.VIDEO_PAUSE else CompanionZone.WHITEBOARD_STEP
                            } else if (!companionVisible || companionDocked) {
                                companionVisible = true
                                companionDocked = false
                                companionMood = if (isPlayerPaused) CompanionMood.PAUSED else CompanionMood.EXPLAINING
                                companionZone = if (isPlayerPaused) CompanionZone.VIDEO_PAUSE else CompanionZone.WHITEBOARD_STEP
                            } else {
                                companionDocked = true
                            }
                            haptics.confirm()
                            pokeControls()
                        }
                    )
                }
            }

            if (blocked && !offline) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color.Black.copy(alpha = 0.92f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "YouTube blocked in-app playback",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "This lecture still plays in the YouTube app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.75f)
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { openOnYouTube(context, video.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                        ) {
                            Text(stringResource(R.string.yt_watch_on_youtube))
                        }
                    }
                }
            }

            if (ended) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = palette.surface.copy(alpha = 0.96f)
                ) {
                    val nextUp = nextVideos.firstOrNull()
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Lecture complete",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary
                        )
                        Spacer(Modifier.height(8.dp))
                        if (nextUp != null) {
                            Text(
                                text = "Next in ${video.chapter}",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textSecondary
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = nextUp.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = { onSelectVideo(nextUp) },
                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                            ) {
                                Text(stringResource(R.string.yt_play_next))
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                        OutlinedButton(onClick = onBack) {
                            Text(stringResource(R.string.yt_back_to_lectures))
                        }
                    }
                }
            }
        }

        if (!isLandscape) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(Dimens.space4),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${video.channelName} · ${video.chapter} · ${YouTubeStudyLogic.formatDuration(video.durationSec)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }

                if (nextVideos.isNotEmpty()) {
                    item {
                        Text(
                            text = "Next in ${video.chapter}",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    items(nextVideos, key = { "next_${it.id}" }) { next ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(palette.surface)
                                .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                                .hapticClickable { onSelectVideo(next) }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(104.dp)
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(palette.elevated)
                            ) {
                                val nextCtx = LocalContext.current
                                val nextThumbReq = remember(next.id) {
                                    ImageRequest.Builder(nextCtx)
                                        .data(YouTubeStudyLogic.thumbnailUrl(next.id))
                                        .size(208, 117)
                                        .crossfade(150)
                                        .memoryCachePolicy(CachePolicy.ENABLED)
                                        .diskCachePolicy(CachePolicy.ENABLED)
                                        .build()
                                }
                                SubcomposeAsyncImage(
                                    model = nextThumbReq,
                                    contentDescription = next.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = next.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${next.channelName} · ${YouTubeStudyLogic.formatDuration(next.durationSec)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Split Study drawer (Step 3): slides in from the right beside the
    // still-playing video. Landscape only — effectiveMode forces Cinema in
    // portrait, so this never appears there. The video is never paused.
    AnimatedVisibility(
        visible = effectiveMode == TheaterMode.SPLIT,
        enter = if (motionScale == 0f) {
            EnterTransition.None
        } else {
            slideInHorizontally(
                animationSpec = spring(
                    dampingRatio = TheaterLayoutLogic.DRAWER_SLIDE_DAMPING,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) { it } + fadeIn()
        },
        exit = if (motionScale == 0f) {
            ExitTransition.None
        } else {
            slideOutHorizontally(
                animationSpec = spring(
                    dampingRatio = TheaterLayoutLogic.DRAWER_SLIDE_DAMPING,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) { it } + fadeOut()
        },
        modifier = Modifier
            .width(drawerWidthDp.dp)
            .fillMaxHeight()
    ) {
        StudySplitPane(
            video = video,
            currentSecond = currentSecond,
            onSeek = { second ->
                activePlayer?.seekTo(second)
                currentSecond = second
            },
            aiViewModel = effectiveAiViewModel,
            onOpenByokSettings = onOpenByokSettings,
            companionVisible = companionVisible || isPlayerPaused,
            companionDocked = companionDocked,
            companionMood = companionMood,
            companionZone = companionZone,
            companionCue = companionCue,
            onCompanionDockToggle = { nextDocked -> companionDocked = nextDocked },
            onCompanionSignal = { nextZone, nextMood, nextCue ->
                companionVisible = true
                companionDocked = false
                companionZone = nextZone
                companionMood = nextMood
                companionCue = nextCue
            },
            isVideoPlaying = !isPlayerPaused,
            selectedTab = selectedSplitTab,
            onSelectTab = onSelectSplitTab,
            onPauseVideo = {
                activePlayer?.pause()
                isPlayerPaused = true
            },
            focusNoteTrigger = focusNoteTrigger,
            onTextInputFocusChanged = onTextInputFocusChanged,
            modifier = Modifier
                .width(drawerWidthDp.dp)
                .fillMaxHeight()
        )
    }
    }
}

private const val PLAYER_ORIGIN = "https://omkar5144s.github.io"

private fun openOnYouTube(context: Context, videoId: String) {
    val appIntent = Intent(Intent.ACTION_VIEW, "vnd.youtube:$videoId".toUri())
    val webIntent = Intent(Intent.ACTION_VIEW, "https://www.youtube.com/watch?v=$videoId".toUri())
    val opened = runCatching {
        context.startActivity(appIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
    if (!opened) {
        runCatching { context.startActivity(webIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

private fun isOnline(context: Context): Boolean = runCatching {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    manager.activeNetwork?.let {
        manager.getNetworkCapabilities(it)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } == true
}.getOrDefault(false)
