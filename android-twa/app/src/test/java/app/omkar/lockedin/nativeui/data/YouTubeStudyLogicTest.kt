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
}
