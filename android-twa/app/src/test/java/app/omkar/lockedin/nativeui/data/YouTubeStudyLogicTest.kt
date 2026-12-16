package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeStudyLogicTest {
    private val sample = listOf(
        StudyVideo("1", "Electrostatics 01", "c", "Channel", 0, "", "Physics", "Electrostatics", "en"),
        StudyVideo("2", "Electrostatics 02", "c", "Channel", 1200, "", "Physics", "Electrostatics", "en"),
        StudyVideo("3", "Organic reactions", "c", "Channel", 1800, "", "Chemistry", "Organic", "hi")
    )

    @Test fun shortFilterKeepsUnknownAndDropsKnownShorts() {
        assertTrue(YouTubeStudyLogic.keepVideo(0))
        assertFalse(YouTubeStudyLogic.keepVideo(45))
        assertTrue(YouTubeStudyLogic.keepVideo(90))
        assertTrue(YouTubeStudyLogic.keepVideo(120))
    }

    @Test fun searchMatchesTitleAndChapterCaseInsensitively() {
        assertEquals(listOf("1", "2"), YouTubeStudyLogic.search(sample, "electrostatics").map { it.id })
        assertEquals(listOf("3"), YouTubeStudyLogic.search(sample, "organic").map { it.id })
    }

    @Test fun progressResumesWithinVideoBoundsAndAllowsUnknownDuration() {
        assertEquals(540f, YouTubeStudyLogic.resumePosition(540f, 1200), 0f)
        assertEquals(1200f, YouTubeStudyLogic.resumePosition(1500f, 1200), 0f)
        assertEquals(240f, YouTubeStudyLogic.resumePosition(240f, 0), 0f)
    }

    @Test fun nextInChapterReturnsNextLectureInSameChapterOrSubject() {
        assertEquals("2", YouTubeStudyLogic.nextInChapter(sample, sample[0])?.id)
        assertNull(YouTubeStudyLogic.nextInChapter(sample, sample[2]))
    }

    @Test fun versionUrlResolvesDotJsonToDotVersionJson() {
        assertEquals(
            "https://cdn.example.com/youtube-catalog.version.json",
            YouTubeStudyLogic.versionUrlFor("https://cdn.example.com/youtube-catalog.json")
        )
    }

    @Test fun unclassifiedOtherVideosAreHiddenByDefaultAndShownWhenToggled() {
        val withOther = sample + StudyVideo("4", "Random", "c", "Channel", 600, "", "Physics", "Other", "en")
        val defaultVisible = YouTubeStudyLogic.filterUnclassified(withOther, showUnclassified = false)
        assertFalse(defaultVisible.any { it.id == "4" })
        val allVisible = YouTubeStudyLogic.filterUnclassified(withOther, showUnclassified = true)
        assertTrue(allVisible.any { it.id == "4" })
    }

    @Test fun categoryFilterPhysicsShowsOnlyPhysics() {
        val physics = YouTubeStudyLogic.filterByCategory(sample, "Physics") { 0f }
        assertEquals(listOf("1", "2"), physics.map { it.id })
        val all = YouTubeStudyLogic.filterByCategory(sample, "All") { 0f }
        assertEquals(listOf("1", "2", "3"), all.map { it.id })
    }

    @Test fun continueFilterShowsOnlyVideosWithProgressGreaterThanZero() {
        val progressMap = mapOf("1" to 0f, "2" to 120f, "3" to 45f)
        val filtered = YouTubeStudyLogic.filterByCategory(sample, "Continue") { id -> progressMap[id] ?: 0f }
        assertEquals(listOf("2", "3"), filtered.map { it.id })
        val continueList = YouTubeStudyLogic.continueWatching(sample) { id -> progressMap[id] ?: 0f }
        assertEquals(listOf("2", "3"), continueList.map { it.id })
    }

    @Test fun thumbnailUrlBuilderFormatsKnownVideoId() {
        assertEquals(
            "https://img.youtube.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
            YouTubeStudyLogic.thumbnailUrl("dQw4w9WgXcQ")
        )
    }

    @Test fun rankForExamStreamPrioritizesNeetPcbAndJeePcmWithoutDroppingVideos() {
        val mixed = listOf(
            StudyVideo("m1", "Calculus", "c1", "Ch", 600, "2026-01-01", "Maths", "Limits", "en"),
            StudyVideo("p1", "Kinematics", "c2", "Ch", 600, "2026-01-01", "Physics", "Motion", "en"),
            StudyVideo("b1", "Cell Cycle", "c3", "Ch", 600, "2026-01-01", "Biology", "Botany", "en")
        )

        val neetRanked = YouTubeStudyLogic.rankForExamStream(mixed, "NEET 2027")
        assertEquals(3, neetRanked.size)
        assertEquals("b1", neetRanked.first().id)
        assertEquals("m1", neetRanked.last().id)

        val jeeRanked = YouTubeStudyLogic.rankForExamStream(mixed, "Class 12 • JEE 2026")
        assertEquals(3, jeeRanked.size)
        assertEquals("m1", jeeRanked.first().id)
        assertEquals("b1", jeeRanked.last().id)
    }
}
