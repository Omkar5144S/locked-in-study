package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeResumeStorageTest {

    private fun entry(url: String, at: Long, title: String = "Lecture") = YouTubeResumeEntry(
        url = url,
        title = title,
        chapter = "Kinematics",
        subject = "Physics",
        savedAtMs = at,
        lastPlayedMs = at
    )

    @Test
    fun watchUrlWithAndWithoutTimestamp() {
        assertEquals(
            "https://www.youtube.com/watch?v=abc",
            YouTubeResumeStorage.watchUrl("abc")
        )
        assertEquals(
            "https://www.youtube.com/watch?v=abc&t=90",
            YouTubeResumeStorage.watchUrl("abc", 90)
        )
    }

    @Test
    fun withTimestampRespectsExistingQueryAndReplacesOldT() {
        assertEquals(
            "https://youtu.be/x?t=30",
            YouTubeResumeStorage.withTimestamp("https://youtu.be/x", 30)
        )
        assertEquals(
            "https://www.youtube.com/watch?v=abc&t=60",
            YouTubeResumeStorage.withTimestamp("https://www.youtube.com/watch?v=abc&t=10", 60)
        )
    }

    @Test
    fun timestampOfParses() {
        assertEquals(125, YouTubeResumeStorage.timestampOf("https://youtu.be/x?t=125"))
        assertEquals(0, YouTubeResumeStorage.timestampOf("https://youtu.be/x"))
    }

    @Test
    fun formatsTimestamp() {
        assertEquals("00:05", YouTubeResumeStorage.formatTimestamp(5))
        assertEquals("02:05", YouTubeResumeStorage.formatTimestamp(125))
        assertEquals("1:02:05", YouTubeResumeStorage.formatTimestamp(3725))
    }

    @Test
    fun upsertDedupsByUrlNewestFirst() {
        val old = entry("u1", 10, title = "Old")
        val updated = entry("u1", 20, title = "New")
        val list = YouTubeResumeStorage.upsert(listOf(old, entry("u2", 15)), updated)
        assertEquals(2, list.size)
        assertEquals("New", list.first { it.url == "u1" }.title)
        assertEquals("u1", list.first().url)
    }

    @Test
    fun upsertCapsAtMaxEntries() {
        val existing = (1..YouTubeResumeStorage.MAX_ENTRIES).map { entry("u$it", it.toLong()) }
        val result = YouTubeResumeStorage.upsert(existing, entry("fresh", 999))
        assertEquals(YouTubeResumeStorage.MAX_ENTRIES, result.size)
        assertEquals("fresh", result.first().url)
    }
}
