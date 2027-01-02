package app.omkar.lockedin.nativeui

import app.omkar.lockedin.data.db.SyllabusChapterEntity
import app.omkar.lockedin.data.db.SyllabusSubjectEntity
import app.omkar.lockedin.nativeui.ai.local.LocalAiModelCatalog
import app.omkar.lockedin.nativeui.data.ConstellationEngine
import app.omkar.lockedin.nativeui.data.YouTubeStudyLogic
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v3.6.18 Stability Hotfix (G1–G6) pure-JVM deterministic verification suite.
 */
class V3618StabilityHotfixTest {

    private fun resolveRepoFile(relativeFromApp: String, relativeFromRoot: String): File = listOf(
        File(relativeFromApp),
        File("app/$relativeFromApp"),
        File(relativeFromRoot)
    ).firstOrNull { it.exists() }
        ?: error("Could not locate $relativeFromRoot from ${File(".").absolutePath}")

    @Test
    fun g1UpdaterPermissionRestoredAndGuardedWithWavyProgress() {
        val manifest = resolveRepoFile("src/main/AndroidManifest.xml", "android-twa/app/src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("android.permission.REQUEST_INSTALL_PACKAGES"))
        assertTrue(manifest.contains("self-update"))
        assertFalse(Regex("<uses-permission[^>]+android:name=\\\"android.permission.SYSTEM_ALERT_WINDOW\\\"").containsMatchIn(manifest))

        val settings = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/settings/SettingsHub.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/settings/SettingsHub.kt"
        ).readText()
        assertFalse("SettingsHub must not call raw canRequestPackageInstalls()", settings.contains("canRequestPackageInstalls()"))
        assertTrue(settings.contains("StreamingApkUpdater.canInstallPackages(context)"))
        assertTrue(settings.contains("LinearWavyProgressIndicator("))

        val ghUpdater = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/GitHubReleaseUpdater.java",
            "android-twa/app/src/main/java/app/omkar/lockedin/GitHubReleaseUpdater.java"
        ).readText()
        assertTrue(ghUpdater.contains("catch (Throwable ignored)"))

