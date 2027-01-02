package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.core.content.edit

data class StudyVideo(
    val id: String,
    val title: String,
    val channelId: String,
    val channelName: String,
    val durationSec: Int,
    val publishedAt: String,
    val subject: String,
    val chapter: String,
    val language: String
)

data class StudyChannel(val id: String, val name: String, val subject: String, val language: String)
data class YouTubeCatalog(
    val version: Int,
    val channels: List<StudyChannel>,
    val videos: List<StudyVideo>,
    val generatedAt: String = ""
)

object YouTubeStudyLogic {
    const val MIN_VIDEO_SECONDS = 90
    fun keepVideo(durationSec: Int): Boolean = durationSec == 0 || durationSec >= MIN_VIDEO_SECONDS
    fun filterUnclassified(videos: List<StudyVideo>, showUnclassified: Boolean): List<StudyVideo> =
        if (showUnclassified) videos else videos.filterNot { it.chapter.equals("Other", ignoreCase = true) }

    fun search(videos: List<StudyVideo>, query: String): List<StudyVideo> {
        val clean = query.trim()
        if (clean.isEmpty()) return videos
        return videos.filter { it.title.contains(clean, true) || it.chapter.contains(clean, true) }
    }
    fun progressKey(videoId: String) = "video_progress_$videoId"
    fun progress(prefs: SharedPreferences, videoId: String): Float = prefs.getFloat(progressKey(videoId), 0f)
    fun progressPercent(seconds: Float, durationSec: Int): Int =
        if (durationSec <= 0) 0 else ((seconds / durationSec).coerceIn(0f, 1f) * 100).toInt()
    fun resumePosition(savedSeconds: Float, durationSec: Int): Float =
        if (durationSec <= 0) savedSeconds.coerceAtLeast(0f)
        else savedSeconds.coerceIn(0f, durationSec.toFloat())

    fun nextInChapter(videos: List<StudyVideo>, current: StudyVideo): StudyVideo? {
        val sameChapter = videos.filter { it.subject == current.subject && it.chapter == current.chapter }
        val idx = sameChapter.indexOfFirst { it.id == current.id }
        if (idx >= 0 && idx + 1 < sameChapter.size) return sameChapter[idx + 1]
        val sameSubject = videos.filter { it.subject == current.subject && it.id != current.id }
        return sameSubject.firstOrNull()
    }

    fun nextInChapterList(videos: List<StudyVideo>, current: StudyVideo): List<StudyVideo> {
        val sameChapter = videos.filter { it.subject == current.subject && it.chapter == current.chapter }
        val idx = sameChapter.indexOfFirst { it.id == current.id }
        val afterInChapter = if (idx >= 0 && idx + 1 < sameChapter.size) {
            sameChapter.drop(idx + 1)
        } else {
            emptyList()
        }
        if (afterInChapter.isNotEmpty()) return afterInChapter
        return videos.filter { it.subject == current.subject && it.id != current.id }.take(10)
    }

    fun thumbnailUrl(videoId: String): String =
        "https://img.youtube.com/vi/${videoId.trim()}/hqdefault.jpg"

