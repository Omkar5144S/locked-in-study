package app.omkar.lockedin.nativeui.ui.onboarding

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class OnboardingGateTest {

    @Test
    fun freshInstallShowsOnboardingV2() {
        assertTrue(OnboardingV2Gate.shouldShow(completedV2 = false, hasExistingPrefsFile = false))
    }

    @Test
    fun upgradeInstallSkipsOnboardingV2() {
        assertFalse(OnboardingV2Gate.shouldShow(completedV2 = false, hasExistingPrefsFile = true))
    }

    @Test
    fun completedV2AlwaysSkipsOnboarding() {
        assertFalse(OnboardingV2Gate.shouldShow(completedV2 = true, hasExistingPrefsFile = false))
        assertFalse(OnboardingV2Gate.shouldShow(completedV2 = true, hasExistingPrefsFile = true))
    }

    @Test
    fun detectsUpgradeFromLegacyPrefsFiles() {
        val tempDir = Files.createTempDirectory("prefs_test").toFile()
        try {
            assertFalse(OnboardingV2Gate.isUpgradeInstall(tempDir))
            File(tempDir, "lockedin_onboarding_prefs.xml").writeText("<map/>")
            assertTrue(OnboardingV2Gate.isUpgradeInstall(tempDir))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
