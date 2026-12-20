package app.omkar.lockedin.data

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StorageMigratorV3Test {

    @Test
    fun parsesBookmarksAndLectureCheckpoints() {
        val bookmarks = StorageMigratorV3.parseBookmarks("""["q1","q2",""]""")
        assertEquals(listOf("q1", "q2"), bookmarks.map { it.questionId })

        val checkpoints = StorageMigratorV3.parseCheckpoints(
            """{"2026-12-20":[{"subject":"Physics","note":"Gauss Law","ts":12345}]}"""
        )
        assertEquals(1, checkpoints.size)
        assertEquals("2026-12-20", checkpoints[0].dateKey)
        assertEquals("Physics", checkpoints[0].subject)
        assertEquals("Gauss Law", checkpoints[0].note)
        assertEquals(12345L, checkpoints[0].timestampMs)
    }
}
