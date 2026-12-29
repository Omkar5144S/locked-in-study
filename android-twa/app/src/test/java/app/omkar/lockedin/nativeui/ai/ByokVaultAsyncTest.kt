package app.omkar.lockedin.nativeui.ai

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ByokVaultAsyncTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        ByokVault.resetForTest()
        ByokVault.encryptedPrefsFactory = { ctx ->
            ctx.getSharedPreferences("test_byok_async_enc", Context.MODE_PRIVATE).also {
                it.edit().clear().commit()
            }
        }
        ByokVault.fallbackPrefsFactory = { ctx ->
            ctx.getSharedPreferences("test_byok_async_fb", Context.MODE_PRIVATE).also {
                it.edit().clear().commit()
            }
        }
    }

    @After
    fun tearDown() {
        ByokVault.resetForTest()
    }

    @Test
    fun getConfigAsync_runsOffCallingThread_andUpdatesFlow() = runBlocking {
        val callingThread = Thread.currentThread().name
        val executedThread = AtomicReference<String>()
        val executor = Executors.newSingleThreadExecutor { r -> Thread(r, "byok-io-test-worker") }
        try {
            ByokVault.ioDispatcher = executor.asCoroutineDispatcher()
            ByokVault.encryptedPrefsFactory = { ctx ->
                executedThread.set(Thread.currentThread().name)
                ctx.getSharedPreferences("test_byok_async_enc", Context.MODE_PRIVATE)
            }
            ByokVault.saveConfig(context, AiProvider.GEMINI, "sk-test-123", "gemini-2.5-flash")
            ByokVault.resetForTest()
            ByokVault.ioDispatcher = executor.asCoroutineDispatcher()
            ByokVault.encryptedPrefsFactory = { ctx ->
                executedThread.set(Thread.currentThread().name)
                ctx.getSharedPreferences("test_byok_async_enc", Context.MODE_PRIVATE)
            }

            val loaded = ByokVault.getConfigAsync(context)
            assertEquals("sk-test-123", loaded.apiKey)
            assertEquals("byok-io-test-worker", executedThread.get())
            assertNotEquals(callingThread, executedThread.get())
            assertEquals(loaded, ByokVault.cachedConfig())
            assertEquals(loaded, ByokVault.configFlow.value)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun migratedComposablesAndRepos_doNotCallGetConfigSynchronously() {
        val base = File("src/main/java/app/omkar/lockedin/nativeui")
        val targets = listOf(
            "ui/ai/companion/AiCompanionDrawer.kt",
            "ui/ai/mastery/CaptureHubScreen.kt",
            "ui/ai/mastery/LectureDigestScreen.kt",
            "ui/ai/mastery/NotesStudyLens.kt",
            "ai/CopilotController.kt",
            "ai/JarvisCheckInPrompt.kt",
            "ui/ai/lesson/LessonRepository.kt",
            "ui/ai/mastery/MasteryRepository.kt"
        )
        for (rel in targets) {
            val file = File(base, rel)
            assertTrue("Expected file to exist: ${file.path}", file.exists())
            val content = file.readText()
            assertFalse(
                "Found synchronous ByokVault.getConfig( in $rel",
                content.contains("ByokVault.getConfig(")
            )
        }
    }
}
