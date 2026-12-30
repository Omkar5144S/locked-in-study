package app.omkar.lockedin.nativeui.ai.local

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.ui.settings.SenseiModelSettingsContent
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import kotlin.io.path.createTempDirectory

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w480dp-h1000dp-mdpi")
class SenseiModelTransparencyTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun storageVerificationLocksInferenceUntilSha256Verified() {
        val dir = createTempDirectory("sensei_test_").toFile()
        try {
            val spec = LocalAiModelCatalog.GEMMA_3_1B
            val manager = SenseiModelManager(dir, spec, minValidBytes = 16L)
            assertTrue(manager.status.value is SenseiModelStatus.ModelMissing)
            assertFalse(manager.isReadyForInference())

            val file = LocalAiModelStorage.modelFileInDir(dir, spec)
            file.writeBytes(ByteArray(64) { it.toByte() })

            // Unverified file without SHA-256 sidecar MUST keep inference locked.
            val unverified = manager.refresh()
            assertTrue(unverified is SenseiModelStatus.Ready)
            assertFalse((unverified as SenseiModelStatus.Ready).verifiedSha256)
            assertFalse(manager.isReadyForInference())

            // After writing matching SHA-256 sidecar, inference unlocks.
            LocalAiModelStorage.writeVerifiedMarker(file)
            val verified = manager.refresh()
            assertTrue(verified is SenseiModelStatus.Ready)
            assertTrue((verified as SenseiModelStatus.Ready).verifiedSha256)
            assertTrue(manager.isReadyForInference())

            // Delete returns cleanly to ModelMissing.
            val deleted = manager.deleteModel()
            assertTrue(deleted is SenseiModelStatus.ModelMissing)
            assertFalse(manager.isReadyForInference())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun downloadWithoutUrlReportsExplicitDownloadFailed() = runBlocking {
        val dir = createTempDirectory("sensei_dl_fail_").toFile()
        try {
            val manager = SenseiModelManager(dir, LocalAiModelCatalog.GEMMA_3_1B, minValidBytes = 16L)
            val result = manager.downloadFromUrl(null)
            assertTrue(result is SenseiModelStatus.DownloadFailed)
            assertFalse(manager.isReadyForInference())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun formatBytesProducesReadableUnits() {
        assertEquals("0 B", LocalAiModelStorage.formatBytes(0L))
        assertEquals("1.0 MB", LocalAiModelStorage.formatBytes(1_048_576L))
        assertEquals("2.00 GB", LocalAiModelStorage.formatBytes(2L * 1024L * 1024L * 1024L))
    }

    @Test
    fun composeDisplaysModelMissingState() {
        val status = SenseiModelStatus.ModelMissing(
            spec = LocalAiModelCatalog.GEMMA_3_1B,
            targetPath = "/data/user/0/app.omkar.lockedin/files/sensei_models/gemma-3-1b-w4-afp16.litertlm"
        )
        renderStatus(status)
        composeRule.onNodeWithText("Model Missing").assertIsDisplayed()
        composeRule.onNodeWithText("LiteRT-LM v0.21.0").assertIsDisplayed()
        composeRule.onNodeWithText(status.targetPath).assertIsDisplayed()
        composeRule.onNodeWithText("Inference Gate: LOCKED (model must be fully verified on disk)").assertIsDisplayed()
    }

    @Test
    fun composeDisplaysDownloadingStateWithProgress() {
        val status = SenseiModelStatus.Downloading(
            spec = LocalAiModelCatalog.GEMMA_3_1B,
            targetPath = "/files/sensei_models/gemma-3-1b-w4-afp16.litertlm",
            bytesDownloaded = 385_000_000L,
            totalBytes = 770_000_000L
        )
        renderStatus(status)
        composeRule.onNodeWithText("Downloading").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel Download").assertIsDisplayed()
    }

    @Test
    fun composeDisplaysDownloadFailedState() {
        val status = SenseiModelStatus.DownloadFailed(
            spec = LocalAiModelCatalog.GEMMA_3_1B,
            targetPath = "/files/sensei_models/gemma-3-1b-w4-afp16.litertlm",
            reason = "Checksum mismatch after download."
        )
        renderStatus(status)
        composeRule.onNodeWithText("Download Failed").assertIsDisplayed()
        composeRule.onNodeWithText("Checksum mismatch after download.").assertIsDisplayed()
        composeRule.onNodeWithText("Retry Download").assertIsDisplayed()
    }

    @Test
    fun composeDisplaysReadyVerifiedState() {
        val status = SenseiModelStatus.Ready(
            spec = LocalAiModelCatalog.GEMMA_3_1B,
            targetPath = "/files/sensei_models/gemma-3-1b-w4-afp16.litertlm",
            fileSizeBytes = 770_000_000L,
            verifiedSha256 = true
        )
        renderStatus(status)
        composeRule.onNodeWithText("Verified & Ready").assertIsDisplayed()
        composeRule.onNodeWithText("Inference Gate: UNLOCKED (verified on disk)").assertIsDisplayed()
    }

    private fun renderStatus(status: SenseiModelStatus) {
        composeRule.setContent {
            LockedInTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    SenseiModelSettingsContent(
                        status = status,
                        palette = LocalLockedInPalette.current,
                        onStartDownload = {},
                        onCancelDownload = {},
                        onRetryDownload = {},
                        onDeleteModel = {},
                        onRefresh = {}
                    )
                }
            }
        }
    }
}
