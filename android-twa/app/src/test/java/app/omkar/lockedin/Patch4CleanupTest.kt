package app.omkar.lockedin

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.StudentContextEntity
import app.omkar.lockedin.nativeui.ai.AiKeyBackend
import app.omkar.lockedin.nativeui.ai.AiKeyStore
import app.omkar.lockedin.nativeui.ai.AiProvider
import app.omkar.lockedin.nativeui.ai.ByokVault
import app.omkar.lockedin.nativeui.data.AccountMigrationManager
import app.omkar.lockedin.nativeui.data.FeedbackEntry
import app.omkar.lockedin.nativeui.data.WeeklyReviewLogic
import app.omkar.lockedin.nativeui.data.WeeklyReviewRepository
import app.omkar.lockedin.nativeui.ui.notebook.PageFrameLogic
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class Patch4CleanupTest {

    private fun findMainSourceRoot(): File {
        val candidates = listOf(
            File("src/main"),
            File("app/src/main"),
            File("android-twa/app/src/main")
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate src/main from ${File(".").absolutePath}")
    }

    @Test
    fun `M-08 structural check - zero ByokVault getConfig sync calls remain in src main`() {
        val root = findMainSourceRoot()
        val offenders = root.walkTopDown()
            .filter { it.isFile && (it.extension == "kt" || it.extension == "java") }
            .filter { it.name != "ByokVault.kt" }
            .flatMap { file ->
                file.readLines().mapIndexedNotNull { idx, line ->
                    if (line.contains("ByokVault.getConfig(")) "${file.path}:${idx + 1}: $line" else null
                }
            }
            .toList()
        assertTrue(
            "Expected zero ByokVault.getConfig( calls in src/main, found:\n${offenders.joinToString("\n")}",
            offenders.isEmpty()
        )
    }

    @Test
    fun `dead code structural check - removed symbols absent from src main`() {
        val root = findMainSourceRoot()
        val forbidden = listOf("resolveConflict(", "ConflictResolutionChoice", "COLLECTION_STREAK_STATE")
        val offenders = root.walkTopDown()
            .filter { it.isFile && (it.extension == "kt" || it.extension == "java") }
            .flatMap { file ->
                val text = file.readText()
                forbidden.filter { text.contains(it) }.map { "${file.path}: $it" }
            }
            .toList()
        assertTrue(
            "Expected removed dead symbols absent from src/main, found:\n${offenders.joinToString("\n")}",
            offenders.isEmpty()
        )
    }

    @Test
    fun `double-tap at (200, 100) zooms to 2x keeping tap pinned and second tap resets to fit`() {
        val w = 1000f
        val h = 800f
        val tapX = 200f
        val tapY = 100f

        val (z1, panX1, panY1) = PageFrameLogic.computeDoubleTapTransform(
            tapX = tapX,
            tapY = tapY,
            currentZoom = 1f,
            panX = 0f,
            panY = 0f,
            pageWidth = w,
            pageHeight = h,
            clampBounded = true
        )
        assertEquals(2f, z1, 0.001f)
        // Verify world point under (tapX, tapY) stays pinned at (tapX, tapY) after zoom.
        val pivotX = w * 0.5f
        val pivotY = h * 0.5f
        val worldX = (tapX - pivotX) / 1f + pivotX
        val worldY = (tapY - pivotY) / 1f + pivotY
        val screenXAfter = (worldX - pivotX) * z1 + pivotX + panX1
        val screenYAfter = (worldY - pivotY) * z1 + pivotY + panY1
        assertEquals(tapX, screenXAfter, 0.5f)
        assertEquals(tapY, screenYAfter, 0.5f)

        val (z2, panX2, panY2) = PageFrameLogic.computeDoubleTapTransform(
            tapX = tapX,
            tapY = tapY,
            currentZoom = z1,
            panX = panX1,
            panY = panY1,
            pageWidth = w,
            pageHeight = h,
            clampBounded = true
        )
        assertEquals(1f, z2, 0.001f)
        assertEquals(0f, panX2, 0.001f)
        assertEquals(0f, panY2, 0.001f)
    }

    @Test
    fun `FeedbackWriter timeout guard settles false once on hanging network`() {
        val calls = AtomicInteger(0)
        val latch = CountDownLatch(1)
        var capturedResult: Boolean? = null
        var deferredFinish: ((Boolean) -> Unit)? = null

        WeeklyReviewRepository.runWithAckTimeout(
            timeoutMs = 50L,
            onResult = { acked ->
                capturedResult = acked
                calls.incrementAndGet()
                latch.countDown()
            }
        ) { finish ->
            deferredFinish = finish
            // Simulate hung network call — never invokes finish immediately.
        }

        assertTrue("Expected timeout callback", latch.await(2L, TimeUnit.SECONDS))
        assertEquals(false, capturedResult)
        // Late server response after timeout must be ignored (single settlement).
        deferredFinish?.invoke(true)
        assertEquals(1, calls.get())
    }

    @Test
    fun `flushQueue prevents concurrent duplicate writes on flaky network`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("lockedin_weekly_review", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        WeeklyReviewRepository.resetForTest()

        val entry = FeedbackEntry(
            uid = "u1",
            rating = 5,
            comment = "great app",
            createdAtMs = 1_000L,
            appVersion = "3.5.21"
        )
        prefs.edit()
            .putString(WeeklyReviewLogic.KEY_FEEDBACK_QUEUE, WeeklyReviewLogic.enqueue("[]", entry))
            .commit()

        val writeCount = AtomicInteger(0)
        val savedCallback = ArrayList<(Boolean) -> Unit>()
        WeeklyReviewRepository.uidProvider = { "u1" }
        WeeklyReviewRepository.onlineChecker = { true }
        WeeklyReviewRepository.feedbackWriter = WeeklyReviewRepository.FeedbackWriter { _, _, onResult ->
            writeCount.incrementAndGet()
            savedCallback.add(onResult)
        }

        // Two concurrent flush attempts while first write is still in flight.
        WeeklyReviewRepository.flushQueue(context, force = true)
        WeeklyReviewRepository.flushQueue(context, force = true)
        assertEquals(1, writeCount.get())

        // Resolve first attempt as unacked (flaky network) -> entry stays queued.
        savedCallback.first().invoke(false)
        assertEquals(1, WeeklyReviewLogic.peekAll(prefs.getString(WeeklyReviewLogic.KEY_FEEDBACK_QUEUE, "[]")).size)
        WeeklyReviewRepository.resetForTest()
    }

    @Test
    fun `CrashLogger sanitize redacts key token api_key access_token and existing patterns`() {
        val raw = "GET https://api.example.com/x?key=FAKE_TOKEN&token=SECRET_TOK&api_key=MY_API_KEY&access_token=ACC_123 " +
            "Authorization: Bearer abc.def.ghi AIzaSyFAKEKEY12345678901234567890 " +
            "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.dozjgNryP4J3jVmNHl0w5N_XgL0n3I9PlFUP0THsR8U"
        val cleaned = CrashLogger.sanitize(raw)

        assertTrue(cleaned.contains("key=[REDACTED]"))
        assertTrue(cleaned.contains("token=[REDACTED]"))
        assertTrue(cleaned.contains("api_key=[REDACTED]"))
        assertTrue(cleaned.contains("access_token=[REDACTED]"))
        assertTrue(cleaned.contains("Bearer [REDACTED]"))
        assertFalse(cleaned.contains("FAKE_TOKEN"))
        assertFalse(cleaned.contains("SECRET_TOK"))
        assertFalse(cleaned.contains("MY_API_KEY"))
        assertFalse(cleaned.contains("ACC_123"))
        assertFalse(cleaned.contains("AIzaSyFAKEKEY"))
        assertFalse(cleaned.contains("eyJhbGciOi"))
    }

    @Test
    fun `clearLocalUserData clears ByokVault, auth prefs, and Room tables`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val origEncryptedFactory = ByokVault.encryptedPrefsFactory
        val origFallbackFactory = ByokVault.fallbackPrefsFactory
        val fakeEncPrefs: SharedPreferences = context.getSharedPreferences("test_byok_clear_enc", Context.MODE_PRIVATE)
        val fakeFbPrefs: SharedPreferences = context.getSharedPreferences("test_byok_clear_fb", Context.MODE_PRIVATE)
        fakeEncPrefs.edit().clear().commit()
        fakeFbPrefs.edit().clear().commit()
        ByokVault.resetForTest()
        ByokVault.encryptedPrefsFactory = { fakeEncPrefs }
        ByokVault.fallbackPrefsFactory = { fakeFbPrefs }
        val db = AppDatabase.build(context)
        try {
            ByokVault.saveConfig(context, AiProvider.GEMINI, "sk-test-key-1234", "gemini-2.5-flash", "")
            assertTrue("Expected ByokVault configured before clear", ByokVault.getConfig(context).isConfigured)

            val authPrefs = context.getSharedPreferences("lockedin_auth_onboarding_v1", Context.MODE_PRIVATE)
            authPrefs.edit()
                .putString("signed_in_email", "user@example.com")
                .putString("firebase_uid", "uid123")
                .commit()

            db.studentContextDao().upsert(StudentContextEntity(id = "singleton", json = "{}", refreshedAtMs = 1L))
            assertTrue("Expected Room row present before clear", db.studentContextDao().get() != null)

            // Ensure AiKeyStore clearAll works with no exceptions on Robolectric.
            val clearedBackend = object : AiKeyBackend {
                var cleared = false
                override fun getString(key: String): String? = null
                override fun putString(key: String, value: String) {}
                override fun remove(key: String) {}
                override fun clear() { cleared = true }
            }
            AiKeyStore(clearedBackend).clearAll()
            assertTrue("Expected AiKeyStore cleared", clearedBackend.cleared)

            AccountMigrationManager.clearLocalUserData(context, databaseOverride = db)

            assertFalse("Expected ByokVault cleared", ByokVault.getConfig(context).isConfigured)
            assertTrue("Expected PREFS_AUTH cleared", authPrefs.all.isEmpty())
            assertTrue("Expected Room tables cleared", db.studentContextDao().get() == null)
        } finally {
            runCatching { db.close() }
            ByokVault.encryptedPrefsFactory = origEncryptedFactory
            ByokVault.fallbackPrefsFactory = origFallbackFactory
            ByokVault.resetForTest()
        }
    }
}
