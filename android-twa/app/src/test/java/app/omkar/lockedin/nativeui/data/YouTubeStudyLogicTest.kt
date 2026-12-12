package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeStudyLogicTest {
    private val sample = listOf(
        StudyVideo("1", "Electrostatics 01", "c", "Channel", 1200, "", "Physics", "Electrostatics", "en"),
        StudyVideo("2", "Organic reactions", "c", "Channel", 1800, "", "Chemistry", "Organic", "hi")
    )

    @Test fun shortFilterUsesNinetySecondBoundary() {
        assertFalse(YouTubeStudyLogic.keepVideo(45))
        assertTrue(YouTubeStudyLogic.keepVideo(120))
        assertTrue(YouTubeStudyLogic.keepVideo(90))
    }

    @Test fun searchMatchesTitleAndChapterCaseInsensitively() {
        assertEquals(listOf("1"), YouTubeStudyLogic.search(sample, "electrostatics").map { it.id })
        assertEquals(listOf("2"), YouTubeStudyLogic.search(sample, "organic").map { it.id })
    }

    @Test fun progressResumesWithinVideoBounds() {
        assertEquals(540f, YouTubeStudyLogic.resumePosition(540f, 1200), 0f)
        assertEquals(1200f, YouTubeStudyLogic.resumePosition(1500f, 1200), 0f)
    }
}
