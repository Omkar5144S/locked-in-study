package app.omkar.lockedin.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Milestone L6 Macrobenchmark suite.
 * Measures cold start (StartupTimingMetric) and Focus/PYQ scroll frames (FrameTimingMetric).
 * Run on physical device or API 34 emulator via `:benchmark:connectedBenchmarkAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun coldStartToFocus() = benchmarkRule.measureRepeated(
        packageName = "app.omkar.lockedin",
        metrics = listOf(StartupTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.COLD,
        compilationMode = CompilationMode.Partial()
    ) {
        pressHome()
        startActivityAndWait()
        device.wait(Until.hasObject(By.pkg("app.omkar.lockedin")), 5_000)
    }

    @Test
    fun focusAndPyqScrollFrames() = benchmarkRule.measureRepeated(
        packageName = "app.omkar.lockedin",
        metrics = listOf(FrameTimingMetric()),
        iterations = 3,
        startupMode = StartupMode.WARM
    ) {
        startActivityAndWait()
        device.wait(Until.hasObject(By.pkg("app.omkar.lockedin")), 5_000)
        val scrollable = device.findObject(By.scrollable(true))
        if (scrollable != null) {
            scrollable.scroll(Direction.DOWN, 0.8f)
            device.waitForIdle()
            scrollable.scroll(Direction.UP, 0.8f)
        }
    }
}