        val main = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt"
        ).readText()
        assertTrue(main.contains("unknownSourcesLauncher"))
        assertTrue(main.contains("recordUnknownSourcesResult"))
        assertTrue(main.contains("isUnknownSourcesDeclinedInSession"))
        assertTrue(main.contains("launchApkInstaller("))
    }

    @Test
    fun g2ModelCatalogHasVerifiedUrlAndMarksGatedTiersComingSoon() {
        val gemma4 = LocalAiModelCatalog.GEMMA_4_E2B
        assertTrue(gemma4.isDownloadable)
        assertTrue(gemma4.downloadUrl!!.startsWith("https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/"))
        assertEquals(2_481_831_936L, gemma4.diskSizeBytes)
        assertNotNull(gemma4.expectedSha256)
        assertEquals(64, gemma4.expectedSha256!!.length)

        // Gated tiers must stay null rather than point at placeholder/401 URLs.
        assertNull(LocalAiModelCatalog.GEMMA_3_1B.downloadUrl)
        assertFalse(LocalAiModelCatalog.GEMMA_3_1B.isDownloadable)
        assertNull(LocalAiModelCatalog.GEMMA_3_2B_MEDIUM.downloadUrl)
        assertFalse(LocalAiModelCatalog.GEMMA_3_2B_MEDIUM.isDownloadable)

        val downloader = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ai/local/ResumableModelDownloader.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ai/local/ResumableModelDownloader.kt"
        ).readText()
        assertTrue(downloader.contains("hopCode == 302"))
        assertTrue(downloader.contains("instanceFollowRedirects = false"))
        assertTrue(downloader.contains("setRequestProperty(\"Range\""))
        assertTrue(downloader.contains("setRequestProperty(\"If-Range\""))

        val screen = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/settings/SenseiModelSettingsScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/settings/SenseiModelSettingsScreen.kt"
        ).readText()
        assertTrue(screen.contains("Coming soon"))
    }

    @Test
    fun g3ConstellationRendersAll99ImportedJeeChaptersWithAccurateClasses() {
        val raw = resolveRepoFile(
            "src/main/assets/syllabus/jee_main.json",
            "android-twa/app/src/main/assets/syllabus/jee_main.json"
        ).readText()
        val root = JSONObject(raw)
        val subjects = mutableListOf<SyllabusSubjectEntity>()
        val chapters = mutableListOf<SyllabusChapterEntity>()
        val subjArr = root.getJSONArray("subjects")
        for (si in 0 until subjArr.length()) {
            val s = subjArr.getJSONObject(si)
            val sid = s.getString("id")
            subjects += SyllabusSubjectEntity(sid, "jee_main", s.getString("name"), si)
            val chArr = s.getJSONArray("chapters")
            for (ci in 0 until chArr.length()) {
                val c = chArr.getJSONObject(ci)
                chapters += SyllabusChapterEntity(
                    id = c.getString("id"),
                    subjectId = sid,
                    name = c.getString("name"),
                    normalizedName = c.getString("id"),
                    weight = c.getDouble("weight").toFloat(),
                    order = ci,
                    classLevel = c.getString("classLevel")
                )
            }
        }
        assertEquals(99, chapters.size)

        val graph = ConstellationEngine.buildGraph(
            questions = emptyList(),
            statsById = emptyMap(),
            syllabusChapters = chapters,
            syllabusSubjects = subjects
        )
        assertEquals(99, graph.totalChapters)
        val allNodes = graph.subjects.flatMap { it.chapters }
        val aldehydes = allNodes.first { it.chapter.contains("Aldehydes", ignoreCase = true) }
        val integration = allNodes.first { it.chapter.contains("Integration", ignoreCase = true) }
        assertEquals("12", aldehydes.classLevel)
        assertEquals("12", integration.classLevel)

        val screen = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/insights/ConstellationScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/insights/ConstellationScreen.kt"
        ).readText()
        assertTrue(screen.contains("syllabusChapterDao()"))
        assertTrue(screen.contains("syllabusSubjectDao()"))
        assertTrue(screen.contains("syllabusChapters = visibleSyllabusChapters"))
    }

    @Test
    fun g4YoutubeCatalogBundledWithRealChannelsAndPyqVideos() {
        val gradle = resolveRepoFile("build.gradle", "android-twa/app/build.gradle").readText()
        assertTrue("build.gradle must bundle ../../data assets", gradle.contains("../../data"))
        val asset = resolveRepoFile(
            "../../data/youtube-catalog.json",
            "data/youtube-catalog.json"
        )
        assertTrue(asset.exists())
        val catalog = YouTubeStudyLogic.parse(asset.readText())
        assertTrue("Expected >= 30 curated channels", catalog.channels.size >= 30)
        assertTrue("Expected >= 300 videos", catalog.videos.size >= 300)
        val subjects = catalog.channels.map { it.subject }.toSet()
        assertTrue(subjects.containsAll(listOf("Physics", "Chemistry", "Maths", "Biology")))

        val pyqVideos = YouTubeStudyLogic.filterByCategory(catalog.videos, "PYQ") { 0f }
        assertTrue("Expected >= 50 PYQ videos", pyqVideos.size >= 50)

        val screen = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/ai/YouTubeStudyScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/ai/YouTubeStudyScreen.kt"
        ).readText()
        assertTrue(screen.contains("\"PYQ\""))
        assertTrue(screen.contains("visibleChannels"))
    }

    @Test
    fun g5InkFastPathIsDefaultAndBenchmarkScenarioExists() {
        val nb = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt"
        ).readText()
        assertTrue(nb.contains("private const val USE_INK_CANVAS_SURFACE_V2 = true"))
        assertTrue(nb.contains("InkCanvasSurface("))

        val bench = resolveRepoFile(
            "../benchmark/src/main/java/app/omkar/lockedin/benchmark/InkCanvasBenchmark.kt",
            "android-twa/benchmark/src/main/java/app/omkar/lockedin/benchmark/InkCanvasBenchmark.kt"
        ).readText()
        assertTrue(bench.contains("FrameTimingMetric()"))
        assertTrue(bench.contains("heavyNotebookInkPanZoomFrames"))
    }

    @Test
    fun g6VersionChangelogAndProguardPinsAligned() {
        val gradle = resolveRepoFile("build.gradle", "android-twa/app/build.gradle").readText()
        assertTrue(gradle.contains("versionCode 414"))
        assertTrue(gradle.contains("versionName \"3.6.19\""))
        assertTrue(gradle.contains("getDefaultProguardFile('proguard-android.txt')"))

        val proguard = resolveRepoFile("proguard-rules.pro", "android-twa/app/proguard-rules.pro").readText()
        assertTrue(Regex("""(?m)^\s*-dontoptimize\s*$""").containsMatchIn(proguard))

        val props = resolveRepoFile("../gradle.properties", "android-twa/gradle.properties").readText()
        assertTrue(props.contains("android.enableR8.fullMode=false"))

        val changelog = resolveRepoFile("../../CHANGELOG.md", "CHANGELOG.md").readText()
        assertTrue(changelog.contains("## [3.6.18]"))
    }
}
