package app.omkar.lockedin.nativeui.data

import androidx.room.Room
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.CardEntity
import app.omkar.lockedin.data.db.MistakeEntity
import app.omkar.lockedin.data.db.MockResultEntity
import app.omkar.lockedin.data.db.MockTestEntity
import app.omkar.lockedin.data.db.SessionEntity
import app.omkar.lockedin.data.db.SyllabusSubjectEntity
import app.omkar.lockedin.data.repository.CardRepository
import app.omkar.lockedin.data.repository.MistakeRepository
import app.omkar.lockedin.data.repository.MockResultRepository
import app.omkar.lockedin.data.repository.MockTestRepository
import app.omkar.lockedin.data.repository.SessionRepository
import app.omkar.lockedin.data.repository.SyllabusRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class NotifyLocalWriteCoverageTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val app = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun allTenRemainingRepositoriesTriggerOnLocalWrite() = runBlocking {
        val tags = mutableListOf<String>()
        val recorder: (String) -> Unit = { tags.add(it) }

        SessionRepository(db.sessionEntityDao(), recorder).insert(
            SessionEntity("s1", "2026-12-20", 30, "Physics", "Focus", 1L, 5, emptyList())
        )
        MistakeRepository(db.mistakeEntityDao(), recorder).insert(
            MistakeEntity("m1", "2026-12-20", "Physics", "note", 1L, false, "Calc", null, null, null)
        )
        CardRepository(db.cardEntityDao(), recorder).insert(
            CardEntity("c1", "note", "src", "front", "back", 2.5f, 0, 1, 1L, 0, 0f, 0f, 1L, 1L)
        )
        val dt = DoubtThreadRepository(db.doubtThreadDao(), onLocalWrite = recorder)
        val thread = dt.createThread("Physics", "Kinematics", "Test")
        dt.addMessage(thread.id, "user", "hi")
        NotebookPageRepository(db.notebookPageDao(), onLocalWrite = recorder).savePage("Math", null, "x=1")
        DefinitionBankRepository(db.definitionBankDao(), onLocalWrite = recorder).addIfMissing("Force", "m*a", "Physics")
        LectureRecordingRepository(db.lectureRecordingDao(), onLocalWrite = recorder).saveRecording("a.m4a", 1000L)
        MockTestRepository(db.mockTestDao(), recorder).insert(
            MockTestEntity("mt1", "Mock 1", "JEE", 180, listOf("q1"), 1L, null)
        )
        MockResultRepository(db.mockResultDao(), recorder).insert(
            MockResultEntity("mr1", "mt1", 100, 300, "{}", emptyList(), "{}")
        )
        SyllabusRepository(
            db.syllabusSubjectDao(),
            db.syllabusChapterDao(),
            db.syllabusTopicDao(),
            db.chapterAliasDao(),
            db.chapterStatsDao(),
            recorder
        ).insertSubjects(listOf(SyllabusSubjectEntity("sub1", "jee", "Physics", 1)))

        val expected = setOf(
            "session",
            "mistake",
            "card",
            "doubt_thread",
            "doubt_message",
            "notebook_page",
            "definition_bank",
            "lecture_recording",
            "mock_test",
            "mock_result",
            "syllabus_subjects"
        )
        assertTrue("Missing tags: ${expected - tags.toSet()}", tags.toSet().containsAll(expected))
    }
}