    fun formatDuration(durationSec: Int): String {
        if (durationSec <= 0) return "Lecture"
        val hours = durationSec / 3600
        val mins = (durationSec % 3600) / 60
        val secs = durationSec % 60
        return if (hours > 0) {
            String.format(java.util.Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(java.util.Locale.US, "%d:%02d", mins, secs)
        }
    }

    fun progressFraction(savedSeconds: Float, durationSec: Int): Float {
        if (savedSeconds <= 0f) return 0f
        if (durationSec <= 0) return 0.15f
        return (savedSeconds / durationSec.toFloat()).coerceIn(0f, 1f)
    }

    fun subjects(videos: List<StudyVideo>): List<String> =
        videos.map { it.subject }.filter { it.isNotBlank() }.distinct().sorted()

    fun rankForExamStream(
        videos: List<StudyVideo>,
        examTarget: String,
        streamId: String = AcademicStreamId.SCIENCE_JEE_NEET.id
    ): List<StudyVideo> {
        if (videos.size <= 1) return videos
        val target = examTarget.trim().lowercase()
        val isNeet = target.contains("neet") || target.contains("pcb") || target.contains("medical")
        val isJee = !isNeet && (target.contains("jee") || target.contains("pcm") || target.contains("bitsat"))
        val isCommerce = streamId == AcademicStreamId.COMMERCE.id || target.contains("commerce") || target.contains("ca ")
        val isArts = streamId == AcademicStreamId.ARTS_HUMANITIES.id || target.contains("arts") || target.contains("humanities")
        val isCoding = streamId == AcademicStreamId.CODING_CS_IP.id || target.contains("coding") || target.contains("cs")

        fun score(video: StudyVideo): Int {
            val subj = video.subject.trim().lowercase()
            return when {
                isNeet -> when {
                    subj.contains("bio") || subj.contains("botany") || subj.contains("zoology") -> 3
                    subj.contains("chem") || subj.contains("phys") -> 2
                    subj.contains("math") -> -2
                    else -> 0
                }
                isJee -> when {
                    subj.contains("phys") || subj.contains("chem") || subj.contains("math") -> 2
                    subj.contains("bio") || subj.contains("botany") || subj.contains("zoology") -> -2
                    else -> 0
                }
                isCommerce -> when {
                    subj.contains("account") || subj.contains("econ") || subj.contains("business") || subj.contains("math") -> 2
                    else -> 0
                }
                isArts -> when {
                    subj.contains("hist") || subj.contains("pol") || subj.contains("econ") || subj.contains("geo") -> 2
                    else -> 0
                }
                isCoding -> when {
                    subj.contains("coding") || subj.contains("ip") || subj.contains("cs") || subj.contains("python") || subj.contains("sql") -> 2
                    else -> 0
                }
                else -> 0
            }
        }

        return videos.sortedByDescending { score(it) }
    }

    fun filterByCategory(
        videos: List<StudyVideo>,
        category: String,
        progressProvider: (String) -> Float
    ): List<StudyVideo> = when {
        category.equals("All", ignoreCase = true) || category.isBlank() -> videos
        category.equals("Continue", ignoreCase = true) -> videos.filter { progressProvider(it.id) > 0f }
        category.equals("PYQ", ignoreCase = true) -> videos.filter {
            it.title.contains("pyq", ignoreCase = true) ||
                it.chapter.contains("pyq", ignoreCase = true) ||
                it.title.contains("previous year", ignoreCase = true)
        }
        else -> videos.filter { it.subject.equals(category, ignoreCase = true) }
    }

    fun continueWatching(
        videos: List<StudyVideo>,
        progressProvider: (String) -> Float
    ): List<StudyVideo> = videos.filter { progressProvider(it.id) > 0f }

    private const val KEY_LAST_VIDEO_ID = "last_video_id"
    private const val KEY_LAST_VIDEO_TITLE = "last_video_title"

    fun saveLastWatched(prefs: SharedPreferences, video: StudyVideo) {
        prefs.edit { putString(KEY_LAST_VIDEO_ID, video.id); putString(KEY_LAST_VIDEO_TITLE, video.title) }
    }

    fun lastWatchedId(prefs: SharedPreferences): String? =
        prefs.getString(KEY_LAST_VIDEO_ID, null)?.takeIf { it.isNotBlank() }

    fun lastWatchedTitle(prefs: SharedPreferences): String? =
        prefs.getString(KEY_LAST_VIDEO_TITLE, null)?.takeIf { it.isNotBlank() }

    fun versionUrlFor(catalogUrl: String): String =
        if (catalogUrl.endsWith(".json", ignoreCase = true)) {
            catalogUrl.dropLast(5) + ".version.json"
        } else {
            "$catalogUrl.version.json"
        }

    fun parse(json: String): YouTubeCatalog {
        val root = JSONObject(json)
        val channels = root.optJSONArray("channels").toObjects { obj ->
            StudyChannel(obj.getString("id"), obj.getString("name"), obj.optString("subject", "Mixed"), obj.optString("language", "en"))
        }
        val channelNames = channels.associate { it.id to it.name }
        val videos = root.optJSONArray("videos").toObjects { obj ->
            val channelId = obj.getString("channelId")
            StudyVideo(
                obj.getString("id"), obj.getString("title"), channelId,
                channelNames[channelId] ?: "YouTube", obj.optInt("durationSec"),
                obj.optString("publishedAt"), obj.optString("subject", "Mixed"),
                obj.optString("chapter", "Other"), obj.optString("language", "en")
            )
        }.filter { keepVideo(it.durationSec) }
        return YouTubeCatalog(root.optInt("version", 0), channels, videos, root.optString("generatedAt", ""))
    }

    private inline fun <T> JSONArray?.toObjects(map: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { index -> optJSONObject(index)?.let(map) }
    }
}

class YouTubeStudyCatalogStore(private val context: Context) {
    companion object {
        private const val PREFS = "youtube_study"
        private const val KEY_JSON = "catalog_json"
        private const val KEY_CHECKED_AT = "catalog_checked_at"
        private const val DAY_MS = 24L * 60 * 60 * 1000
    }
    private val prefs get() = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun loadBundled(): YouTubeCatalog {
        val bundled = context.assets.open("youtube-catalog.json").bufferedReader().use { it.readText() }
        val cached = prefs.getString(KEY_JSON, null)
        if (!cached.isNullOrBlank()) {
            val parsedCached = runCatching { YouTubeStudyLogic.parse(cached) }.getOrNull()
            if (parsedCached != null && parsedCached.channels.isNotEmpty() && parsedCached.videos.isNotEmpty()) {
                return parsedCached
            }
        }
        return YouTubeStudyLogic.parse(bundled)
    }

    suspend fun refreshIfDue(url: String): YouTubeCatalog? = withContext(Dispatchers.IO) {
        if (url.isBlank() || System.currentTimeMillis() - prefs.getLong(KEY_CHECKED_AT, 0L) < DAY_MS) return@withContext null
        forceRefresh(url)
    }

    suspend fun forceRefresh(url: String): YouTubeCatalog? = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext null
        try {
            val versionConnection = java.net.URL(YouTubeStudyLogic.versionUrlFor(url)).openConnection() as java.net.HttpURLConnection
            versionConnection.connectTimeout = 5_000
            versionConnection.readTimeout = 8_000
            val remoteVersion = JSONObject(versionConnection.inputStream.bufferedReader().use { it.readText() }).optInt("version", 0)
            val current = runCatching { loadBundled().version }.getOrDefault(0)
            if (remoteVersion <= current) {
                prefs.edit().putLong(KEY_CHECKED_AT, System.currentTimeMillis()).apply()
                return@withContext null
            }
            val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            connection.connectTimeout = 5_000
            connection.readTimeout = 8_000
            connection.setRequestProperty("Accept", "application/json")
            val remote = connection.inputStream.bufferedReader().use { it.readText() }
            val catalog = YouTubeStudyLogic.parse(remote)
            if (catalog.version > current && catalog.version == remoteVersion) prefs.edit { putString(KEY_JSON, remote) }
            prefs.edit().putLong(KEY_CHECKED_AT, System.currentTimeMillis()).apply()
            catalog.takeIf { it.version > current && it.version == remoteVersion }
        } catch (_: Exception) {
            null
        }
    }
}
