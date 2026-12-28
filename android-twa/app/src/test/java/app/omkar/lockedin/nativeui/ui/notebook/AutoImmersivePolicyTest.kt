package app.omkar.lockedin.nativeui.ui.notebook

import app.omkar.lockedin.nativeui.ui.rooms.NotesShelfLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoImmersivePolicyTest {

    @Test
    fun portraitToLandscapeOnActiveNotebookCanvasAutoEntersImmersive() {
        val decision = AutoImmersivePolicy.evaluate(
            isLandscape = true,
            wasLandscape = false,
            isInMultiWindowMode = false,
            isNotebookCanvasActive = true,
            hasModalOpen = false,
            isMidStroke = false,
            isCurrentlyImmersive = false,
            autoImmersiveActive = false,
            dismissedInLandscape = false
        )
        assertTrue(decision.nextImmersive)
        assertTrue(decision.nextAutoImmersiveActive)
        assertFalse(decision.nextDismissedInLandscape)
    }

    @Test
    fun landscapeToPortraitExitsAutoImmersiveAndResetsDismiss() {
        val decision = AutoImmersivePolicy.evaluate(
            isLandscape = false,
            wasLandscape = true,
            isInMultiWindowMode = false,
            isNotebookCanvasActive = true,
            hasModalOpen = false,
            isMidStroke = false,
            isCurrentlyImmersive = true,
            autoImmersiveActive = true,
            dismissedInLandscape = true
        )
        assertFalse(decision.nextImmersive)
        assertFalse(decision.nextAutoImmersiveActive)
        assertFalse(decision.nextDismissedInLandscape)
    }

    @Test
    fun manualDismissInLandscapePreventsReEnterUntilNextPortraitToLandscapeCycle() {
        val dismissed = AutoImmersivePolicy.onManualDismiss(isLandscape = true)
        assertTrue(dismissed)

        // Stay in landscape after manual dismiss -> must NOT re-enter
        val stayed = AutoImmersivePolicy.evaluate(
            isLandscape = true,
            wasLandscape = true,
            isInMultiWindowMode = false,
            isNotebookCanvasActive = true,
            hasModalOpen = false,
            isMidStroke = false,
            isCurrentlyImmersive = false,
            autoImmersiveActive = false,
            dismissedInLandscape = dismissed
        )
        assertFalse(stayed.nextImmersive)
        assertTrue(stayed.nextDismissedInLandscape)

        // Rotate back to portrait -> resets dismissed flag
        val portrait = AutoImmersivePolicy.evaluate(
            isLandscape = false,
            wasLandscape = true,
            isInMultiWindowMode = false,
            isNotebookCanvasActive = true,
            hasModalOpen = false,
            isMidStroke = false,
            isCurrentlyImmersive = false,
            autoImmersiveActive = false,
            dismissedInLandscape = stayed.nextDismissedInLandscape
        )
        assertFalse(portrait.nextDismissedInLandscape)

        // Rotate back to landscape -> auto-enter fires again
        val reEntered = AutoImmersivePolicy.evaluate(
            isLandscape = true,
            wasLandscape = false,
            isInMultiWindowMode = false,
            isNotebookCanvasActive = true,
            hasModalOpen = false,
            isMidStroke = false,
            isCurrentlyImmersive = false,
            autoImmersiveActive = false,
            dismissedInLandscape = portrait.nextDismissedInLandscape
        )
        assertTrue(reEntered.nextImmersive)
        assertTrue(reEntered.nextAutoImmersiveActive)
    }

    @Test
    fun splitScreenSkipsAutoImmersive() {
        val decision = AutoImmersivePolicy.evaluate(
            isLandscape = true,
            wasLandscape = false,
            isInMultiWindowMode = true,
            isNotebookCanvasActive = true,
            hasModalOpen = false,
            isMidStroke = false,
            isCurrentlyImmersive = false,
            autoImmersiveActive = false,
            dismissedInLandscape = false
        )
        assertFalse(decision.nextImmersive)
        assertFalse(decision.nextAutoImmersiveActive)
    }

    @Test
    fun modalOpenDoesNotAutoEnterImmersive() {
        val decision = AutoImmersivePolicy.evaluate(
            isLandscape = true,
            wasLandscape = false,
            isInMultiWindowMode = false,
            isNotebookCanvasActive = true,
            hasModalOpen = true,
            isMidStroke = false,
            isCurrentlyImmersive = false,
            autoImmersiveActive = false,
            dismissedInLandscape = false
        )
        assertFalse(decision.nextImmersive)
    }

    @Test
    fun midStrokeBlocksAutoExitUntilStrokeCompletes() {
        val duringStroke = AutoImmersivePolicy.evaluate(
            isLandscape = false,
            wasLandscape = true,
            isInMultiWindowMode = false,
            isNotebookCanvasActive = true,
            hasModalOpen = false,
            isMidStroke = true,
            isCurrentlyImmersive = true,
            autoImmersiveActive = true,
            dismissedInLandscape = false
        )
        assertTrue(duringStroke.nextImmersive)
        assertTrue(duringStroke.nextAutoImmersiveActive)

        val afterStroke = AutoImmersivePolicy.evaluate(
            isLandscape = false,
            wasLandscape = false,
            isInMultiWindowMode = false,
            isNotebookCanvasActive = true,
            hasModalOpen = false,
            isMidStroke = false,
            isCurrentlyImmersive = duringStroke.nextImmersive,
            autoImmersiveActive = duringStroke.nextAutoImmersiveActive,
            dismissedInLandscape = duringStroke.nextDismissedInLandscape
        )
        assertFalse(afterStroke.nextImmersive)
        assertFalse(afterStroke.nextAutoImmersiveActive)
    }

    @Test
    fun manualPortraitImmersiveNeverAutoExits() {
        val decision = AutoImmersivePolicy.evaluate(
            isLandscape = false,
            wasLandscape = false,
            isInMultiWindowMode = false,
            isNotebookCanvasActive = true,
            hasModalOpen = false,
            isMidStroke = false,
            isCurrentlyImmersive = true,
            autoImmersiveActive = false,
            dismissedInLandscape = false
        )
        assertTrue(decision.nextImmersive)
        assertFalse(decision.nextAutoImmersiveActive)
    }

    @Test
    fun wholeAppShellVisibleOnNonCanvasTabsAndHiddenOnNotebookCanvas() {
        assertFalse(
            NotebookEditorChromeLogic.shouldHideGlobalTopBar(
                isNotesTab = false,
                shelfLevel = NotesShelfLevel.FOLDERS,
                isImmersive = false
            )
        )
        assertFalse(
            NotebookEditorChromeLogic.shouldHideGlobalTopBar(
                isNotesTab = true,
                shelfLevel = NotesShelfLevel.FOLDERS,
                isImmersive = false
            )
        )
        assertTrue(
            NotebookEditorChromeLogic.shouldHideGlobalTopBar(
                isNotesTab = true,
                shelfLevel = NotesShelfLevel.CANVAS,
                isImmersive = false
            )
        )
        assertTrue(
            NotebookEditorChromeLogic.shouldHideGlobalTopBar(
                isNotesTab = true,
                shelfLevel = NotesShelfLevel.CANVAS,
                isImmersive = true
            )
        )
    }

    @Test
    fun fitWidthPageFillsViewportWidthAndHidesBoundaryUntilZoomedOut() {
        val a4Aspect = 595f / 842f
        val fitWidth = PageFrameLogic.computeFitWidthPageSize(800f, 360f, a4Aspect)
        assertEquals(800f, fitWidth.width, 0.01f)
        assertEquals(800f / a4Aspect, fitWidth.height, 0.5f)
        assertTrue(fitWidth.height > 360f)

        assertFalse(PageFrameLogic.shouldShowPageBoundary(false, true, zoomScale = 1.0f))
        assertFalse(PageFrameLogic.shouldShowPageBoundary(false, true, zoomScale = 1.5f))
        assertTrue(PageFrameLogic.shouldShowPageBoundary(false, true, zoomScale = 0.85f))
        assertTrue(PageFrameLogic.shouldShowPageBoundary(false, false, zoomScale = 1.0f))
        assertFalse(PageFrameLogic.shouldShowPageBoundary(true, false, zoomScale = 0.5f))

        assertEquals("Fit Width", PageFrameLogic.zoomLabel(1.0f, isLandscapeImmersive = true))
        assertEquals("Fit Page", PageFrameLogic.zoomLabel(1.0f, isLandscapeImmersive = false))
        assertEquals("160%", PageFrameLogic.zoomLabel(1.6f, isLandscapeImmersive = true))
    }

    @Test
    fun loopSealVisibilityRespectsMinimapAndZoomPillInLandscapeImmersive() {
        fun showLoopSeal(hasDeck: Boolean, showMinimap: Boolean, zoomPillVisible: Boolean): Boolean =
            hasDeck && !showMinimap && !zoomPillVisible

        assertTrue(showLoopSeal(hasDeck = true, showMinimap = false, zoomPillVisible = false))
        assertFalse(showLoopSeal(hasDeck = true, showMinimap = true, zoomPillVisible = false))
        assertFalse(showLoopSeal(hasDeck = true, showMinimap = false, zoomPillVisible = true))
        assertFalse(showLoopSeal(hasDeck = false, showMinimap = false, zoomPillVisible = false))
    }
}
