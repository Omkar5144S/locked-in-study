package app.omkar.lockedin.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * G3 (v3.4.1.7): Baseline Profile generator for critical startup & navigation journeys.
 * Executed on CI x86_64 emulator via `.github/workflows/baseline-profile.yml`
 * (`./gradlew :benchmark:connectedBenchmarkAndroidTest`). Never run on Termux ARM64.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun coldStartTodayHubToFocus() = baselineProfileRule.collect(
        packageName = "app.omkar.lockedin",
        includeInStartupProfile = true
    ) {
        pressHome()
        startActivityAndWait()
        device.wait(Until.hasObject(By.pkg("app.omkar.lockedin")), 5_000)
        device.waitForIdle()
        // Navigate Today Hub -> Focus tab when CTA/tab label is visible
        device.findObject(By.textContains("Focus"))?.click()
        device.waitForIdle()
    }

    @Test
    fun coldStartTodayHubToNotebookAndBack() = baselineProfileRule.collect(
        packageName = "app.omkar.lockedin",
        includeInStartupProfile = false
    ) {
        pressHome()
        startActivityAndWait()
        device.wait(Until.hasObject(By.pkg("app.omkar.lockedin")), 5_000)
        device.waitForIdle()
        device.findObject(By.textContains("Notes"))?.click()
        device.waitForIdle()
        device.pressBack()
        device.waitForIdle()
    }
}
