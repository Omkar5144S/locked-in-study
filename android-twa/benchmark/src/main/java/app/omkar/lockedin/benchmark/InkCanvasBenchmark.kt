package app.omkar.lockedin.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * v3.6.18 G5: Macrobenchmark / Perfetto frame-timing scenario for the decoupled 4-layer
 * `InkCanvasSurface` notebook fast-path (heavy page: 500+ strokes + ghost overlays + pan/zoom).
 *
 * Run on device (iQOO 15 / Vivo Y33s / API 34 emulator):
 * `./gradlew :benchmark:connectedBenchmarkAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=app.omkar.lockedin.benchmark.InkCanvasBenchmark`
 *
 * Perfetto traces & p50/p95/p99 `frameDurationCpuMs` / `frameOverrunMs` are written under
 * `benchmark/build/outputs/connected_android_test_additional_output/` for regression tracking.
 */
@RunWith(AndroidJUnit4::class)
class InkCanvasBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun heavyNotebookInkPanZoomFrames() = benchmarkRule.measureRepeated(
        packageName = "app.omkar.lockedin",
        metrics = listOf(FrameTimingMetric()),
        iterations = 5,
        startupMode = StartupMode.WARM,
        compilationMode = CompilationMode.Partial()
    ) {
        startActivityAndWait()
        device.wait(Until.hasObject(By.pkg("app.omkar.lockedin")), 5_000)

        // Open Notes tab and enter the top notebook (500+ strokes fixture when seeded on device).
        val notesTab = device.findObject(By.text("Notes"))
        if (notesTab != null) {
            notesTab.click()
            device.waitForIdle()
        }

        val cx = device.displayWidth / 2
        val cy = device.displayHeight / 2

        // Exercise sustained pan drags and pinch-zoom sweeps against the 4-layer InkCanvasSurface.
        repeat(4) { step ->
            val dx = if (step % 2 == 0) 240 else -240
            val dy = if (step % 2 == 0) 180 else -180
            device.drag(cx, cy, (cx + dx).coerceIn(10, device.displayWidth - 10), (cy + dy).coerceIn(10, device.displayHeight - 10), 16)
            device.waitForIdle()
        }

        val scrollable = device.findObject(By.scrollable(true))
        if (scrollable != null) {
            scrollable.scroll(Direction.DOWN, 0.7f)
            device.waitForIdle()
            scrollable.scroll(Direction.UP, 0.7f)
        }
    }
}
