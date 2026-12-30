package app.omkar.lockedin.nativeui.ink

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v3.5.36 G4 empirical Compose recomposition-count test (runs on Linux CI Robolectric runners).
 * Verifies that reading the wet-stroke tick strictly inside drawWithCache/onDrawBehind keeps
 * parent, static layer, and wet layer recomposition counts at 0 across continuous pointer moves,
 * while invalidating the wet layer draw phase on tick updates.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class InkHotfix3536RecompositionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun drawPhaseTickIsolationProducesZeroParentAndStaticRecompositions() {
        var parentRecompositions = 0
        var staticLayerRecompositions = 0
        var wetLayerRecompositions = 0
        var wetDrawInvocations = 0
        var liveTick by mutableIntStateOf(0)
        var hostView: View? = null

        @Composable
        fun StaticLayerStub() {
            SideEffect { staticLayerRecompositions++ }
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        onDrawBehind {
                            drawLine(Color.Gray, Offset.Zero, Offset(size.width, size.height), strokeWidth = 1f)
                        }
                    }
            )
        }

        @Composable
        fun WetLayerStub(readTick: () -> Int) {
            SideEffect { wetLayerRecompositions++ }
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        onDrawBehind {
                            @Suppress("UNUSED_VARIABLE")
                            val t = readTick()
                            wetDrawInvocations++
                            drawCircle(Color.Blue, radius = 4f, center = Offset(t.toFloat(), t.toFloat()))
                        }
                    }
            )
        }

        composeRule.setContent {
            hostView = LocalView.current
            SideEffect { parentRecompositions++ }
            Box(modifier = Modifier.size(200.dp)) {
                StaticLayerStub()
                WetLayerStub(readTick = { liveTick })
            }
        }
        composeRule.waitForIdle()
        val bmp = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        composeRule.runOnIdle { hostView?.draw(canvas) }

        val initialParent = parentRecompositions
        val initialStatic = staticLayerRecompositions
        val initialWet = wetLayerRecompositions
        val initialDraws = wetDrawInvocations

        // Simulate 25 consecutive ACTION_MOVE ticks and trigger draw passes.
        repeat(25) {
            composeRule.runOnIdle { liveTick++ }
            composeRule.waitForIdle()
            composeRule.runOnIdle { hostView?.draw(canvas) }
        }
        bmp.recycle()

        assertEquals("Parent must not recompose during ACTION_MOVE", initialParent, parentRecompositions)
        assertEquals("Static layer must not recompose during ACTION_MOVE", initialStatic, staticLayerRecompositions)
        assertEquals("Wet layer must not recompose when tick is read only in draw phase", initialWet, wetLayerRecompositions)
        assertTrue("Wet layer draw phase should invalidate on ticks (initial=$initialDraws, final=$wetDrawInvocations)", wetDrawInvocations > initialDraws)
    }
}
