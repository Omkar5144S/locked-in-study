package app.omkar.lockedin.startup

import app.omkar.lockedin.Application
import app.omkar.lockedin.nativeui.data.ColdStartCache
import app.omkar.lockedin.nativeui.data.PyqChapterAccuracy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM test measuring [Application] init timing, [androidx.startup] initializer ordering,
 * and [ColdStartCache] behavior post-migration.
 */
class ColdStartTimingTest {

    @Test
    fun applicationInit_completesQuickly() {
        val startNs = System.nanoTime()
        val app = Application()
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

        ColdStartCache.invalidate()
        assertNull(ColdStartCache.getIfFresh())
    }
}
