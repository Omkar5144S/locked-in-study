package app.omkar.lockedin.nativeui.ui.notebook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v3.5.37 G1–G3 pure-JVM tests for Pointer-Anchored Radial Menu geometry and cleanup invariants.
 */
class PointerRadialMenuTest {

    @Test
    fun deadZoneReturnsNoSelection() {
        assertEquals(-1, RadialMenuGeometry.slotIndexForVector(0f, 0f, slotCount = 6, deadZonePx = 24f))
        assertEquals(-1, RadialMenuGeometry.slotIndexForVector(10f, 10f, slotCount = 6, deadZonePx = 24f))
        assertEquals(-1, RadialMenuGeometry.slotIndexForVector(Float.NaN, 50f, slotCount = 6, deadZonePx = 24f))
    }

    @Test
    fun angleMappingCoversAllSixSlotsClockwiseFromTop() {
        assertEquals(0, RadialMenuGeometry.slotIndexForVector(0f, -60f, 6, 24f))    // 12 o'clock (Pen)
        assertEquals(1, RadialMenuGeometry.slotIndexForVector(52f, -30f, 6, 24f))   // 2 o'clock (Hi-lite)
        assertEquals(2, RadialMenuGeometry.slotIndexForVector(52f, 30f, 6, 24f))    // 4 o'clock (Erase)
        assertEquals(3, RadialMenuGeometry.slotIndexForVector(0f, 60f, 6, 24f))     // 6 o'clock (Lasso)
        assertEquals(4, RadialMenuGeometry.slotIndexForVector(-52f, 30f, 6, 24f))   // 8 o'clock (Undo)
        assertEquals(5, RadialMenuGeometry.slotIndexForVector(-52f, -30f, 6, 24f))  // 10 o'clock (Color)
    }

    @Test
    fun clampedOriginKeepsMenuWithinContainerBounds() {
        val (leftX, topY) = RadialMenuGeometry.clampedOrigin(0f, 0f, 800f, 1200f, 96f)
        assertTrue("originX clamped from left edge", leftX >= 104)
        assertTrue("originY clamped from top edge", topY >= 104)

        val (rightX, botY) = RadialMenuGeometry.clampedOrigin(799f, 1199f, 800f, 1200f, 96f)
        assertTrue("originX clamped from right edge", rightX <= 696)
        assertTrue("originY clamped from bottom edge", botY <= 1096)
    }

    @Test
    fun quickColorCycleAlwaysChangesColor() {
        val c0 = 0xFF111827L
        val c1 = RadialMenuGeometry.nextQuickColorArgb(c0, isLightPaper = true)
        assertNotEquals(c0, c1)
        val d0 = 0xFFF8FAFCL
        val d1 = RadialMenuGeometry.nextQuickColorArgb(d0, isLightPaper = false)
        assertNotEquals(d0, d1)
    }

    @Test
    fun v3537CleanupAndRadialMenuInvariantsHold() {
        val screen = File("src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt").readText()
        val menu = File("src/main/java/app/omkar/lockedin/nativeui/ui/notebook/PointerRadialMenu.kt").readText()

        // G1: no redundant attachedVm != null guard; SideEffect cleanup moved to child composable.
        assertFalse(
            "NotebookScreen must not retain redundant 'committed != null && attachedVm != null'",
            screen.contains("committed != null && attachedVm != null")
        )
        assertTrue(
            "NotebookScreen must isolate pendingHandoffStrokes cleanup in PendingHandoffCleanupEffect",
            screen.contains("private fun PendingHandoffCleanupEffect(")
        )
        assertTrue(
            "NotebookScreen must mount PointerRadialMenuOverlay unconditionally",
            screen.contains("PointerRadialMenuOverlay(")
        )
        assertTrue("NotebookScreen must include RADIAL_MENU gesture mode", screen.contains("RADIAL_MENU"))

        // G2/G3: Placement-phase offset, draw-phase graphicsLayer, drawWithCache + Path.rewind().
        assertTrue("PointerRadialMenu must position via Modifier.offset lambda", menu.contains(".offset {"))
        assertTrue("PointerRadialMenu must animate via Modifier.graphicsLayer", menu.contains(".graphicsLayer {"))
        assertTrue("PointerRadialMenu must cache wedges via drawWithCache", menu.contains(".drawWithCache {"))
        assertTrue("PointerRadialMenu must reuse path via wedgePath.rewind()", menu.contains("wedgePath.rewind()"))
        assertFalse("PointerRadialMenu must not use Path.reset()", menu.contains(".reset()"))
    }
}
