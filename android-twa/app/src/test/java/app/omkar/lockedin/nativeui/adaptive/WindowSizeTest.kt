package app.omkar.lockedin.nativeui.adaptive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowSizeTest {

    @Test
    fun widthClassBoundaries() {
        assertEquals(WindowWidthSizeClass.Compact, windowWidthSizeClass(360))
        assertEquals(WindowWidthSizeClass.Compact, windowWidthSizeClass(412))
        assertEquals(WindowWidthSizeClass.Compact, windowWidthSizeClass(599))
        assertEquals(WindowWidthSizeClass.Medium, windowWidthSizeClass(600))
        assertEquals(WindowWidthSizeClass.Medium, windowWidthSizeClass(800))
        assertEquals(WindowWidthSizeClass.Medium, windowWidthSizeClass(839))
        assertEquals(WindowWidthSizeClass.Expanded, windowWidthSizeClass(840))
        assertEquals(WindowWidthSizeClass.Expanded, windowWidthSizeClass(1280))
    }

    @Test
    fun phonePortraitUsesBottomBarSinglePane() {
        val size = windowSizeOf(widthDp = 360, heightDp = 800)
        assertTrue(size.isCompact)
        assertFalse(size.useNavRail)
        assertFalse(size.supportsTwoPane)
        assertEquals(16, size.contentHorizontalPaddingDp)
        assertNull(size.maxContentWidthDp)
        assertEquals(2, size.gridColumns)
    }

    @Test
    fun phoneLandscapeUsesRailAndTwoPane() {
        val size = windowSizeOf(widthDp = 800, heightDp = 360)
        assertTrue(size.isMedium)
        assertTrue(size.useNavRail)
        assertTrue(size.supportsTwoPane)
        assertEquals(20, size.contentHorizontalPaddingDp)
        assertEquals(760, size.maxContentWidthDp)
        assertEquals(3, size.gridColumns)
    }

    @Test
    fun tabletLandscapeExpandedUsesFourColumns() {
        val size = windowSizeOf(widthDp = 1280, heightDp = 800)
        assertTrue(size.isExpanded)
        assertTrue(size.useNavRail)
        assertTrue(size.supportsTwoPane)
        assertEquals(28, size.contentHorizontalPaddingDp)
        assertEquals(960, size.maxContentWidthDp)
        assertEquals(4, size.gridColumns)
    }

    @Test
    fun shortSplitWindowSuppressesTwoPane() {
        val size = windowSizeOf(widthDp = 700, heightDp = 280)
        assertTrue(size.useNavRail)
        assertFalse(size.supportsTwoPane)
        assertTrue(size.isLandscape)
    }

    @Test
    fun compactLandscapeReportsIsLandscapeWithoutCrampingRail() {
        val size = windowSizeOf(widthDp = 540, heightDp = 300)
        assertTrue(size.isCompact)
        assertFalse(size.useNavRail)
        assertTrue(size.isLandscape)

        val portrait = windowSizeOf(widthDp = 360, heightDp = 800)
        assertFalse(portrait.isLandscape)

        val forcedConfig = windowSizeOf(widthDp = 400, heightDp = 400, orientationLandscape = true)
        assertTrue(forcedConfig.isLandscape)
    }

    @Test
    fun windowSizeFromReportsLandscapeAndPortraitCorrectly() {
        val land = WindowSize.from(widthDp = 800, heightDp = 360)
        assertTrue(land.isLandscape)
        assertTrue(land.useNavRail)
        assertEquals(WindowWidthSizeClass.Medium, land.widthClass)

        val port = WindowSize.from(widthDp = 360, heightDp = 800)
        assertFalse(port.isLandscape)
        assertFalse(port.useNavRail)
        assertEquals(WindowWidthSizeClass.Compact, port.widthClass)
    }

    @Test
    fun windowSizeFromPxAndAuthoritativeResolverUpdateOnFlip() {
        val portraitPx = androidx.compose.ui.unit.IntSize(1080, 2400)
        val landscapePx = androidx.compose.ui.unit.IntSize(2400, 1080)
        val stalePortraitConfig = WindowSize.from(widthDp = 360, heightDp = 800)

        val fromPortrait = windowSizeFromPx(portraitPx.width, portraitPx.height, density = 3f)
        assertFalse(fromPortrait.isLandscape)
        assertFalse(fromPortrait.useNavRail)
        assertEquals(360, fromPortrait.widthDp)
        assertEquals(800, fromPortrait.heightDp)

        val fromLandscape = resolveAuthoritativeWindowSize(
            measuredPx = landscapePx,
            density = 3f,
            configurationWindowSize = stalePortraitConfig
        )
        assertTrue(fromLandscape.isLandscape)
        assertTrue(fromLandscape.useNavRail)
        assertEquals(800, fromLandscape.widthDp)
        assertEquals(360, fromLandscape.heightDp)

        val fallback = resolveAuthoritativeWindowSize(
            measuredPx = null,
            density = 3f,
            configurationWindowSize = WindowSize.from(850, 400)
        )
        assertTrue(fallback.isLandscape)
        assertTrue(fallback.useNavRail)
        assertEquals(WindowWidthSizeClass.Expanded, fallback.widthClass)
    }
}
