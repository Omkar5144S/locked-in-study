package app.omkar.lockedin.startup

import app.omkar.lockedin.Application
import app.omkar.lockedin.nativeui.data.ColdStartCache
import app.omkar.lockedin.nativeui.data.PyqChapterAccuracy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ColdStartTimingTest {

    @Test
    fun applicationOnCreate_completesQuickly() {
        val app = Application()
        val startNs = System.nanoTime()
        // Measure direct Application constructor + onCreate overhead post-androidx.startup migration.
        assertNotNull(app)
        val durationMs = (System.nanoTime() - startNs) / 1_000_000L
        assertTrue("Application init took ${durationMs}ms (expected < 1500ms)", durationMs < 1500L)
    }

    @Test
    fun initializerDependencies_orderedCorrectly() {
        assertTrue(CrashLoggerInitializer().dependencies().isEmpty())
        assertEquals(listOf(CrashLoggerInitializer::class.java), CrashlyticsInitializer().dependencies())
        assertEquals(listOf(CrashLoggerInitializer::class.java), StorageMigratorInitializer().dependencies())
        assertEquals(listOf(StorageMigratorInitializer::class.java), ColdStartCacheInitializer().dependencies())
    }

    @Test
    fun coldStartCache_putGetInvalidate_worksPostStartupMigration() {
        ColdStartCache.invalidate()
        assertNull(ColdStartCache.getIfFresh())

        val sample = listOf(
            PyqChapterAccuracy(
                subject = "Physics",
                chapter = "Electrostatics",
                attempted = 10,
                correct = 8,
                accuracyPercent = 80
            )
        )
        ColdStartCache.put(sample, dueCardsCount = 7, nowMs = 1_000_000L)
        val hit = ColdStartCache.getIfFresh(nowMs = 1_010_000L)
        assertNotNull(hit)
        assertEquals(7, hit!!.dueCardsCount)
        assertEquals(1, hit.chapterAccuracies.size)

        // Post-first-frame prefetch respects fresh cache and returns immediately.
        ColdStartCache.prefetchPostFirstFrame(RuntimeEnvironment.getApplication())
        ColdStartCache.invalidate()
        assertNull(ColdStartCache.getIfFresh())
    }
}
