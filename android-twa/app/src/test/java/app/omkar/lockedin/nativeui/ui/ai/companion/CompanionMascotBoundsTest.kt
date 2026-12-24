package app.omkar.lockedin.nativeui.ui.ai.companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionMascotBoundsTest {

    @Test
    fun safeBottomMarginIncludesNavBarPillAndMargin() {
        val margin = CompanionMascotLogic.safeBottomMarginDp(
            navBarHeightDp = 80f,
            senseiPillHeightDp = 48f,
            extraMarginDp = 16f
        )
        assertEquals(144f, margin, 0.01f)
    }

    @Test
    fun safeEndMarginIncludesSideInsetAndCushion() {
        assertEquals(16f, CompanionMascotLogic.safeEndMarginDp(0f), 0.01f)
        assertEquals(40f, CompanionMascotLogic.safeEndMarginDp(24f), 0.01f)
        assertEquals(16f, CompanionMascotLogic.safeEndMarginDp(-5f), 0.01f)
    }

    @Test
    fun clampOffsetXStaysInside320dpContainer() {
        val width = 320f
        val mascotWidth = 72f
        val margin = 16f
        val clampedRight = CompanionMascotLogic.clampOffsetX(
            desiredOffsetPx = 999f,
            mascotWidthPx = mascotWidth,
            containerWidthPx = width,
            marginPx = margin
        )
        val clampedLeft = CompanionMascotLogic.clampOffsetX(
            desiredOffsetPx = -50f,
            mascotWidthPx = mascotWidth,
            containerWidthPx = width,
            marginPx = margin
        )
        assertEquals(232f, clampedRight, 0.01f)
        assertEquals(16f, clampedLeft, 0.01f)
    }

    @Test
    fun newExpressionMoodsProvideNonBlankCues() {
        assertTrue(CompanionMascotLogic.pickCue(CompanionMood.EXCITED, 0).isNotBlank())
        assertTrue(CompanionMascotLogic.pickCue(CompanionMood.THINKING, 0).isNotBlank())
        assertTrue(CompanionMascotLogic.pickCue(CompanionMood.PROUD, 0).isNotBlank())
    }
}
