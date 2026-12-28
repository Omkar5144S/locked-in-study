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

    @Test
    fun overflowMenuSectionsMatchGroupedSpec() {
        assertEquals(
            listOf("Page", "Insert", "Study", "Tools", "File", "Notebook"),
            NotebookEditorChromeLogic.OVERFLOW_MENU_SECTIONS
        )
    }

    @Test
    fun summarizeTextExtractorCollectsOcrBlocksAndStrokes() {
        val page = app.omkar.lockedin.nativeui.ui.rooms.NotePage(
            recognizedText = "Newton's second law",
            extraBlocks = listOf(
                ExtraBlock.TextBlock(id = "t1", x = 0f, y = 0f, width = 0.2f, height = 0.1f, content = "F = m a"),
                ExtraBlock.FormulaBlock(id = "f1", x = 0f, y = 0.2f, width = 0.2f, height = 0.1f, latex = "p = mv")
            ),
            strokes = listOf(
                app.omkar.lockedin.nativeui.ui.rooms.SharedStroke(
                    id = "s1",
                    colorArgb = 0xFFFFFFFFL,
                    thickness = 2f,
                    points = emptyList(),
                    shape = "text",
                    text = "SI unit: N"
                )
            )
        )
        val extracted = NotebookEditorChromeLogic.extractNoteTextForSummary(page)
        assertTrue(extracted.contains("Newton's second law"))
        assertTrue(extracted.contains("F = m a"))
        assertTrue(extracted.contains("Formula: p = mv"))
        assertTrue(extracted.contains("SI unit: N"))
        val prompt = NotebookEditorChromeLogic.buildSummarizePrompt("Laws of Motion", extracted)
        assertTrue(prompt.contains("Summarize this note"))
        assertTrue(prompt.contains("Laws of Motion"))
        assertTrue(NotebookEditorChromeLogic.extractNoteTextForSummary(null).isEmpty())
    }

    @Test
    fun pageFrameComputesAspectFitAndClampsPan() {
        // A4 portrait inside a 400x800 stage with 12 margin
        val a4 = PageFrameLogic.computePageSize(400f, 800f, aspectRatio = 595f / 842f, margin = 12f)
        assertTrue(a4.width <= 376.1f)
        assertTrue(a4.height <= 776.1f)
        assertEquals(595f / 842f, a4.width / a4.height, 0.01f)

        // Infinite board fills full stage without margins
        val inf = PageFrameLogic.computePageSize(400f, 800f, aspectRatio = null, margin = 12f)
        assertEquals(400f, inf.width, 0.01f)
        assertEquals(800f, inf.height, 0.01f)

        // Pan clamp keeps at least 25% of page on screen
        val (cx, cy) = PageFrameLogic.clampPan(panX = 5000f, panY = -5000f, zoom = 1f, pageWidth = 400f, pageHeight = 600f)
        assertEquals(300f, cx, 0.01f)
        assertEquals(-450f, cy, 0.01f)
    }

    @Test
    fun canvasFormatSupportsA4A5LetterPortraitAndLandscape() {
        val formats = app.omkar.lockedin.nativeui.ui.rooms.NotebookCanvasFormat.entries
        assertTrue(formats.any { it.id == "a4_portrait" && it.aspectRatio!! < 1f })
        assertTrue(formats.any { it.id == "a4_landscape" && it.aspectRatio!! > 1f })
        assertTrue(formats.any { it.id == "a5_portrait" && it.aspectRatio!! < 1f })
        assertTrue(formats.any { it.id == "a5_landscape" && it.aspectRatio!! > 1f })
        assertTrue(formats.any { it.id == "letter_portrait" && it.aspectRatio!! < 1f })
        assertTrue(formats.any { it.id == "letter_landscape" && it.aspectRatio!! > 1f })
        assertEquals(
            app.omkar.lockedin.nativeui.ui.rooms.NotebookCanvasFormat.A4_PORTRAIT,
            app.omkar.lockedin.nativeui.ui.rooms.NotebookCanvasFormat.fromId("unknown")
        )
    }

    @Test
    fun noteSearchIndexScopesToSingleNotebookAndIncludesStrokeText() {
        app.omkar.lockedin.nativeui.ink.NoteSearchIndex.clear()
        val pageA = app.omkar.lockedin.nativeui.ui.rooms.NotePage(
            pageId = "pA1",
            extraBlocks = listOf(
                ExtraBlock.TextBlock(id = "t1", x = 0f, y = 0f, width = 0.2f, height = 0.1f, content = "Photosynthesis converts sunlight")
            )
        )
        val pageB = app.omkar.lockedin.nativeui.ui.rooms.NotePage(
            pageId = "pB1",
            strokes = listOf(
                app.omkar.lockedin.nativeui.ui.rooms.SharedStroke(
                    id = "sB1",
                    colorArgb = 0xFFFFFFFFL,
                    thickness = 2f,
                    points = emptyList(),
                    shape = "text",
                    text = "Photosynthesis happens in chloroplasts"
                )
            )
        )
        app.omkar.lockedin.nativeui.ink.NoteSearchIndex.indexPage("deckA", "Biology A", 0, pageA)
        app.omkar.lockedin.nativeui.ink.NoteSearchIndex.indexPage("deckB", "Biology B", 0, pageB)

        val scoped = app.omkar.lockedin.nativeui.ink.NoteSearchIndex.searchInDeck("deckA", "photosynthesis")
        assertEquals(1, scoped.size)
        assertEquals("deckA", scoped[0].deckId)

        val all = app.omkar.lockedin.nativeui.ink.NoteSearchIndex.search("chloroplasts")
        assertEquals(1, all.size)
        assertEquals("deckB", all[0].deckId)
        app.omkar.lockedin.nativeui.ink.NoteSearchIndex.clear()
    }

    @Test
    fun extractNoteTextFeedsOfflineStudyEngineEndToEnd() {
        val page = app.omkar.lockedin.nativeui.ui.rooms.NotePage(
            recognizedText = "Photosynthesis is the process by which green plants convert sunlight into chemical energy inside chloroplasts.",
            extraBlocks = listOf(
                ExtraBlock.TextBlock(
                    id = "tb1", x = 0f, y = 0f, width = 0.5f, height = 0.2f,
                    content = "Chlorophyll is the green pigment that absorbs blue and red wavelengths of light during reactions."
                )
            )
        )
        val text = NotebookEditorChromeLogic.extractNoteTextForSummary(page)
        val summary = app.omkar.lockedin.nativeui.study.OfflineStudyEngine.localSummary(text)
        assertTrue(summary.contains("## Big picture"))
        val cards = app.omkar.lockedin.nativeui.study.OfflineStudyEngine.localCards(text, 5)
        assertTrue(cards.isNotEmpty())
        val answer = app.omkar.lockedin.nativeui.study.OfflineStudyEngine.localAsk("What is photosynthesis?", text)
        assertTrue(answer.contains("Photosynthesis"))
    }

    @Test
    fun rotationRoundtripPreservesPageRelativePanZoomAndBlockAlignment() {
        val portraitStageW = 360f
        val portraitStageH = 640f
        val landscapeStageW = 800f
        val landscapeStageH = 300f
        val a4Aspect = 595f / 842f

        val portraitPage = PageFrameLogic.computePageSize(portraitStageW, portraitStageH, a4Aspect, 12f)
        val landscapePage = PageFrameLogic.computePageSize(landscapeStageW, landscapeStageH, a4Aspect, 12f)
        assertTrue(portraitPage.width > landscapePage.width)
        assertTrue(portraitPage.height > landscapePage.height)
        assertEquals(a4Aspect, portraitPage.width / portraitPage.height, 0.01f)
        assertEquals(a4Aspect, landscapePage.width / landscapePage.height, 0.01f)

        val zoom = 2.0f
        var panX = 120f
        var panY = -180f
        var curW = portraitPage.width
        var curH = portraitPage.height
        val initFracX = panX / curW
        val initFracY = panY / curH

        // Rapid x3 rotation cycle: portrait -> landscape -> portrait x3
        repeat(3) {
            val (lPanX, lPanY) = PageFrameLogic.remapPanForResize(
                panX = panX, panY = panY, zoom = zoom,
                oldWidth = curW, oldHeight = curH,
                newWidth = landscapePage.width, newHeight = landscapePage.height,
                clampBounded = true
            )
            assertFalse(lPanX.isNaN() || lPanY.isNaN())
            panX = lPanX
            panY = lPanY
            curW = landscapePage.width
            curH = landscapePage.height

            val (pPanX, pPanY) = PageFrameLogic.remapPanForResize(
                panX = panX, panY = panY, zoom = zoom,
                oldWidth = curW, oldHeight = curH,
                newWidth = portraitPage.width, newHeight = portraitPage.height,
                clampBounded = true
            )
            assertFalse(pPanX.isNaN() || pPanY.isNaN())
            panX = pPanX
            panY = pPanY
            curW = portraitPage.width
            curH = portraitPage.height
        }

        assertEquals(initFracX, panX / curW, 0.005f)
        assertEquals(initFracY, panY / curH, 0.005f)

        // ExtraBlock normalized coordinates map to exact same relative center after resize + remap
        val blockX = 0.2f
        val blockY = 0.3f
        val blockW = 0.4f
        val blockH = 0.15f
        val pRect = app.omkar.lockedin.nativeui.ink.computeBlockScreenRect(
            blockX, blockY, blockW, blockH, portraitPage.width, portraitPage.height, zoom, panX, panY
        )
        val (lPanX, lPanY) = PageFrameLogic.remapPanForResize(
            panX, panY, zoom, portraitPage.width, portraitPage.height, landscapePage.width, landscapePage.height, true
        )
        val lRect = app.omkar.lockedin.nativeui.ink.computeBlockScreenRect(
            blockX, blockY, blockW, blockH, landscapePage.width, landscapePage.height, zoom, lPanX, lPanY
        )
        assertEquals(pRect.xPx / portraitPage.width, lRect.xPx / landscapePage.width, 0.005f)
        assertEquals(pRect.yPx / portraitPage.height, lRect.yPx / landscapePage.height, 0.005f)
        assertEquals(pRect.widthPx / portraitPage.width, lRect.widthPx / landscapePage.width, 0.005f)
        assertEquals(pRect.heightPx / portraitPage.height, lRect.heightPx / landscapePage.height, 0.005f)
    }

    @Test
    fun remapPanClampsOutOfBoundsPortraitPanOnLandscapeRotation() {
        val (clampedX, clampedY) = PageFrameLogic.remapPanForResize(
            panX = 2000f,
            panY = -2000f,
            zoom = 1f,
            oldWidth = 400f,
            oldHeight = 800f,
            newWidth = 180f,
            newHeight = 250f,
            clampBounded = true
        )
        assertEquals(135f, clampedX, 0.01f)
        assertEquals(-187.5f, clampedY, 0.01f)
    }

    @Test
    fun landscapeRailMatchesPortraitFiveToolInventory() {
        assertEquals(
            listOf(
                EditorDockTool.PEN,
                EditorDockTool.HIGHLIGHTER,
                EditorDockTool.ERASER,
                EditorDockTool.LASSO,
                EditorDockTool.INSERT
            ),
            NotebookEditorChromeLogic.LANDSCAPE_RAIL_TOOLS
        )
        assertEquals(5, NotebookEditorChromeLogic.LANDSCAPE_RAIL_TOOLS.size)
    }
}
