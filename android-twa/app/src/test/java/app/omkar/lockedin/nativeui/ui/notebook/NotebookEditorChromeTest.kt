package app.omkar.lockedin.nativeui.ui.notebook

import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ui.rooms.NotesShelfLevel
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardTool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class NotebookEditorChromeTest {

    @Test
    fun globalTopBarHiddenOnlyInCanvasOrImmersive() {
        assertTrue(
            NotebookEditorChromeLogic.shouldHideGlobalTopBar(
                isNotesTab = true,
                shelfLevel = NotesShelfLevel.CANVAS,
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
        assertFalse(
            NotebookEditorChromeLogic.shouldHideGlobalTopBar(
                isNotesTab = true,
                shelfLevel = NotesShelfLevel.NOTEBOOKS,
                isImmersive = false
            )
        )
        assertFalse(
            NotebookEditorChromeLogic.shouldHideGlobalTopBar(
                isNotesTab = false,
                shelfLevel = NotesShelfLevel.CANVAS,
                isImmersive = false
            )
        )
        assertTrue(
            NotebookEditorChromeLogic.shouldHideGlobalTopBar(
                isNotesTab = false,
                shelfLevel = NotesShelfLevel.FOLDERS,
                isImmersive = true
            )
        )
    }

    @Test
    fun dockFlyoutTogglesOnActiveToolTapAndClosesOnSwitch() {
        assertEquals(
            EditorFlyout.NONE,
            NotebookEditorChromeLogic.toggleDockToolFlyout(
                currentActive = WhiteboardTool.ERASER,
                tappedTool = EditorDockTool.PEN,
                currentFlyout = EditorFlyout.ERASER
            )
        )
        assertEquals(
            EditorFlyout.PEN,
            NotebookEditorChromeLogic.toggleDockToolFlyout(
                currentActive = WhiteboardTool.PEN,
                tappedTool = EditorDockTool.PEN,
                currentFlyout = EditorFlyout.NONE
            )
        )
        assertEquals(
            EditorFlyout.NONE,
            NotebookEditorChromeLogic.toggleDockToolFlyout(
                currentActive = WhiteboardTool.PEN,
                tappedTool = EditorDockTool.PEN,
                currentFlyout = EditorFlyout.PEN
            )
        )
        assertEquals(
            EditorFlyout.SHAPES,
            NotebookEditorChromeLogic.toggleDockToolFlyout(
                currentActive = WhiteboardTool.PEN,
                tappedTool = EditorDockTool.SHAPES,
                currentFlyout = EditorFlyout.PEN
            )
        )
        assertEquals(
            EditorFlyout.INSERT,
            NotebookEditorChromeLogic.toggleDockToolFlyout(
                currentActive = WhiteboardTool.PEN,
                tappedTool = EditorDockTool.INSERT,
                currentFlyout = EditorFlyout.SHAPES
            )
        )
        assertEquals(
            EditorFlyout.NONE,
            NotebookEditorChromeLogic.toggleDockToolFlyout(
                currentActive = WhiteboardTool.PEN,
                tappedTool = EditorDockTool.PAPER,
                currentFlyout = EditorFlyout.SHAPES
            )
        )
    }

    @Test
    fun formulaStripSummaryCollapsesExtraItems() {
        assertEquals(
            "τ = Iα • L = Iω • +2",
            NotebookEditorChromeLogic.formatCollapsedFormulaSummary(
                "τ = Iα • L = Iω • KE_rot = ½Iω² • g = 9.8 m/s²"
            )
        )
        assertEquals(
            "pH = pKa • ΔG° = -RT ln K",
            NotebookEditorChromeLogic.formatCollapsedFormulaSummary("pH = pKa • ΔG° = -RT ln K")
        )
    }

    @Test
    fun conversionToastAndAlternatesWorkForDwellAndUnistroke() {
        assertFalse(NotebookEditorChromeLogic.shouldShowConversionToast(null))
        val toast = ConversionToastState(
            strokeId = "s1",
            label = "Converted to rectangle",
            detectedKind = "rectangle",
            alternates = NotebookEditorChromeLogic.shapeAlternatesFor("rectangle"),
            isSymbol = false
        )
        assertTrue(NotebookEditorChromeLogic.shouldShowConversionToast(toast))
        assertFalse(toast.alternates.contains("rectangle"))
        assertTrue(toast.alternates.contains("circle"))
        assertTrue(toast.alternates.contains("triangle"))
    }

    @Test
    fun selectionActionBarShowsForLassoOrSingleStroke() {
        assertFalse(NotebookEditorChromeLogic.shouldShowSelectionActionBar(0, null))
        assertFalse(NotebookEditorChromeLogic.shouldShowSelectionActionBar(0, ""))
        assertTrue(NotebookEditorChromeLogic.shouldShowSelectionActionBar(2, null))
        assertTrue(NotebookEditorChromeLogic.shouldShowSelectionActionBar(0, "stroke-123"))
    }

    @Test
    fun textBlockInkBadgeDetectsLinkedStrokeIds() {
        val unlinked = ExtraBlock.TextBlock(
            id = "b1",
            x = 0.1f,
            y = 0.1f,
            width = 0.3f,
            height = 0.1f,
            content = "Plain text",
            strokeIds = emptyList()
        )
        val linked = unlinked.copy(
            id = "b2",
            strokeIds = listOf(UUID.randomUUID())
        )
        assertFalse(NotebookEditorChromeLogic.hasLinkedInkStrokes(unlinked))
        assertTrue(NotebookEditorChromeLogic.hasLinkedInkStrokes(linked))
    }
}
