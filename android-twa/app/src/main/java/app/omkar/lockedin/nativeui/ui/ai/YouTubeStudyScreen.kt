package app.omkar.lockedin.nativeui.ui.ai

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.data.StudyVideo
import app.omkar.lockedin.nativeui.data.YouTubeCatalog
import app.omkar.lockedin.nativeui.data.YouTubeStudyCatalogStore
import app.omkar.lockedin.nativeui.data.YouTubeStudyLogic
import app.omkar.lockedin.BuildConfig
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView

private enum class BrowseLevel { SUBJECTS, CHAPTERS, LECTURES, PLAYER }

@Composable
fun YouTubeStudyScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember(context) { YouTubeStudyCatalogStore(context.applicationContext) }
    var catalog by remember { mutableStateOf(YouTubeCatalog(0, emptyList(), emptyList())) }
    var level by remember { mutableStateOf(BrowseLevel.SUBJECTS) }
    var subject by remember { mutableStateOf("") }
    var chapter by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var language by remember { mutableStateOf("all") }
    var durationFilter by remember { mutableStateOf("all") }
    var selected by remember { mutableStateOf<StudyVideo?>(null) }
    var watchedSeconds by remember { mutableStateOf(0f) }
    var player by remember { mutableStateOf<YouTubePlayer?>(null) }
    val prefs = remember(context) { context.getSharedPreferences("youtube_study", Context.MODE_PRIVATE) }

    LaunchedEffect(Unit) {
        catalog = runCatching { store.loadBundled() }.getOrElse { YouTubeCatalog(0, emptyList(), emptyList()) }
        store.refreshIfDue(BuildConfig.YOUTUBE_CATALOG_URL)?.let { catalog = it }
    }
    BackHandler(level == BrowseLevel.PLAYER) {
        level = BrowseLevel.LECTURES
        selected = null
    }

    if (level == BrowseLevel.PLAYER && selected != null) {
        StudyPlayer(
            video = selected!!,
            startSeconds = watchedSeconds,
            onPlayerReady = { player = it },
            onProgress = { seconds ->
                watchedSeconds = seconds
                selected?.let { prefs.edit().putFloat(YouTubeStudyLogic.progressKey(it.id), seconds).apply() }
            },
            onBack = { level = BrowseLevel.LECTURES; selected = null },
            modifier = modifier.fillMaxSize()
        )
        return
    }

    val allSubjects = catalog.videos.map { it.subject }.distinct().sorted()
    val subjectVideos = catalog.videos.filter { subject.isBlank() || it.subject == subject }
    val chapters = subjectVideos.map { it.chapter }.distinct().sorted()
    val filtered = YouTubeStudyLogic.search(subjectVideos.filter { chapter.isBlank() || it.chapter == chapter }, query)
        .filter { language == "all" || it.language.equals(language, true) }
        .filter { durationFilter == "all" || (durationFilter == "short" && it.durationSec < 20 * 60) || (durationFilter == "full" && it.durationSec >= 20 * 60) }

    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("YouTube Study", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (level != BrowseLevel.SUBJECTS) Text("Back", modifier = Modifier.clickable {
                when (level) {
                    BrowseLevel.CHAPTERS -> { level = BrowseLevel.SUBJECTS; subject = "" }
                    BrowseLevel.LECTURES -> { level = BrowseLevel.CHAPTERS; chapter = "" }
                    else -> Unit
                }
            }.padding(8.dp))
        }
        Text("Catalog works offline. Internet is needed to play lectures.", style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Search lectures or chapters") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = language == "all", onClick = { language = "all" }, label = { Text("All languages") })
            FilterChip(selected = language == "hi", onClick = { language = "hi" }, label = { Text("Hindi") })
            FilterChip(selected = language == "en", onClick = { language = "en" }, label = { Text("English") })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = durationFilter == "all", onClick = { durationFilter = "all" }, label = { Text("All durations") })
            FilterChip(selected = durationFilter == "short", onClick = { durationFilter = "short" }, label = { Text("Under 20 min") })
            FilterChip(selected = durationFilter == "full", onClick = { durationFilter = "full" }, label = { Text("20 min or more") })
        }
        when (level) {
            BrowseLevel.SUBJECTS -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(allSubjects) { value -> BrowseRow(value, "${catalog.videos.count { it.subject == value }} lectures") {
                    subject = value; level = BrowseLevel.CHAPTERS
                } }
            }
            BrowseLevel.CHAPTERS -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(chapters) { value -> BrowseRow(value, "${subjectVideos.count { it.chapter == value }} lectures") {
                    chapter = value; level = BrowseLevel.LECTURES
                } }
            }
            BrowseLevel.LECTURES -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val continueVideos = filtered.filter { YouTubeStudyLogic.progress(prefs, it.id) > 0f }
                if (continueVideos.isNotEmpty()) item { Text("Continue watching", style = MaterialTheme.typography.titleMedium) }
                items(continueVideos) { video -> VideoRow(video, prefs) { openVideo(video) { selected = it; watchedSeconds = YouTubeStudyLogic.progress(prefs, it.id); level = BrowseLevel.PLAYER } }
                }
                items(filtered.filterNot { video -> continueVideos.any { it.id == video.id } }) { video -> VideoRow(video, prefs) { openVideo(video) { selected = it; watchedSeconds = YouTubeStudyLogic.progress(prefs, it.id); level = BrowseLevel.PLAYER } } }
            }
            BrowseLevel.PLAYER -> Unit
        }
    }
}

