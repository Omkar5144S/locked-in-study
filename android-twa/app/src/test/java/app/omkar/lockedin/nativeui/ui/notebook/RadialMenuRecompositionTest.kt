package app.omkar.lockedin.nativeui.ui.notebook

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v3.5.37 G3 empirical Compose recomposition-count test.
 * Verifies ZERO recompositions for the parent NotebookScreen stub and ink layers (0, 1, 2)
 * when [PointerRadialMenuOverlay] opens, drags across wedge slots, and closes.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RadialMenuRecompositionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun radialMenuOpenDragCloseCausesZeroParentAndInkLayerRecompositions() {
        var parentRecompositions = 0
        var layer0Recompositions = 0
        var layer1Recompositions = 0
        var layer2Recompositions = 0
        var menuOverlayRecompositions = 0
        var hostView: View? = null
        lateinit var menuState: PointerRadialMenuState

        @Composable
        fun InkLayerStub(onRecompose: () -> Unit) {
            SideEffect { onRecompose() }
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache { onDrawBehind { drawRect(Color.Transparent) } }
            )
        }

        composeRule.setContent {
            hostView = LocalView.current
            val scope = rememberCoroutineScope()
            menuState = rememberPointerRadialMenuState(scope)
            menuState.containerWidthPx = 400f
            menuState.containerHeightPx = 400f
            SideEffect { parentRecompositions++ }
            Box(modifier = Modifier.size(400.dp)) {
                InkLayerStub { layer0Recompositions++ }
                InkLayerStub { layer1Recompositions++ }
                InkLayerStub { layer2Recompositions++ }
                SideEffect { menuOverlayRecompositions++ }
                PointerRadialMenuOverlay(
                    state = menuState,
                    accentColor = Color(0xFF2563EB),
                    surfaceColor = Color(0xFF0F172A),
                    onSurfaceColor = Color.White
                )
            }
        }
        composeRule.waitForIdle()
        val bmp = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        composeRule.runOnIdle { hostView?.draw(canvas) }

        val initParent = parentRecompositions
        val initL0 = layer0Recompositions
        val initL1 = layer1Recompositions
        val initL2 = layer2Recompositions
        val initMenu = menuOverlayRecompositions

        // Open menu at (200, 200), sweep across all 6 radial wedge angles, then commit/close.
        composeRule.runOnIdle { menuState.openAt(200f, 200f) }
        composeRule.waitForIdle()
        composeRule.runOnIdle { hostView?.draw(canvas) }

        val dragPoints = listOf(
            200f to 130f, // 0: Pen
            260f to 165f, // 1: Hi-lite
            260f to 235f, // 2: Erase
            200f to 270f, // 3: Lasso
            140f to 235f, // 4: Undo
            140f to 165f  // 5: Color
        )
        for ((dx, dy) in dragPoints) {
            composeRule.runOnIdle { menuState.updateDrag(dx, dy) }
            composeRule.waitForIdle()
            composeRule.runOnIdle { hostView?.draw(canvas) }
        }

        var selectedAction: RadialMenuAction? = null
        composeRule.runOnIdle {
            selectedAction = menuState.commitAndClose()?.action
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { hostView?.draw(canvas) }
        bmp.recycle()

        assertEquals(RadialMenuAction.CYCLE_COLOR, selectedAction)
        assertEquals("Parent must not recompose during radial menu open/drag/close", initParent, parentRecompositions)
        assertEquals("Layer 0 must not recompose during radial menu open/drag/close", initL0, layer0Recompositions)
        assertEquals("Layer 1 must not recompose during radial menu open/drag/close", initL1, layer1Recompositions)
        assertEquals("Layer 2 must not recompose during radial menu open/drag/close", initL2, layer2Recompositions)
        assertEquals("Radial menu overlay itself must not recompose during open/drag/close", initMenu, menuOverlayRecompositions)
    }
}
