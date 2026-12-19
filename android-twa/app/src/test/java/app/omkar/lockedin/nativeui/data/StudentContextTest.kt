package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.StudentContextEntity
import app.omkar.lockedin.data.db.StudentContextDao
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/** Milestone C5: student context JSON shape, throttle, asSystemContext format. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class StudentContextTest {

    private class FakeDao : StudentContextDao {
        var stored: StudentContextEntity? = null
        var upserts = 0
        override suspend fun upsert(entity: StudentContextEntity) {
            stored = entity
            upserts++
        }
        override suspend fun get(): StudentContextEntity? = stored
        override suspend fun clear() { stored = null }
    }

    private val seededInput = StudentContextLogic.Input(
        weakChapters = listOf(
            StudentContextLogic.WeakChapter("Optics", "Physics", 38, 5),
            StudentContextLogic.WeakChapter("Thermodynamics", "Chemistry", 22, 9),
            StudentContextLogic.WeakChapter("Integration", "Maths", 60, 10),
            StudentContextLogic.WeakChapter("Electrostatics", "Physics", 45, 4),
            StudentContextLogic.WeakChapter("Mole Concept", "Chemistry", 70, 10),
            StudentContextLogic.WeakChapter("Vectors", "Maths", 80, 5),
            StudentContextLogic.WeakChapter("Kinematics", "Physics", 90, 2)
        ),
        mistakePatterns = listOf(
            StudentContextLogic.MistakePattern("Concept", 4),
            StudentContextLogic.MistakePattern("Units", 7),
            StudentContextLogic.MistakePattern("Algebra", 2),
            StudentContextLogic.MistakePattern("Misread", 1)
        ),
        streak = StudentContextLogic.Streak(current = 6, longest = 12),
        daysToExam = 88,
        recentSessions = (1..7).map {
            StudentContextLogic.RecentSession("2026-12-1$it", "Physics", it * 10)
        },
        syllabusCompletion = StudentContextLogic.SyllabusCompletion(42, "Optics", "Physics"),
        lastUpdatedMs = 123456789L
    )

    @Test
    fun seededDataProducesExpectedAggregateJson() {
        val json = JSONObject(StudentContextLogic.buildJson(seededInput))
        val weak = json.getJSONArray("weakChapters")
        assertEquals(5, weak.length())
        // Sorted ascending by accuracy; top-5 only.
        assertEquals("Thermodynamics", weak.getJSONObject(0).getString("chapter"))
        assertEquals(22, weak.getJSONObject(0).getInt("accuracyPercent"))
        assertEquals("Optics", weak.getJSONObject(1).getString("chapter"))
        assertFalse(weak.toString().contains("Kinematics"))

        val patterns = json.getJSONArray("mistakePatterns")
        assertEquals(3, patterns.length())
        assertEquals("Units", patterns.getJSONObject(0).getString("tag"))
        assertEquals(7, patterns.getJSONObject(0).getInt("count"))

        val streak = json.getJSONObject("streak")
        assertEquals(6, streak.getInt("current"))
        assertEquals(12, streak.getInt("longest"))
        assertEquals(88, json.getInt("daysToExam"))

        val sessions = json.getJSONArray("recentSessions")
        assertEquals(5, sessions.length())
        assertEquals("2026-12-17", sessions.getJSONObject(0).getString("dateKey"))

        val syllabus = json.getJSONObject("syllabusCompletion")
        assertEquals(42, syllabus.getInt("percent"))
        assertEquals("Optics", syllabus.getString("nextChapter"))
        assertEquals("Physics", syllabus.getString("nextSubject"))
        assertEquals(123456789L, json.getLong("lastUpdatedMs"))
    }

    @Test
    fun asSystemContextWrapsJsonVerbatim() {
        val json = StudentContextLogic.buildJson(seededInput)
        val sys = StudentContextLogic.asSystemContext(json)
        assertTrue(sys.startsWith("STUDENT CONTEXT (JSON):\n"))
        assertEquals(json, sys.substringAfter("STUDENT CONTEXT (JSON):\n"))
    }

    @Test
    fun throttleWindowIsFiveMinutes() {
        assertTrue(StudentContextLogic.shouldRefresh(null, 1_000L))
        assertFalse(StudentContextLogic.shouldRefresh(1_000L, 1_000L + 5 * 60_000L - 1))
        assertTrue(StudentContextLogic.shouldRefresh(1_000L, 1_000L + 5 * 60_000L))
        assertTrue(StudentContextLogic.shouldRefresh(5_000L, 4_000L))
    }

    @Test
    fun repositoryRefreshIsThrottledAndUpsertsSingletonRow() = runBlocking {
        val dao = FakeDao()
        var now = 10_000L
        val repo = StudentContextRepository(dao, null, nowMs = { now })
        val first = repo.refresh()
        assertEquals(1, dao.upserts)
        assertEquals("singleton", dao.stored?.id)
        assertNotNull(dao.stored)
        assertEquals(10_000L, dao.stored?.refreshedAtMs)

        now += 60_000L
        val second = repo.refresh()
        assertEquals(1, dao.upserts)
        assertEquals(first, second)

        now += 5 * 60_000L
        repo.refresh()
        assertEquals(2, dao.upserts)

        assertEquals(now, dao.stored?.refreshedAtMs)
        assertTrue(repo.asSystemContext().contains("STUDENT CONTEXT (JSON):"))
    }
}