private fun openVideo(video: StudyVideo, onSelected: (StudyVideo) -> Unit) = onSelected(video)

@Composable
private fun BrowseRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(14.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(subtitle, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun VideoRow(video: StudyVideo, prefs: android.content.SharedPreferences, onClick: () -> Unit) {
    BrowseRow(video.title, "${video.channelName} · ${video.durationSec / 60} min · ${video.chapter}" +
        if (YouTubeStudyLogic.progress(prefs, video.id) > 0f) " · Continue" else "", onClick)
}

@Composable
private fun StudyPlayer(
    video: StudyVideo,
    startSeconds: Float,
    onPlayerReady: (YouTubePlayer) -> Unit,
    onProgress: (Float) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier
) {
    val context = LocalContext.current
    var offline by remember(video.id) { mutableStateOf(!isOnline(context)) }
    DisposableEffect(Unit) {
        val activity = context as? android.app.Activity
        val oldOrientation = activity?.requestedOrientation
        onDispose { if (activity != null && oldOrientation != null) activity.requestedOrientation = oldOrientation }
    }
    LaunchedEffect(video.id) { offline = !isOnline(context) }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Back", Modifier.clickable(onClick = onBack).padding(8.dp))
            Text(video.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
        }
        if (offline) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("Internet connection needed to play this lecture.")
            }
        } else {
            AndroidView(
                modifier = Modifier.fillMaxWidth().weight(1f),
                factory = { ctx ->
                    YouTubePlayerView(ctx).apply {
                        enableAutomaticInitialization = false
                        initialize(object : AbstractYouTubePlayerListener() {
                            override fun onReady(youTubePlayer: YouTubePlayer) {
                                onPlayerReady(youTubePlayer)
                                if (startSeconds > 0f) youTubePlayer.loadVideo(video.id, YouTubeStudyLogic.resumePosition(startSeconds, video.durationSec))
                                else youTubePlayer.loadVideo(video.id, 0f)
                            }
                            override fun onCurrentSecond(youTubePlayer: YouTubePlayer, second: Float) = onProgress(second)
                            override fun onError(youTubePlayer: YouTubePlayer, error: com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants.PlayerError) {
                                offline = !isOnline(ctx)
                            }
                        }, true)
                    }
                }
            )
        }
        Spacer(Modifier.height(8.dp))
        Text("${video.channelName} · ${video.chapter}", Modifier.padding(12.dp))
    }
}

private fun isOnline(context: Context): Boolean = runCatching {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
    manager.activeNetwork?.let { manager.getNetworkCapabilities(it)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) } == true
}.getOrDefault(false)
