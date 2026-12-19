package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** JSON round-trip needs Android's org.json, so it runs under Robolectric (CI). */
@RunWith(RobolectricTestRunner::class)
class YouTubeResumeStorageJsonTest {

    private fun entry(url: String, at: Long) = YouTubeResumeEntry(
        url = url,
        title = "Lecture",
        chapter = "Kinematics",
        subject = "Physics",
        savedAtMs = at,
        lastPlayedMs = at
    )

    @Test
    fun serializeRoundTrip() {
        val entries = listOf(entry("u1", 1), entry("u2", 2))
        assertEquals(entries, YouTubeResumeStorage.parseEntries(YouTubeResumeStorage.serialize(entries)))
        assertTrue(YouTubeResumeStorage.parseEntries("not json").isEmpty())
        assertTrue(YouTubeResumeStorage.parseEntries(null).isEmpty())
    }
}
