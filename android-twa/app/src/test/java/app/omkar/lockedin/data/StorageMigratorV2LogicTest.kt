package app.omkar.lockedin.data

import app.omkar.lockedin.nativeui.data.PyqQuestion
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [34], application = android.app.Application::class)
class StorageMigratorV2LogicTest {
    private fun question(id: String, subject: String, chapter: String) = PyqQuestion(
        id = id,
        subject = subject,
        chapter = chapter,
        exam = "JEE Main",
        difficulty = "medium",
        q = "Q$id",
        opts = listOf("A", "B", "C", "D"),
        ans = 0,
        solution = "S",
        trap = "T",
        tags = listOf("tag"),
        source = "original"
    )

    @Test
    fun parseAttemptStatsSkipsZerosAndKeepsCounts() {
        val root = JSONObject()
            .put("q1", JSONObject().put("a", 3).put("c", 2))
            .put("q2", JSONObject().put("a", 0).put("c", 0))
            .put("q3", JSONObject().put("c", 1))
            .put("q4", JSONObject().put("a", 1).put("c", 1))
        val parsed = StorageMigrator.parseAttemptStats(root)!!
        assertEquals(setOf("q1", "q4"), parsed.keys)
        assertEquals(3 to 2, parsed["q1"])
        assertEquals(1 to 1, parsed["q4"])
    }

    @Test
    fun chapterStatsFromStatsJsonJoinsBankAndSumsChapters() {
        val bank = listOf(
            question("q1", "Physics", "Kinematics"),
            question("q2", "Physics", "Kinematics"),
            question("q3", "Maths", "Integration")
        )
        val parsed = mapOf(
            "q1" to (3 to 2),
            "q2" to (2 to 2),
            "q3" to (4 to 1),
            "unknown" to (9 to 9)
        )
        val (rows, skipped) = StorageMigrator.chapterStatsFromStatsJson(parsed, bank, 1_000L)
        assertEquals(1, skipped)
        assertEquals(2, rows.size)
        val kinematics = rows.first { it.chapter == "Kinematics" }
        assertEquals("Physics", kinematics.subject)
        assertEquals(5, kinematics.totalCount)
        assertEquals(4, kinematics.correctCount)
        assertEquals(1_000L, kinematics.lastUpdatedMs)
        val integration = rows.first { it.chapter == "Integration" }
        assertEquals("Maths", integration.subject)
        assertEquals(4, integration.totalCount)
        assertEquals(1, integration.correctCount)
    }

    @Test
    fun parseAttemptStatsHandlesMalformedValuesSafely() {
        val root = JSONObject()
        root.put("q1", "not-an-object")
        root.put("q2", JSONObject().put("a", -2).put("c", -1))
        val parsed = StorageMigrator.parseAttemptStats(root)!!
        assertEquals(emptyMap<String, Pair<Int, Int>>(), parsed)
        val flat = JSONObject().put("q3", 5)
        assertTrue(StorageMigrator.parseAttemptStats(flat)!!.isEmpty())
    }
}
