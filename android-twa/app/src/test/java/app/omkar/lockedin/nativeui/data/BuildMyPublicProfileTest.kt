package app.omkar.lockedin.nativeui.data

import android.content.Context
import androidx.room.Room
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.ChapterStatsEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [34], application = android.app.Application::class)
class BuildMyPublicProfileTest {
    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        FriendsRepository.currentUidOverride = { "me_uid" }
        FriendsRepository.cachedChaptersDone = 0
    }

    @After
    fun tearDown() {
        FriendsRepository.chaptersDoneProviderOverride = null
        FriendsRepository.currentUidOverride = null
        FriendsRepository.cachedChaptersDone = 0
        db.close()
    }

    @Test
    fun countMasteredAndBuildMyPublicProfileReturnNonZeroChaptersDone() = runBlocking {
        // Mastered: 4/5 = 80%
        db.chapterStatsDao().upsert(
            ChapterStatsEntity(
                subject = "Physics",
                chapter = "Electrostatics",
                correctCount = 4,
                totalCount = 5,
                lastUpdatedMs = 1_000L
            )
        )
        // Not mastered (accuracy 60%)
        db.chapterStatsDao().upsert(
            ChapterStatsEntity(
                subject = "Chemistry",
                chapter = "Thermodynamics",
                correctCount = 3,
                totalCount = 5,
                lastUpdatedMs = 2_000L
            )
        )
        // Not mastered (too few attempts)
        db.chapterStatsDao().upsert(
            ChapterStatsEntity(
                subject = "Maths",
                chapter = "Matrices",
                correctCount = 3,
                totalCount = 3,
                lastUpdatedMs = 3_000L
            )
        )

        val mastered = db.chapterStatsDao().countMastered()
        assertEquals(1, mastered)

        val profile = FriendsRepository.buildMyPublicProfile(
            context = context,
            nowMs = 10_000L,
            chaptersDoneOverride = mastered
        )
        assertTrue(profile.chaptersDone > 0)
        assertEquals(1, profile.chaptersDone)
    }
}
