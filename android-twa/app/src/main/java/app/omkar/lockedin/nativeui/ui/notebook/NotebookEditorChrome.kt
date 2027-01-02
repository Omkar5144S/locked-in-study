package app.omkar.lockedin.nativeui.ui.notebook

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.ZoomIn
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import app.omkar.lockedin.nativeui.haptics.Haptics
import app.omkar.lockedin.nativeui.haptics.rememberLockedInHaptics
import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.motion.Motion
import app.omkar.lockedin.nativeui.ui.rooms.EraserMode
import app.omkar.lockedin.nativeui.ui.rooms.NotesShelfLevel
import app.omkar.lockedin.nativeui.ui.rooms.PenStyle
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardGridMode
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardTool
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.matteL1
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

enum class EditorDockTool {
    PEN, HIGHLIGHTER, ERASER, LASSO, SHAPES, PAPER, INSERT
}

enum class EditorFlyout {
    NONE, PEN, HIGHLIGHTER, ERASER, SHAPES, INSERT
}

data class ConversionToastState(
    val strokeId: String,
    val label: String,
    val detectedKind: String,
    val alternates: List<String>,
    val isSymbol: Boolean = false
)

object NotebookEditorChromeLogic {
    private val shapeTools = setOf(
        WhiteboardTool.LINE,
        WhiteboardTool.DASHED_LINE,
        WhiteboardTool.ARROW,
        WhiteboardTool.RECTANGLE,
        WhiteboardTool.CIRCLE,
        WhiteboardTool.TRIANGLE,
        WhiteboardTool.ELLIPSE,
        WhiteboardTool.CLOZE,
        WhiteboardTool.TAPE,
        WhiteboardTool.LASER
    )

    private val geometricAlternates = listOf(
        "rectangle", "circle", "ellipse", "triangle", "line", "arrow", "dashed_line"
    )

    fun shouldHideGlobalTopBar(
        isNotesTab: Boolean,
        shelfLevel: NotesShelfLevel,
        isImmersive: Boolean
    ): Boolean = isImmersive || (isNotesTab && shelfLevel == NotesShelfLevel.CANVAS)

    fun isShapeTool(tool: WhiteboardTool): Boolean = tool in shapeTools

    fun toggleDockToolFlyout(
        currentActive: WhiteboardTool,
        tappedTool: EditorDockTool,
        currentFlyout: EditorFlyout
    ): EditorFlyout = when (tappedTool) {
        EditorDockTool.PEN ->
            if (currentActive == WhiteboardTool.PEN) {
                if (currentFlyout == EditorFlyout.PEN) EditorFlyout.NONE else EditorFlyout.PEN
            } else EditorFlyout.NONE
        EditorDockTool.HIGHLIGHTER ->
            if (currentActive == WhiteboardTool.HIGHLIGHTER) {
                if (currentFlyout == EditorFlyout.HIGHLIGHTER) EditorFlyout.NONE else EditorFlyout.HIGHLIGHTER
            } else EditorFlyout.NONE
        EditorDockTool.ERASER ->
            if (currentActive == WhiteboardTool.ERASER) {
                if (currentFlyout == EditorFlyout.ERASER) EditorFlyout.NONE else EditorFlyout.ERASER
            } else EditorFlyout.NONE
        EditorDockTool.SHAPES ->
            if (currentFlyout == EditorFlyout.SHAPES) EditorFlyout.NONE else EditorFlyout.SHAPES
        EditorDockTool.INSERT ->
            if (currentFlyout == EditorFlyout.INSERT) EditorFlyout.NONE else EditorFlyout.INSERT
        EditorDockTool.LASSO, EditorDockTool.PAPER -> EditorFlyout.NONE
    }

    fun shapeAlternatesFor(shapeKey: String): List<String> {
        val normalized = shapeKey.trim().lowercase()
        return geometricAlternates.filterNot { it == normalized }
    }

    fun formatCollapsedFormulaSummary(raw: String): String {
        val parts = raw.split("•")
            .map { it.trim() }
            .filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> raw.trim()
            parts.size <= 2 -> parts.joinToString(" • ")
            else -> "${parts[0]} • ${parts[1]} • +${parts.size - 2}"
        }
    }

    fun hasLinkedInkStrokes(block: ExtraBlock): Boolean = block.strokeIds.isNotEmpty()

    fun shouldShowSelectionActionBar(
        lassoSelectedCount: Int,
        selectedStrokeId: String?
    ): Boolean = lassoSelectedCount > 0 || !selectedStrokeId.isNullOrBlank()

    fun shouldShowConversionToast(toast: ConversionToastState?): Boolean = toast != null

    /** v3.5.12 G1 — Exact 5-tool inventory shared by the unified landscape left rail. */
    val LANDSCAPE_RAIL_TOOLS: List<EditorDockTool> = listOf(
        EditorDockTool.PEN,
        EditorDockTool.HIGHLIGHTER,
        EditorDockTool.ERASER,
        EditorDockTool.LASSO,
        EditorDockTool.INSERT
    )

    /** v3.5.5 G2 — Ordered overflow menu sections (compact, grouped with headers + icons). */
    val OVERFLOW_MENU_SECTIONS: List<String> = listOf(
        "Page", "Insert", "Study", "Tools", "File", "Notebook"
    )

    /**
     * v3.5.5 G2 — Extracts all available plain text from the active notebook page for summarization
     * (OCR recognizedText + TextBlock/FormulaBlock contents + text/cloze/mindmap strokes).
     */
    fun extractNoteTextForSummary(page: NotePage?): String {
        if (page == null) return ""
        val parts = ArrayList<String>()
        page.recognizedText.trim().takeIf { it.isNotBlank() }?.let(parts::add)
        for (block in page.extraBlocks) {
            when (block) {
                is ExtraBlock.TextBlock -> block.content.trim().takeIf { it.isNotBlank() }?.let(parts::add)
                is ExtraBlock.FormulaBlock -> block.latex.trim().takeIf { it.isNotBlank() }?.let { parts.add("Formula: $it") }
                is ExtraBlock.ImageBlock,
                is ExtraBlock.RetroBlock,
                is ExtraBlock.CheckpointBlock,
                is ExtraBlock.ErrorTagBlock,
                is ExtraBlock.PyqBlock -> Unit
            }
        }
        for (stroke in page.strokes) {
            if (stroke.shape in setOf("text", "cloze", "mindmap_hub", "mindmap_branch") && stroke.text.isNotBlank()) {
                parts.add(stroke.text.trim())
            }
        }
        return parts.distinct().joinToString("\n")
    }

    /** v3.5.5 G2 — Builds the Sensei summarization prompt with current note text. */
    fun buildSummarizePrompt(noteTitle: String, noteText: String): String {
        val safeTitle = noteTitle.trim().ifBlank { "Untitled Note" }
        return "Summarize this note into concise exam-ready bullet points.\n\nNote: $safeTitle\n\n$noteText"
    }
}

/**
 * v3.5.5 G3 — Pure-Kotlin page sheet sizing and pan-clamping math for bounded notebook pages.
 */
object PageFrameLogic {
    data class PageSize(val width: Float, val height: Float)

    /**
     * Computes the largest page size fitting inside `stageWidth x stageHeight` with `margin` on each side
     * while preserving [aspectRatio] (`width / height`). Returns the full stage size when `aspectRatio` is null.
     */
    fun computePageSize(
        stageWidth: Float,
        stageHeight: Float,
        aspectRatio: Float?,
        margin: Float
    ): PageSize {
        if (stageWidth <= 1f || stageHeight <= 1f) return PageSize(0f, 0f)
        if (aspectRatio == null || aspectRatio <= 0f) return PageSize(stageWidth, stageHeight)
        val availW = (stageWidth - margin * 2f).coerceAtLeast(1f)
        val availH = (stageHeight - margin * 2f).coerceAtLeast(1f)
        val wFromH = availH * aspectRatio
        return if (wFromH <= availW) {
            PageSize(wFromH, availH)
        } else {
            PageSize(availW, (availW / aspectRatio).coerceAtLeast(1f))
        }
    }

    /**
     * Computes fit-width page dimensions for landscape immersive full-bleed mode.
     * Fills the full stage width (no horizontal margins) and computes proportional height
     * from [aspectRatio]. Returns the full stage size when [aspectRatio] is null or invalid.
     */
    fun computeFitWidthPageSize(
        stageWidth: Float,
        stageHeight: Float,
        aspectRatio: Float?
    ): PageSize {
        if (stageWidth <= 1f || stageHeight <= 1f) return PageSize(0f, 0f)
        if (aspectRatio == null || aspectRatio <= 0f) return PageSize(stageWidth, stageHeight)
        return PageSize(stageWidth, (stageWidth / aspectRatio).coerceAtLeast(1f))
    }

    /**
     * Page boundary/frame is hidden on infinite boards and in landscape immersive full-bleed
     * mode at or above fit-width zoom (`>= 0.995f`). Pinching in below fit-width reveals the
     * bounded page sheet and margins again.
     */
    fun shouldShowPageBoundary(
        isInfiniteBoard: Boolean,
        isLandscapeImmersive: Boolean,
        zoomScale: Float
    ): Boolean = when {
        isInfiniteBoard -> false
        isLandscapeImmersive -> zoomScale < 0.995f
        else -> true
    }

    /**
     * Label shown in [ZoomIndicatorPill]. Defaults to "Fit Width" in landscape immersive
     * and "Fit Page" otherwise when near 100% zoom.
     */
    fun zoomLabel(
        zoomScale: Float,
        isLandscapeImmersive: Boolean
    ): String = if (kotlin.math.abs(zoomScale - 1f) < 0.01f) {
        if (isLandscapeImmersive) "Fit Width" else "Fit Page"
    } else {
        "${(zoomScale * 100f).roundToInt()}%"
    }

    fun clampPanBounds(
        zoom: Float,
        pageWidth: Float,
        pageHeight: Float,
        keepVisibleFraction: Float = 0.25f
    ): Pair<Float, Float> {
        if (pageWidth <= 1f || pageHeight <= 1f) return 0f to 0f
        val z = zoom.coerceAtLeast(0.25f)
        val maxPanX = (pageWidth * 0.5f * z) + pageWidth * (0.5f - keepVisibleFraction).coerceAtLeast(0f)
        val maxPanY = (pageHeight * 0.5f * z) + pageHeight * (0.5f - keepVisibleFraction).coerceAtLeast(0f)
        return maxPanX to maxPanY
    }

    /**
     * Clamps pan offsets so the page cannot be dragged completely off-screen.
     * Always keeps at least 25% of the viewport or `marginPx` visible inside the stage.
     */
    fun clampPan(
        panX: Float,
        panY: Float,
        zoom: Float,
        pageWidth: Float,
        pageHeight: Float,
        keepVisibleFraction: Float = 0.25f
    ): Pair<Float, Float> {
        val (maxPanX, maxPanY) = clampPanBounds(zoom, pageWidth, pageHeight, keepVisibleFraction)
        return panX.coerceIn(-maxPanX, maxPanX) to panY.coerceIn(-maxPanY, maxPanY)
    }

    /**
     * Applies smooth asymptotic rubber-band resistance when [value] extends past [min]..[max].
     * Returns [value] unchanged while inside bounds.
     */
    fun applyRubberBand(
        value: Float,
        min: Float,
        max: Float,
        maxOverscrollPx: Float = 96f,
        resist: Float = 0.35f
    ): Float {
        if (value in min..max) return value
        val safeMax = maxOverscrollPx.coerceAtLeast(1f)
        val excess = if (value > max) value - max else min - value
        val damped = safeMax * (1f - kotlin.math.exp(-(excess * resist) / safeMax))
        return if (value > max) max + damped else min - damped
    }

    /** Applies rubber-band resistance to pan offsets outside [clampPanBounds]. */
    fun applyRubberBandPan(
        panX: Float,
        panY: Float,
        zoom: Float,
        pageWidth: Float,
        pageHeight: Float,
        keepVisibleFraction: Float = 0.25f,
        maxOverscrollPx: Float = 96f
    ): Pair<Float, Float> {
        val (maxPanX, maxPanY) = clampPanBounds(zoom, pageWidth, pageHeight, keepVisibleFraction)
        return applyRubberBand(panX, -maxPanX, maxPanX, maxOverscrollPx) to
            applyRubberBand(panY, -maxPanY, maxPanY, maxOverscrollPx)
    }

    /**
     * Computes new pan offset so the world point under ([prevCentroidX], [prevCentroidY])
     * stays pinned under ([curCentroidX], [curCentroidY]) when scaling from [curZoom] to [nextZoom].
     */
    fun computePinchTransform(
        prevCentroidX: Float,
        prevCentroidY: Float,
        curCentroidX: Float,
        curCentroidY: Float,
        curZoom: Float,
        nextZoom: Float,
        panX: Float,
        panY: Float,
        pageWidth: Float,
        pageHeight: Float
    ): Pair<Float, Float> {
        val actualRatio = nextZoom / curZoom.coerceAtLeast(0.01f)
        val pivotX = pageWidth * 0.5f
        val pivotY = pageHeight * 0.5f
        val rawPanX = curCentroidX - pivotX - actualRatio * (prevCentroidX - pivotX - panX)
        val rawPanY = curCentroidY - pivotY - actualRatio * (prevCentroidY - pivotY - panY)
        return rawPanX to rawPanY
    }

    /** Double-tap toggle between fit-page ([fitZoom]) and zoomed-in ([targetZoom]). */
    fun computeDoubleTapZoom(
        currentZoom: Float,
        fitZoom: Float = 1.0f,
        targetZoom: Float = 2.0f
    ): Float = if (currentZoom > 1.25f) fitZoom else targetZoom

    /**
     * Computes target (zoom, panX, panY) for a double-tap at ([tapX], [tapY]).
     * Zooming in pins the tapped point under the finger via [computePinchTransform];
     * zooming back out resets to fit-page with pan (0, 0).
     */
    fun computeDoubleTapTransform(
        tapX: Float,
        tapY: Float,
        currentZoom: Float,
        panX: Float,
        panY: Float,
        pageWidth: Float,
        pageHeight: Float,
        clampBounded: Boolean = true,
        fitZoom: Float = 1.0f,
        targetZoom: Float = 2.0f
    ): Triple<Float, Float, Float> {
        val nextZoom = computeDoubleTapZoom(currentZoom, fitZoom, targetZoom)
        if (nextZoom <= fitZoom + 0.01f) {
            return Triple(nextZoom, 0f, 0f)
        }
        val (rawPanX, rawPanY) = computePinchTransform(
            prevCentroidX = tapX,
            prevCentroidY = tapY,
            curCentroidX = tapX,
            curCentroidY = tapY,
            curZoom = currentZoom,
            nextZoom = nextZoom,
            panX = panX,
            panY = panY,
            pageWidth = pageWidth,
            pageHeight = pageHeight
        )
        val (finalX, finalY) = if (clampBounded) {
            clampPan(rawPanX, rawPanY, nextZoom, pageWidth, pageHeight)
        } else {
            rawPanX to rawPanY
        }
        return Triple(nextZoom, finalX, finalY)
    }

    /**
     * Remaps pixel pan offsets when the page viewport resizes (e.g. portrait <-> landscape)
     * so the viewport center stays anchored to the same normalized page coordinate.
     * Zoom scale is preserved unchanged; bounded pages are clamped via [clampPan].
     */
    fun remapPanForResize(
        panX: Float,
        panY: Float,
        zoom: Float,
        oldWidth: Float,
        oldHeight: Float,
        newWidth: Float,
        newHeight: Float,
        clampBounded: Boolean = true,
        keepVisibleFraction: Float = 0.25f
    ): Pair<Float, Float> {
        if (oldWidth <= 1f || oldHeight <= 1f || newWidth <= 1f || newHeight <= 1f) {
            return if (clampBounded) clampPan(panX, panY, zoom, newWidth, newHeight, keepVisibleFraction) else panX to panY
        }
        val scaledX = panX * (newWidth / oldWidth)
        val scaledY = panY * (newHeight / oldHeight)
        return if (clampBounded) {
            clampPan(scaledX, scaledY, zoom, newWidth, newHeight, keepVisibleFraction)
        } else {
            scaledX to scaledY
        }
    }
}

/**
 * v3.5.16 G2 — Pure JVM-testable state machine for auto-entering and exiting
 * Notebook immersive fullscreen across orientation and multi-window transitions.
 *
 * - Skips auto-enter when [isInMultiWindowMode] is true (split-screen).
 * - Tracks manual dismissal per landscape session so recompositions do not re-enter.
 * - Resets dismissal on landscape -> portrait transitions.
 * - Never auto-exits while a stroke is actively being drawn ([isMidStroke]).
 * - Never exits manual portrait immersive fullscreen.
 */
object AutoImmersivePolicy {
    const val KEY_DISMISSED_IN_LANDSCAPE = "notebook_immersive_dismissed_in_landscape"

    data class Decision(
        val nextImmersive: Boolean,
        val nextAutoImmersiveActive: Boolean,
        val nextDismissedInLandscape: Boolean
    )

    fun evaluate(
        isLandscape: Boolean,
        wasLandscape: Boolean,
        isInMultiWindowMode: Boolean,
        isNotebookCanvasActive: Boolean,
        hasModalOpen: Boolean,
        isMidStroke: Boolean,
        isCurrentlyImmersive: Boolean,
        autoImmersiveActive: Boolean,
        dismissedInLandscape: Boolean
    ): Decision {
        val enteringLandscape = isLandscape && !wasLandscape
        val exitingLandscape = !isLandscape && wasLandscape

        if (!isLandscape) {
            val shouldExitAuto = autoImmersiveActive && isCurrentlyImmersive && !isMidStroke
            val nextImmersive = if (shouldExitAuto) false else isCurrentlyImmersive
            val nextAuto = if (exitingLandscape && !isMidStroke) false else if (shouldExitAuto) false else autoImmersiveActive
            return Decision(
                nextImmersive = nextImmersive,
                nextAutoImmersiveActive = nextAuto,
                nextDismissedInLandscape = false
            )
        }

        val effectiveDismissed = if (enteringLandscape) false else dismissedInLandscape

        if (isInMultiWindowMode || !isNotebookCanvasActive || hasModalOpen || effectiveDismissed) {
            return Decision(
                nextImmersive = isCurrentlyImmersive,
                nextAutoImmersiveActive = autoImmersiveActive,
                nextDismissedInLandscape = effectiveDismissed
            )
        }

        val alreadyImmersive = isCurrentlyImmersive
        return Decision(
            nextImmersive = true,
            nextAutoImmersiveActive = if (alreadyImmersive) autoImmersiveActive else true,
            nextDismissedInLandscape = false
        )
    }

    fun onManualDismiss(isLandscape: Boolean): Boolean = isLandscape
}

@Composable
private fun OverflowSectionHeader(title: String) {
    val palette = LocalLockedInPalette.current
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = palette.textSecondary.copy(alpha = 0.78f),
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
    )
}

@Composable
private fun OverflowActionItem(
    label: String,
    icon: ImageVector,
    tint: Color? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    val resolvedTint = tint ?: palette.textPrimary
    DropdownMenuItem(
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) resolvedTint else TextMuted,
                modifier = Modifier.size(18.dp)
            )
        },
        text = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = if (enabled) resolvedTint else TextMuted,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        },
        enabled = enabled,
        onClick = onClick,
        modifier = Modifier.heightIn(min = 44.dp)
    )
}

/**
 * G1.2 — Single compact ~48dp editor top bar replacing global topbar + stacked page nav card + power bar.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun CompactEditorTopBar(
    title: String,
    pageNum: Int,
    pageCount: Int,
    isInfiniteBoard: Boolean,
    zoomScale: Float,
    canUndo: Boolean,
    canRedo: Boolean,
    syncStatusLabel: String,
    palmGuardEnabled: Boolean,
    gridModeLabel: String,
    showTabStrip: Boolean,
    showResetZoom: Boolean,
    isExportingPdf: Boolean,
    applyStatusBarsPadding: Boolean,
    onBack: () -> Unit,
    onRenameClick: () -> Unit,
    onToggleTabs: () -> Unit,
    onOpenPageGrid: () -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onAddPage: () -> Unit,
    onResetZoom: () -> Unit,
    onFitPage: () -> Unit = onResetZoom,
    onUndo: () -> Unit,
    onUndoToLastSave: () -> Unit,
    onRedo: () -> Unit,
    onPresent: () -> Unit,
    onVersionHistory: () -> Unit,
    onAudio: () -> Unit,
    onScan: () -> Unit,
    onMergeCloud: () -> Unit,
    onTogglePalmGuard: () -> Unit,
    onToggleRoughSheet: () -> Unit,
    onEnterFullscreen: () -> Unit,
    onOpenSettings: () -> Unit,
    onSearchNotes: () -> Unit,
    onImportPdf: () -> Unit,
    onExportPdf: () -> Unit,
    onSharePdf: () -> Unit,
    onAddToSheet: () -> Unit,
    onAddToSensei: () -> Unit,
    onSummarizeNote: () -> Unit = {},
    onInsertFormula: () -> Unit = {},
    onInsertDiagram: () -> Unit = {},
    onOcrExtract: () -> Unit,
    onPlotFunction: () -> Unit,
    onMindMap: () -> Unit,
    onToggleRecallView: () -> Unit,
    recallViewEnabled: Boolean,
    onFlashcards: () -> Unit,
    onAddTextBox: () -> Unit,
    onAttachPhoto: () -> Unit,
    onInsertImageOrOcr: () -> Unit = onAttachPhoto,
    savePulseCount: Int = 0,
    onSnapShape: () -> Unit,
    onInkToText: () -> Unit,
    onOpenPaperGrid: () -> Unit,
    onClearPage: () -> Unit,
    chromeEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    var titleMenuExpanded by remember { mutableStateOf(false) }
    var overflowExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(chromeEnabled) {
        if (!chromeEnabled) {
            titleMenuExpanded = false
            overflowExpanded = false
        }
    }
    var savePulseActive by remember { mutableStateOf(false) }
    LaunchedEffect(savePulseCount) {
        if (savePulseCount > 0 && !reducedMotion) {
            savePulseActive = true
            delay(260L)
            savePulseActive = false
        }
    }
    val saveDotScale by animateFloatAsState(
        targetValue = if (savePulseActive) 1.38f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "save_pulse_scale"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (applyStatusBarsPadding) Modifier.statusBarsPadding() else Modifier)
            .clipToBounds()
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
            .height(48.dp)
            .padding(horizontal = Dimens.space1),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        IconButton(onClick = onBack, enabled = chromeEnabled, modifier = Modifier.size(34.dp)) {
            Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back to Shelf",
                tint = palette.primaryBright,
                modifier = Modifier.size(18.dp)
            )
        }

        // Title ▾ (rename / page info / switch notebook tabs)
        Box(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusXs))
                    .semantics {
                        role = Role.Button
                        stateDescription = if (titleMenuExpanded) "Expanded" else "Collapsed"
                    }
                    .clickable(enabled = chromeEnabled, role = Role.Button, onClickLabel = "Open notebook menu") { titleMenuExpanded = true }
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title.ifBlank { "Notebook" },
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .graphicsLayer {
                            scaleX = saveDotScale
                            scaleY = saveDotScale
                        }
                        .clip(CircleShape)
                        .background(if (savePulseActive) EmeraldFocus else EmeraldFocus.copy(alpha = 0.55f))
                )
                Icon(
                    Icons.Rounded.ExpandMore,
                    contentDescription = "Notebook actions",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            DropdownMenu(
                expanded = titleMenuExpanded,
                onDismissRequest = { titleMenuExpanded = false },
                properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
            ) {
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(title.ifBlank { "Notebook" }, fontWeight = FontWeight.Bold)
                            Text(
                                if (isInfiniteBoard) "∞ Infinite Board • ${(zoomScale * 100).roundToInt()}% • $syncStatusLabel"
                                else "Page $pageNum of $pageCount • $syncStatusLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    },
                    onClick = {
                        titleMenuExpanded = false
                        onMergeCloud()
                    }
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Rename notebook") },
                    onClick = {
                        titleMenuExpanded = false
                        onRenameClick()
                    }
                )
                DropdownMenuItem(
                    text = { Text(if (showTabStrip) "Hide notebook tabs" else "Switch notebook / Tabs") },
                    onClick = {
                        titleMenuExpanded = false
                        onToggleTabs()
                    }
                )
                if (!isInfiniteBoard) {
                    DropdownMenuItem(
                        text = { Text("Page overview ($pageNum/$pageCount)") },
                        onClick = {
                            titleMenuExpanded = false
                            onOpenPageGrid()
                        }
                    )
                }
            }
        }

        // Compact page stepper: < 1/1 >
        if (isInfiniteBoard) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(EmeraldFocus.copy(alpha = 0.16f))
                    .clickable(enabled = chromeEnabled && showResetZoom, onClick = onResetZoom)
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "∞ ${(zoomScale * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = EmeraldFocus,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(SlateElevated)
                    .border(1.dp, palette.border, RoundedCornerShape(50))
                    .padding(horizontal = 2.dp, vertical = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .clickable(enabled = chromeEnabled && pageNum > 1) {
                            Haptics.select(view)
                            onPrevPage()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.ChevronLeft,
                        contentDescription = "Previous page",
                        tint = if (pageNum > 1) palette.textPrimary else TextMuted,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = "$pageNum/$pageCount",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .semantics {
                            role = Role.Button
                            contentDescription = "Open page grid"
                        }
                        .clickable(enabled = chromeEnabled, role = Role.Button, onClickLabel = "Open page grid") { onOpenPageGrid() }
                        .padding(horizontal = 4.dp)
                )
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .clickable(enabled = chromeEnabled && pageNum < pageCount) {
                            Haptics.select(view)
                            onNextPage()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = "Next page",
                        tint = if (pageNum < pageCount) palette.textPrimary else TextMuted,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        // Undo / Redo
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .combinedClickable(
                    enabled = chromeEnabled && canUndo,
                    onClick = {
                        Haptics.select(view)
                        onUndo()
                    },
                    onLongClick = {
                        Haptics.confirm(view)
                        onUndoToLastSave()
                    }
                )
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.Undo,
                contentDescription = "Undo",
                tint = if (canUndo) TextPrimary else TextMuted,
                modifier = Modifier.size(17.dp)
            )
        }
        IconButton(
            onClick = {
                Haptics.select(view)
                onRedo()
            },
            enabled = chromeEnabled && canRedo,
            modifier = Modifier.size(30.dp)
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.Redo,
                contentDescription = "Redo",
                tint = if (canRedo) TextPrimary else TextMuted,
                modifier = Modifier.size(17.dp)
            )
        }

        // Overflow menu (⋮) — v3.5.5 G2 grouped sections with icons + headers
        Box {
            IconButton(
                onClick = {
                    Haptics.select(view)
                    overflowExpanded = true
                },
                enabled = chromeEnabled,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    Icons.Rounded.MoreVert,
                    contentDescription = "More editor options",
                    tint = TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(
                expanded = overflowExpanded,
                onDismissRequest = { overflowExpanded = false },
                containerColor = palette.surface,
                properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(min = 232.dp, max = 276.dp)
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    OverflowSectionHeader("Page")
                    OverflowActionItem("History", Icons.Rounded.History) {
                        overflowExpanded = false; onVersionHistory()
                    }
                    if (!isInfiniteBoard) {
                        OverflowActionItem("+ Page", Icons.Rounded.Add, tint = EmeraldFocus) {
                            overflowExpanded = false; onAddPage()
                        }
                        OverflowActionItem("Page List ($pageNum/$pageCount)", Icons.Rounded.GridOn) {
                            overflowExpanded = false; onOpenPageGrid()
                        }
                    }
                    OverflowActionItem("Clear Page", Icons.Rounded.DeleteOutline, tint = CrimsonAlert) {
                        overflowExpanded = false; onClearPage()
                    }
                    OverflowActionItem("Reset Zoom (100%)", Icons.Rounded.ZoomIn, enabled = showResetZoom) {
                        overflowExpanded = false; onResetZoom()
                    }
                    OverflowActionItem("Fit Page", Icons.Rounded.Fullscreen) {
                        overflowExpanded = false; onFitPage()
                    }
                    OverflowActionItem("Immersive Fullscreen", Icons.Rounded.Fullscreen, tint = palette.primaryBright) {
                        overflowExpanded = false; onEnterFullscreen()
                    }
                    OverflowActionItem("Present", Icons.Rounded.PlayArrow) {
                        overflowExpanded = false; onPresent()
                    }

                    HorizontalDivider(color = palette.border.copy(alpha = 0.55f), modifier = Modifier.padding(vertical = 4.dp))
                    OverflowSectionHeader("Insert")
                    OverflowActionItem("Σ Formula", Icons.Rounded.PushPin) {
                        overflowExpanded = false; onInsertFormula()
                    }
                    OverflowActionItem("Text block", Icons.Rounded.TextFields) {
                        overflowExpanded = false; onAddTextBox()
                    }
                    OverflowActionItem("Image / OCR", Icons.Rounded.PhotoLibrary) {
                        overflowExpanded = false; onInsertImageOrOcr()
                    }
                    OverflowActionItem("Audio clip", Icons.Rounded.Mic) {
                        overflowExpanded = false; onAudio()
                    }
                    OverflowActionItem("PDF page", Icons.Rounded.PictureAsPdf, tint = AmberStreak) {
                        overflowExpanded = false; onImportPdf()
                    }
                    OverflowActionItem("Scratchpad", Icons.Rounded.EditNote) {
                        overflowExpanded = false; onToggleRoughSheet()
                    }
                    OverflowActionItem("Diagram", Icons.Rounded.Brush) {
                        overflowExpanded = false; onInsertDiagram()
                    }
                    OverflowActionItem("Plot f(x)", Icons.Rounded.Tune) {
                        overflowExpanded = false; onPlotFunction()
                    }
                    OverflowActionItem("Mind Map", Icons.Rounded.Create) {
                        overflowExpanded = false; onMindMap()
                    }
                    OverflowActionItem("Attach Photo", Icons.Rounded.PhotoLibrary) {
                        overflowExpanded = false; onAttachPhoto()
                    }

                    HorizontalDivider(color = palette.border.copy(alpha = 0.55f), modifier = Modifier.padding(vertical = 4.dp))
                    OverflowSectionHeader("Study")
                    OverflowActionItem("Summarize note", Icons.Rounded.AutoAwesome, tint = palette.primaryBright) {
                        overflowExpanded = false; onSummarizeNote()
                    }
                    OverflowActionItem("Flashcards", Icons.Rounded.Star, tint = AmberStreak) {
                        overflowExpanded = false; onFlashcards()
                    }
                    OverflowActionItem(
                        if (recallViewEnabled) "✓ Active Recall" else "Active Recall",
                        Icons.Rounded.Visibility,
                        tint = if (recallViewEnabled) EmeraldFocus else palette.textPrimary
                    ) {
                        overflowExpanded = false; onToggleRecallView()
                    }
                    OverflowActionItem("Add to Sheet", Icons.Rounded.PushPin) {
                        overflowExpanded = false; onAddToSheet()
                    }
                    OverflowActionItem("Add to Sensei", Icons.Rounded.School, tint = palette.primaryBright) {
                        overflowExpanded = false; onAddToSensei()
                    }

                    HorizontalDivider(color = palette.border.copy(alpha = 0.55f), modifier = Modifier.padding(vertical = 4.dp))
                    OverflowSectionHeader("Tools")
                    OverflowActionItem("Snap Shape", Icons.Rounded.AutoFixHigh) {
                        overflowExpanded = false; onSnapShape()
                    }
                    OverflowActionItem("Ink → Text", Icons.Rounded.TextFields) {
                        overflowExpanded = false; onInkToText()
                    }
                    OverflowActionItem("OCR Extract", Icons.Rounded.Search) {
                        overflowExpanded = false; onOcrExtract()
                    }
                    OverflowActionItem("Scan Document", Icons.Rounded.PhotoLibrary) {
                        overflowExpanded = false; onScan()
                    }
                    OverflowActionItem("Search Notes", Icons.Rounded.Search) {
                        overflowExpanded = false; onSearchNotes()
                    }
                    OverflowActionItem(
                        if (palmGuardEnabled) "✓ Palm Guard ON" else "Palm Guard",
                        Icons.Rounded.Check,
                        tint = if (palmGuardEnabled) EmeraldFocus else palette.textPrimary
                    ) {
                        overflowExpanded = false; onTogglePalmGuard()
                    }
                    OverflowActionItem("Paper Grid ($gridModeLabel)", Icons.Rounded.GridOn) {
                        overflowExpanded = false; onOpenPaperGrid()
                    }

                    HorizontalDivider(color = palette.border.copy(alpha = 0.55f), modifier = Modifier.padding(vertical = 4.dp))
                    OverflowSectionHeader("File")
                    OverflowActionItem("Import PDF", Icons.Rounded.PictureAsPdf, tint = AmberStreak) {
                        overflowExpanded = false; onImportPdf()
                    }
                    OverflowActionItem(
                        if (isExportingPdf) "Exporting PDF…" else "Export PDF",
                        Icons.Rounded.Download,
                        tint = EmeraldFocus,
                        enabled = !isExportingPdf
                    ) {
                        overflowExpanded = false; onExportPdf()
                    }
                    OverflowActionItem(
                        "Share PDF",
                        Icons.Rounded.Share,
                        tint = EmeraldFocus,
                        enabled = !isExportingPdf
                    ) {
                        overflowExpanded = false; onSharePdf()
                    }

                    HorizontalDivider(color = palette.border.copy(alpha = 0.55f), modifier = Modifier.padding(vertical = 4.dp))
                    OverflowSectionHeader("Notebook")
                    OverflowActionItem("Notebook Settings", Icons.Rounded.Settings) {
                        overflowExpanded = false; onOpenSettings()
                    }
                    OverflowActionItem("Sync: $syncStatusLabel", Icons.Rounded.CloudSync) {
                        overflowExpanded = false; onMergeCloud()
                    }
                    if (!showTabStrip) {
                        OverflowActionItem("Show Notebook Tabs", Icons.Rounded.GridOn, tint = palette.primaryBright) {
                            overflowExpanded = false; onToggleTabs()
                        }
                    }
                }
            }
        }
    }
}

internal val BATCH4_DOCK_TOOL_LABELS: List<String> = listOf("Pen", "Hi", "Erase", "Lasso", "Insert")

internal val BATCH4_INSERT_ITEM_LABELS: List<String> = listOf(
    "△ Shapes ▾",
    "⊞ Paper / Grid",
    "∑ Formula",
    "Text block",
    "Image / OCR",
    "Audio clip",
    "PDF page",
    "Scratchpad",
    "Diagram",
    "Plot f(x)",
    "Mind Map"
)

/**
 * v3.5.12 G1 — Shared flyout body reused by both portrait [UnifiedEditorToolDock] and
 * landscape [UnifiedLandscapeToolRail] / [EditorToolFlyoutWing].
 */
@Composable
internal fun EditorToolFlyoutContent(
    activeTool: WhiteboardTool,
    penStyle: PenStyle,
    eraserMode: EraserMode,
    selectedColorArgb: Long,
    paletteColors: List<Long>,
    customSwatches: List<Long>,
    strokeThickness: Float,
    smartInkEnabled: Boolean,
    activeFlyout: EditorFlyout,
    onSetFlyout: (EditorFlyout) -> Unit,
    onSelectTool: (WhiteboardTool) -> Unit,
    onSelectColor: (Long) -> Unit,
    onOpenCustomColor: () -> Unit,
    onSelectPenStyle: (PenStyle) -> Unit,
    onSelectEraserMode: (EraserMode) -> Unit,
    onChangeThickness: (Float) -> Unit,
    onOpenSizeSlider: () -> Unit,
    onToggleSmartInk: (Boolean) -> Unit,
    onInsertFormula: () -> Unit,
    onInsertText: () -> Unit,
    onInsertImageOrOcr: () -> Unit,
    onInsertAudio: () -> Unit,
    onInsertPdf: () -> Unit,
    onInsertScratchpad: () -> Unit,
    onInsertDiagram: () -> Unit,
    onInsertPlot: () -> Unit,
    onInsertMindMap: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenPaperDialog: () -> Unit = {}
) {
    val palette = LocalLockedInPalette.current
    var penStyleDropdownOpen by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(Dimens.radiusSm),
        color = palette.surface.copy(alpha = 0.98f),
        border = BorderStroke(1.dp, palette.primaryBright.copy(alpha = 0.38f)),
        modifier = modifier
    ) {
        when (activeFlyout) {
            EditorFlyout.PEN -> {
                Column(
                    modifier = Modifier.padding(horizontal = Dimens.space2, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (paletteColors + customSwatches).distinct().forEach { argb ->
                            val selected = selectedColorArgb == argb
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        if (selected) 2.5.dp else 1.dp,
                                        if (selected) palette.primaryBright else Color.White.copy(alpha = 0.25f),
                                        CircleShape
                                    )
                                    .semantics {
                                        role = Role.Button
                                        contentDescription = "Pen color swatch"
                                        stateDescription = if (selected) "Selected" else "Not selected"
                                    }
                                    .clickable(role = Role.Button) { onSelectColor(argb) }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(SlateElevated)
                                .border(1.dp, palette.primaryBright.copy(alpha = 0.7f), CircleShape)
                                .semantics {
                                    role = Role.Button
                                    contentDescription = "Choose custom color"
                                }
                                .clickable(role = Role.Button, onClickLabel = "Custom color") { onOpenCustomColor() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Palette, contentDescription = "Custom color", tint = palette.primaryBright, modifier = Modifier.size(13.dp))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(SlateElevated)
                                    .border(1.dp, palette.border, RoundedCornerShape(50))
                                    .semantics {
                                        role = Role.Button
                                        stateDescription = if (penStyleDropdownOpen) "Expanded" else "Collapsed"
                                    }
                                    .clickable(role = Role.Button, onClickLabel = "Choose pen style") { penStyleDropdownOpen = true }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "${penStyle.label} ▾",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primaryBright,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            DropdownMenu(
                                expanded = penStyleDropdownOpen,
                                onDismissRequest = { penStyleDropdownOpen = false },
                                properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
                            ) {
                                PenStyle.entries.forEach { style ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (penStyle == style) "✓ ${style.label}" else style.label,
                                                fontWeight = if (penStyle == style) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            onSelectPenStyle(style)
                                            penStyleDropdownOpen = false
                                        }
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(SlateElevated)
                                .border(1.dp, palette.border, RoundedCornerShape(50))
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "−",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onChangeThickness((strokeThickness - 1f).coerceIn(1f, 24f)) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                            Text(
                                text = "${strokeThickness.roundToInt()}px",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = AmberStreak,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable(onClick = onOpenSizeSlider)
                                    .padding(horizontal = 4.dp)
                            )
                            Text(
                                text = "+",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onChangeThickness((strokeThickness + 1f).coerceIn(1f, 24f)) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Smart",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                            Switch(
                                checked = smartInkEnabled,
                                onCheckedChange = onToggleSmartInk
                            )
                        }
                    }
                }
            }
            EditorFlyout.HIGHLIGHTER -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = Dimens.space2, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (paletteColors + customSwatches).distinct().forEach { argb ->
                        val selected = selectedColorArgb == argb
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(argb).copy(alpha = 0.72f))
                                .border(if (selected) 2.5.dp else 1.dp, if (selected) palette.primaryBright else Color.White.copy(alpha = 0.25f), CircleShape)
                                .semantics {
                                    role = Role.Button
                                    contentDescription = "Highlighter color swatch"
                                    stateDescription = if (selected) "Selected" else "Not selected"
                                }
                                .clickable(role = Role.Button) { onSelectColor(argb) }
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "−",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(SlateElevated)
                            .clickable { onChangeThickness((strokeThickness - 2f).coerceIn(2f, 24f)) }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                    Text(
                        text = "${strokeThickness.roundToInt()}px",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberStreak,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "+",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(SlateElevated)
                            .clickable { onChangeThickness((strokeThickness + 2f).coerceIn(2f, 24f)) }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            EditorFlyout.ERASER -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.space2, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EraserMode.entries.forEach { mode ->
                        val selected = eraserMode == mode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) CrimsonAlert.copy(alpha = 0.22f) else SlateElevated)
                                .border(1.dp, if (selected) CrimsonAlert else SlateBorder, RoundedCornerShape(50))
                                .semantics {
                                    role = Role.Button
                                    stateDescription = if (selected) "Selected" else "Not selected"
                                }
                                .clickable(role = Role.Button) { onSelectEraserMode(mode) }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (mode == EraserMode.PARTIAL_PIXEL) "Partial" else "Whole",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) CrimsonAlert else TextPrimary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "−",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(SlateElevated)
                            .clickable { onChangeThickness((strokeThickness - 2f).coerceIn(2f, 24f)) }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                    Text(
                        text = "${strokeThickness.roundToInt()}px",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberStreak,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "+",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(SlateElevated)
                            .clickable { onChangeThickness((strokeThickness + 2f).coerceIn(2f, 24f)) }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            EditorFlyout.SHAPES -> {
                val shapes = listOf(
                    WhiteboardTool.LINE to "Line",
                    WhiteboardTool.DASHED_LINE to "Dashed",
                    WhiteboardTool.ARROW to "Arrow",
                    WhiteboardTool.RECTANGLE to "Rect",
                    WhiteboardTool.CIRCLE to "Circle",
                    WhiteboardTool.TRIANGLE to "Triangle",
                    WhiteboardTool.CLOZE to "Cloze",
                    WhiteboardTool.TAPE to "Tape",
                    WhiteboardTool.LASER to "Laser"
                )
                Column(
                    modifier = Modifier.padding(Dimens.space2),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    shapes.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowItems.forEach { (tool, label) ->
                                val selected = activeTool == tool
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(Dimens.radiusXs))
                                        .background(if (selected) palette.primaryDim else SlateElevated)
                                        .border(1.dp, if (selected) palette.primaryBright else SlateBorder, RoundedCornerShape(Dimens.radiusXs))
                                        .semantics {
                                            role = Role.Button
                                            stateDescription = if (selected) "Selected" else "Not selected"
                                        }
                                        .clickable(role = Role.Button) {
                                            onSelectTool(tool)
                                            onSetFlyout(EditorFlyout.NONE)
                                        }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (selected) "✓ $label" else label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) palette.primaryBright else TextPrimary,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
            EditorFlyout.INSERT -> {
                val inserts = listOf(
                    "△ Shapes ▾" to { onSetFlyout(EditorFlyout.SHAPES) },
                    "⊞ Paper / Grid" to {
                        onSetFlyout(EditorFlyout.NONE)
                        onOpenPaperDialog()
                    },
                    "∑ Formula" to {
                        onSetFlyout(EditorFlyout.NONE)
                        onInsertFormula()
                    },
                    "Text block" to {
                        onSetFlyout(EditorFlyout.NONE)
                        onInsertText()
                    },
                    "Image / OCR" to {
                        onSetFlyout(EditorFlyout.NONE)
                        onInsertImageOrOcr()
                    },
                    "Audio clip" to {
                        onSetFlyout(EditorFlyout.NONE)
                        onInsertAudio()
                    },
                    "PDF page" to {
                        onSetFlyout(EditorFlyout.NONE)
                        onInsertPdf()
                    },
                    "Scratchpad" to {
                        onSetFlyout(EditorFlyout.NONE)
                        onInsertScratchpad()
                    },
                    "Diagram" to {
                        onSetFlyout(EditorFlyout.NONE)
                        onInsertDiagram()
                    },
                    "Plot f(x)" to {
                        onSetFlyout(EditorFlyout.NONE)
                        onInsertPlot()
                    },
                    "Mind Map" to {
                        onSetFlyout(EditorFlyout.NONE)
                        onInsertMindMap()
                    }
                )
                Column(
                    modifier = Modifier.padding(Dimens.space2),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    inserts.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowItems.forEach { (label, action) ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(Dimens.radiusXs))
                                        .background(SlateElevated)
                                        .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusXs))
                                        .semantics { role = Role.Button }
                                        .clickable(role = Role.Button) { action() }
                                        .padding(vertical = 7.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textPrimary,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (rowItems.size < 3) {
                                repeat(3 - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
            EditorFlyout.NONE -> Unit
        }
    }
}

/**
 * G1.3 — Unified icon-first tool dock with compact flyouts above the dock.
 * Primary row: [Pen] [Highlighter] [Eraser] [Lasso] [Shapes ▾] [Paper] [Insert +]
 */
@Composable
internal fun UnifiedEditorToolDock(
    activeTool: WhiteboardTool,
    penStyle: PenStyle,
    eraserMode: EraserMode,
    selectedColorArgb: Long,
    paletteColors: List<Long>,
    customSwatches: List<Long>,
    strokeThickness: Float,
    smartInkEnabled: Boolean,
    gridMode: WhiteboardGridMode,
    paperBgColor: Color,
    activeFlyout: EditorFlyout,
    onSetFlyout: (EditorFlyout) -> Unit,
    onSelectTool: (WhiteboardTool) -> Unit,
    onSelectColor: (Long) -> Unit,
    onOpenCustomColor: () -> Unit,
    onSelectPenStyle: (PenStyle) -> Unit,
    onSelectEraserMode: (EraserMode) -> Unit,
    onChangeThickness: (Float) -> Unit,
    onOpenSizeSlider: () -> Unit,
    onToggleSmartInk: (Boolean) -> Unit,
    onOpenPaperDialog: () -> Unit,
    onInsertFormula: () -> Unit,
    onInsertText: () -> Unit,
    onInsertImageOrOcr: () -> Unit,
    onInsertAudio: () -> Unit,
    onInsertPdf: () -> Unit,
    onInsertScratchpad: () -> Unit,
    onInsertDiagram: () -> Unit,
    onInsertPlot: () -> Unit,
    onInsertMindMap: () -> Unit,
    chromeEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val isShapeActive = NotebookEditorChromeLogic.isShapeTool(activeTool)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val reducedMotion = LocalReducedMotion.current
        // Active tool flyout directly ABOVE the dock (v3.5.5 G4 spring scale+fade respecting reduced motion)
        AnimatedVisibility(
            visible = activeFlyout != EditorFlyout.NONE,
            enter = if (reducedMotion) fadeIn(Motion.settleSpring()) else (
                fadeIn(Motion.springSnappy) +
                    scaleIn(
                        initialScale = 0.92f,
                        transformOrigin = TransformOrigin(0.5f, 1f),
                        animationSpec = Motion.springSnappy
                    ) +
                    slideInVertically(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) { it / 5 }
                ),
            exit = if (reducedMotion) fadeOut(Motion.settleSpring()) else (
                fadeOut(Motion.fast) +
                    scaleOut(targetScale = 0.94f, transformOrigin = TransformOrigin(0.5f, 1f))
                )
        ) {
            EditorToolFlyoutContent(
                activeTool = activeTool,
                penStyle = penStyle,
                eraserMode = eraserMode,
                selectedColorArgb = selectedColorArgb,
                paletteColors = paletteColors,
                customSwatches = customSwatches,
                strokeThickness = strokeThickness,
                smartInkEnabled = smartInkEnabled,
                activeFlyout = activeFlyout,
                onSetFlyout = onSetFlyout,
                onSelectTool = onSelectTool,
                onSelectColor = onSelectColor,
                onOpenCustomColor = onOpenCustomColor,
                onSelectPenStyle = onSelectPenStyle,
                onSelectEraserMode = onSelectEraserMode,
                onChangeThickness = onChangeThickness,
                onOpenSizeSlider = onOpenSizeSlider,
                onToggleSmartInk = onToggleSmartInk,
                onInsertFormula = onInsertFormula,
                onInsertText = onInsertText,
                onInsertImageOrOcr = onInsertImageOrOcr,
                onInsertAudio = onInsertAudio,
                onInsertPdf = onInsertPdf,
                onInsertScratchpad = onInsertScratchpad,
                onInsertDiagram = onInsertDiagram,
                onInsertPlot = onInsertPlot,
                onInsertMindMap = onInsertMindMap,
                onOpenPaperDialog = onOpenPaperDialog,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Primary icon-first row — fits comfortably inside 360dp with zero clipping
        val dockShape = RoundedCornerShape(Dimens.radiusSm)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .matteL1(
                    shape = dockShape,
                    cornerRadius = Dimens.radiusSm,
                    surfaceColor = palette.surface
                )
                .border(1.dp, palette.border, dockShape)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockIconButton(
                label = "Pen",
                glyph = null,
                icon = Icons.Rounded.Create,
                active = activeTool == WhiteboardTool.PEN,
                swatchColor = if (activeTool == WhiteboardTool.PEN) Color(selectedColorArgb) else null,
                enabled = chromeEnabled,
                onClick = {
                    val nextFlyout = NotebookEditorChromeLogic.toggleDockToolFlyout(activeTool, EditorDockTool.PEN, activeFlyout)
                    if (activeTool != WhiteboardTool.PEN) onSelectTool(WhiteboardTool.PEN)
                    onSetFlyout(nextFlyout)
                }
            )
            DockIconButton(
                label = "Hi",
                glyph = "H",
                icon = null,
                active = activeTool == WhiteboardTool.HIGHLIGHTER,
                swatchColor = if (activeTool == WhiteboardTool.HIGHLIGHTER) Color(selectedColorArgb) else null,
                enabled = chromeEnabled,
                onClick = {
                    val nextFlyout = NotebookEditorChromeLogic.toggleDockToolFlyout(activeTool, EditorDockTool.HIGHLIGHTER, activeFlyout)
                    if (activeTool != WhiteboardTool.HIGHLIGHTER) onSelectTool(WhiteboardTool.HIGHLIGHTER)
                    onSetFlyout(nextFlyout)
                }
            )
            DockIconButton(
                label = "Erase",
                glyph = "E",
                icon = null,
                active = activeTool == WhiteboardTool.ERASER,
                accentColor = CrimsonAlert,
                enabled = chromeEnabled,
                onClick = {
                    val nextFlyout = NotebookEditorChromeLogic.toggleDockToolFlyout(activeTool, EditorDockTool.ERASER, activeFlyout)
                    if (activeTool != WhiteboardTool.ERASER) onSelectTool(WhiteboardTool.ERASER)
                    onSetFlyout(nextFlyout)
                }
            )
            DockIconButton(
                label = "Lasso",
                glyph = "◯",
                icon = null,
                active = activeTool == WhiteboardTool.LASSO,
                enabled = chromeEnabled,
                onClick = {
                    onSelectTool(WhiteboardTool.LASSO)
                    onSetFlyout(EditorFlyout.NONE)
                }
            )
            DockIconButton(
                label = "Insert",
                glyph = null,
                icon = Icons.Rounded.Add,
                active = isShapeActive || activeFlyout == EditorFlyout.INSERT || activeFlyout == EditorFlyout.SHAPES,
                enabled = chromeEnabled,
                onClick = {
                    onSetFlyout(NotebookEditorChromeLogic.toggleDockToolFlyout(activeTool, EditorDockTool.INSERT, activeFlyout))
                }
            )
        }
    }
}

/**
 * v3.5.12 G1 — Unified left-edge landscape tool rail matching portrait [UnifiedEditorToolDock]:
 * 5 tools (Pen, Highlighter, Eraser, Lasso, Insert), 44dp min touch targets, [TactileWaveforms.SNAP]
 * haptic on tool select. Flyout content reuses [EditorToolFlyoutContent] via [EditorToolFlyoutWing].
 */
@Composable
internal fun UnifiedLandscapeToolRail(
    activeTool: WhiteboardTool,
    selectedColorArgb: Long,
    activeFlyout: EditorFlyout,
    onSetFlyout: (EditorFlyout) -> Unit,
    onSelectTool: (WhiteboardTool) -> Unit,
    chromeEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val haptics = rememberLockedInHaptics()
    val railShape = RoundedCornerShape(Dimens.radiusMd)
    Column(
        modifier = modifier
            .width(56.dp)
            .fillMaxHeight()
            .matteL1(
                shape = railShape,
                cornerRadius = Dimens.radiusMd,
                surfaceColor = palette.surface
            )
            .border(1.dp, palette.border, railShape)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
    ) {
        DockIconButton(
            label = "Pen",
            glyph = null,
            icon = Icons.Rounded.Create,
            active = activeTool == WhiteboardTool.PEN,
            swatchColor = if (activeTool == WhiteboardTool.PEN) Color(selectedColorArgb) else null,
            minTouchTarget = 44.dp,
            enabled = chromeEnabled,
            onClickHaptic = { runCatching { haptics.snap() } },
            onClick = {
                val nextFlyout = NotebookEditorChromeLogic.toggleDockToolFlyout(activeTool, EditorDockTool.PEN, activeFlyout)
                if (activeTool != WhiteboardTool.PEN) onSelectTool(WhiteboardTool.PEN)
                onSetFlyout(nextFlyout)
            }
        )
        DockIconButton(
            label = "Hi",
            glyph = "H",
            icon = null,
            active = activeTool == WhiteboardTool.HIGHLIGHTER,
            swatchColor = if (activeTool == WhiteboardTool.HIGHLIGHTER) Color(selectedColorArgb) else null,
            minTouchTarget = 44.dp,
            enabled = chromeEnabled,
            onClickHaptic = { runCatching { haptics.snap() } },
            onClick = {
                val nextFlyout = NotebookEditorChromeLogic.toggleDockToolFlyout(activeTool, EditorDockTool.HIGHLIGHTER, activeFlyout)
                if (activeTool != WhiteboardTool.HIGHLIGHTER) onSelectTool(WhiteboardTool.HIGHLIGHTER)
                onSetFlyout(nextFlyout)
            }
        )
        DockIconButton(
            label = "Erase",
            glyph = "E",
            icon = null,
            active = activeTool == WhiteboardTool.ERASER,
            accentColor = CrimsonAlert,
            minTouchTarget = 44.dp,
            enabled = chromeEnabled,
            onClickHaptic = { runCatching { haptics.snap() } },
            onClick = {
                val nextFlyout = NotebookEditorChromeLogic.toggleDockToolFlyout(activeTool, EditorDockTool.ERASER, activeFlyout)
                if (activeTool != WhiteboardTool.ERASER) onSelectTool(WhiteboardTool.ERASER)
                onSetFlyout(nextFlyout)
            }
        )
        DockIconButton(
            label = "Lasso",
            glyph = "◯",
            icon = null,
            active = activeTool == WhiteboardTool.LASSO,
            minTouchTarget = 44.dp,
            enabled = chromeEnabled,
            onClickHaptic = { runCatching { haptics.snap() } },
            onClick = {
                onSelectTool(WhiteboardTool.LASSO)
                onSetFlyout(EditorFlyout.NONE)
            }
        )
        DockIconButton(
            label = "Insert",
            glyph = null,
            icon = Icons.Rounded.Add,
            active = activeFlyout == EditorFlyout.INSERT,
            minTouchTarget = 44.dp,
            enabled = chromeEnabled,
            onClickHaptic = { runCatching { haptics.snap() } },
            onClick = {
                onSetFlyout(NotebookEditorChromeLogic.toggleDockToolFlyout(activeTool, EditorDockTool.INSERT, activeFlyout))
            }
        )
    }
}

/**
 * v3.5.12 G1 — Compact flyout wing anchored next to [UnifiedLandscapeToolRail] reusing
 * [EditorToolFlyoutContent] directly (no parallel landscape flyout implementation).
 */
@Composable
internal fun EditorToolFlyoutWing(
    activeTool: WhiteboardTool,
    penStyle: PenStyle,
    eraserMode: EraserMode,
    selectedColorArgb: Long,
    paletteColors: List<Long>,
    customSwatches: List<Long>,
    strokeThickness: Float,
    smartInkEnabled: Boolean,
    activeFlyout: EditorFlyout,
    onSetFlyout: (EditorFlyout) -> Unit,
    onSelectTool: (WhiteboardTool) -> Unit,
    onSelectColor: (Long) -> Unit,
    onOpenCustomColor: () -> Unit,
    onSelectPenStyle: (PenStyle) -> Unit,
    onSelectEraserMode: (EraserMode) -> Unit,
    onChangeThickness: (Float) -> Unit,
    onOpenSizeSlider: () -> Unit,
    onToggleSmartInk: (Boolean) -> Unit,
    onInsertFormula: () -> Unit,
    onInsertText: () -> Unit,
    onInsertImageOrOcr: () -> Unit,
    onInsertAudio: () -> Unit,
    onInsertPdf: () -> Unit,
    onInsertScratchpad: () -> Unit,
    onInsertDiagram: () -> Unit,
    onInsertPlot: () -> Unit,
    onInsertMindMap: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenPaperDialog: () -> Unit = {}
) {
    val reducedMotion = LocalReducedMotion.current
    AnimatedVisibility(
        visible = activeFlyout != EditorFlyout.NONE,
        enter = if (reducedMotion) fadeIn(Motion.settleSpring()) else (
            fadeIn(Motion.springSnappy) +
                scaleIn(
                    initialScale = 0.92f,
                    transformOrigin = TransformOrigin(0f, 0.5f),
                    animationSpec = Motion.springSnappy
                ) +
                slideInHorizontally(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) { -it / 5 }
            ),
        exit = if (reducedMotion) fadeOut(Motion.settleSpring()) else (
            fadeOut(Motion.fast) +
                scaleOut(targetScale = 0.94f, transformOrigin = TransformOrigin(0f, 0.5f)) +
                slideOutHorizontally(spring(stiffness = Spring.StiffnessMedium)) { -it / 6 }
            ),
        modifier = modifier
    ) {
        EditorToolFlyoutContent(
            activeTool = activeTool,
            penStyle = penStyle,
            eraserMode = eraserMode,
            selectedColorArgb = selectedColorArgb,
            paletteColors = paletteColors,
            customSwatches = customSwatches,
            strokeThickness = strokeThickness,
            smartInkEnabled = smartInkEnabled,
            activeFlyout = activeFlyout,
            onSetFlyout = onSetFlyout,
            onSelectTool = onSelectTool,
            onSelectColor = onSelectColor,
            onOpenCustomColor = onOpenCustomColor,
            onSelectPenStyle = onSelectPenStyle,
            onSelectEraserMode = onSelectEraserMode,
            onChangeThickness = onChangeThickness,
            onOpenSizeSlider = onOpenSizeSlider,
            onToggleSmartInk = onToggleSmartInk,
            onInsertFormula = onInsertFormula,
            onInsertText = onInsertText,
            onInsertImageOrOcr = onInsertImageOrOcr,
            onInsertAudio = onInsertAudio,
            onInsertPdf = onInsertPdf,
            onInsertScratchpad = onInsertScratchpad,
            onInsertDiagram = onInsertDiagram,
            onInsertPlot = onInsertPlot,
            onInsertMindMap = onInsertMindMap,
            onOpenPaperDialog = onOpenPaperDialog,
            modifier = Modifier.widthIn(max = 310.dp)
        )
    }
}

@Composable
private fun DockIconButton(
    label: String,
    glyph: String?,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    active: Boolean,
    accentColor: Color? = null,
    swatchColor: Color? = null,
    minTouchTarget: Dp = 42.dp,
    enabled: Boolean = true,
    onClickHaptic: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    val reducedMotion = LocalReducedMotion.current
    val haptics = rememberLockedInHaptics()
    val resolvedAccent = accentColor ?: palette.primaryBright
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val btnShape = RoundedCornerShape(Dimens.radiusXs)
    // G2: Physical Z-lift (Modifier.shadow + graphicsLayer.shadowElevation + 1.0 -> 1.06 scale) so selected tool reads as raised.
    val z by animateDpAsState(
        targetValue = if (active) 12.dp else 0.dp,
        animationSpec = if (reducedMotion) snap() else spring<Dp>(stiffness = 400f, dampingRatio = 0.7f),
        label = "dock_btn_z"
    )
    val targetScale = when {
        pressed && !reducedMotion -> Motion.pressScale
        active && !reducedMotion -> 1.06f
        else -> 1f
    }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = Motion.respectReducedMotion(
            spring(stiffness = 400f, dampingRatio = 0.7f),
            reducedMotion
        ),
        label = "dock_btn_scale"
    )
    Column(
        modifier = Modifier
            .shadow(elevation = z, shape = btnShape, clip = false)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                shadowElevation = z.toPx()
                shape = btnShape
                clip = false
            }
            .sizeIn(minWidth = minTouchTarget, minHeight = minTouchTarget)
            .clip(btnShape)
            .background(if (active) resolvedAccent.copy(alpha = 0.16f) else Color.Transparent)
            .border(
                width = if (active) 1.2.dp else 0.dp,
                color = if (active) resolvedAccent else Color.Transparent,
                shape = btnShape
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    if (onClickHaptic != null) onClickHaptic()
                    else runCatching { haptics.textureTick() }
                    onClick()
                }
            )
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Box(
                modifier = Modifier.size(20.dp),
                contentAlignment = Alignment.Center
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (active) resolvedAccent else palette.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                } else if (glyph != null) {
                    Text(
                        text = glyph,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) resolvedAccent else palette.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (swatchColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(1.dp, palette.border, CircleShape)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) resolvedAccent else palette.textSecondary,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * G2.1 — Collapsible formula capsule (replaces bright full-width orange bar).
 */
@Composable
internal fun CollapsibleFormulaCapsule(
    formulaText: String,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onCollapse: () -> Unit,
    onEdit: () -> Unit,
    chromeEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val parts = remember(formulaText) {
        formulaText.split("•").map { it.trim() }.filter { it.isNotBlank() }
    }
    val summary = remember(formulaText) {
        NotebookEditorChromeLogic.formatCollapsedFormulaSummary(formulaText)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(palette.surface.copy(alpha = 0.90f))
                .border(1.dp, palette.border, RoundedCornerShape(50))
                .semantics {
                    role = Role.Button
                    stateDescription = if (expanded) "Expanded" else "Collapsed"
                }
                .clickable(enabled = chromeEnabled, role = Role.Button, onClickLabel = "Toggle formulas") { onToggleExpanded() }
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                Icons.Rounded.PushPin,
                contentDescription = null,
                tint = palette.primaryBright,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textPrimary,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Text(
                text = "Edit",
                style = MaterialTheme.typography.labelSmall,
                color = palette.primaryBright,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .semantics { role = Role.Button }
                    .clickable(enabled = chromeEnabled, role = Role.Button, onClickLabel = "Edit formulas") { onEdit() }
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            )
            Icon(
                if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse formulas" else "Expand formulas",
                tint = palette.textSecondary,
                modifier = Modifier.size(14.dp)
            )
        }
        AnimatedVisibility(visible = expanded) {
            Row(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(palette.surface.copy(alpha = 0.96f))
                    .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (if (parts.isEmpty()) listOf(formulaText) else parts).forEach { chip ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(SlateElevated)
                            .border(1.dp, palette.border, RoundedCornerShape(50))
                            .semantics { role = Role.Button }
                            .clickable(enabled = chromeEnabled, role = Role.Button, onClickLabel = "Edit formula chip") { onEdit() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = chip,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Collapse formulas",
                    tint = palette.textSecondary,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onCollapse)
                )
            }
        }
    }
}

/**
 * G2.2 — Bottom-start floating study capsule (replaces canvas-top study pills so ink space stays clear,
 * while leaving bottom-right free for the Sensei pill).
 */
@Composable
internal fun FloatingStudyCapsuleBar(
    lectureElapsedSec: Int,
    lectureRunning: Boolean,
    activeCategory: String?,
    formulaCount: Int,
    questionCount: Int,
    keyIdeaCount: Int,
    onToggleLectureTimer: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onSummarizeNote: () -> Unit = {},
    onOpenFlashcards: () -> Unit = {},
    onToggleActiveRecall: () -> Unit = {},
    recallViewEnabled: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val lecMin = lectureElapsedSec / 60
    val lecSec = lectureElapsedSec % 60
    var studyMenuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(palette.surface.copy(alpha = 0.94f))
            .border(1.dp, palette.border, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = if (lectureRunning) "● %02d:%02d".format(lecMin, lecSec) else "▶ %02d:%02d".format(lecMin, lecSec),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = if (lectureRunning) EmeraldFocus else palette.textSecondary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .semantics {
                    role = Role.Button
                    stateDescription = if (lectureRunning) "Running" else "Paused"
                }
                .clickable(role = Role.Button, onClickLabel = "Toggle lecture timer") { onToggleLectureTimer() }
        )
        listOf(
            Triple("Formula", "∑", formulaCount),
            Triple("Question", "?", questionCount),
            Triple("Key Idea", "★", keyIdeaCount)
        ).forEach { (cat, glyph, count) ->
            val selected = activeCategory == cat
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) palette.primary else SlateElevated)
                    .semantics {
                        role = Role.Button
                        contentDescription = cat
                        stateDescription = if (selected) "Selected" else "Not selected"
                    }
                    .clickable(role = Role.Button) { onSelectCategory(cat) }
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (count > 0) "$glyph$count" else glyph,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) TextPrimary else palette.primaryBright,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        // v3.5.5 G2 — Discoverable Study pill (Summarize / Flashcards / Active Recall)
        Box {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(palette.primary.copy(alpha = 0.18f))
                    .border(1.dp, palette.primaryBright.copy(alpha = 0.45f), RoundedCornerShape(50))
                    .semantics {
                        role = Role.Button
                        contentDescription = "Open study menu"
                        stateDescription = if (studyMenuOpen) "Expanded" else "Collapsed"
                    }
                    .clickable(role = Role.Button, onClickLabel = "Open study menu") { studyMenuOpen = true }
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = "Study actions",
                    tint = palette.primaryBright,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = "Study",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primaryBright,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
            DropdownMenu(
                expanded = studyMenuOpen,
                onDismissRequest = { studyMenuOpen = false },
                containerColor = palette.surface,
                properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
            ) {
                OverflowSectionHeader("Study tools")
                OverflowActionItem("Summarize note", Icons.Rounded.AutoAwesome, tint = palette.primaryBright) {
                    studyMenuOpen = false; onSummarizeNote()
                }
                OverflowActionItem("Flashcards", Icons.Rounded.Star, tint = AmberStreak) {
                    studyMenuOpen = false; onOpenFlashcards()
                }
                OverflowActionItem(
                    if (recallViewEnabled) "✓ Active Recall" else "Active Recall",
                    Icons.Rounded.Visibility,
                    tint = if (recallViewEnabled) EmeraldFocus else palette.textPrimary
                ) {
                    studyMenuOpen = false; onToggleActiveRecall()
                }
            }
        }
    }
}

/**
 * v3.5.5 G3 — Transient zoom percentage indicator pill shown during pinch/double-tap zoom.
 */
@Composable
internal fun ZoomIndicatorPill(
    visible: Boolean,
    zoomScale: Float,
    modifier: Modifier = Modifier,
    labelOverride: String? = null
) {
    val palette = LocalLockedInPalette.current
    val reducedMotion = LocalReducedMotion.current
    AnimatedVisibility(
        visible = visible,
        enter = if (reducedMotion) fadeIn(Motion.settleSpring()) else (fadeIn(Motion.fast) + scaleIn(initialScale = 0.88f, animationSpec = Motion.springSnappy)),
        exit = if (reducedMotion) fadeOut(Motion.settleSpring()) else fadeOut(Motion.standard),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(palette.surface.copy(alpha = 0.92f))
                .border(1.dp, palette.border, RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = labelOverride ?: "${(zoomScale * 100f).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * G2.3a — Non-blocking conversion feedback toast/capsule for dwell shape conversion & $1 unistroke matches.
 * Auto-dismisses after 2.5s; supports [Undo] and [Change ▾] override menu.
 */
@Composable
internal fun ConversionFeedbackChip(
    toast: ConversionToastState?,
    onUndo: () -> Unit,
    onOverrideShape: (strokeId: String, targetShapeKey: String) -> Unit,
    onKeepAsInk: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val view = LocalView.current
    var changeMenuExpanded by remember(toast?.strokeId, toast?.detectedKind) { mutableStateOf(false) }

    LaunchedEffect(toast?.strokeId, toast?.label, changeMenuExpanded) {
        if (toast != null && !changeMenuExpanded) {
            Haptics.confirm(view)
            delay(2500L)
            onDismiss()
        }
    }

    val reducedMotion = LocalReducedMotion.current
    AnimatedVisibility(
        visible = toast != null,
        enter = if (reducedMotion) fadeIn(Motion.settleSpring()) else (
            fadeIn(Motion.springSnappy) +
                scaleIn(initialScale = 0.9f, transformOrigin = TransformOrigin(0.5f, 1f), animationSpec = Motion.springSnappy) +
                slideInVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) { it / 2 }
            ),
        exit = if (reducedMotion) fadeOut(Motion.settleSpring()) else (
            fadeOut(Motion.fast) +
                slideOutVertically { it / 2 }
            ),
        modifier = modifier
    ) {
        if (toast != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(palette.surface.copy(alpha = 0.97f))
                    .border(1.dp, palette.primaryBright.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = toast.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Undo",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.primaryBright,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .semantics { role = Role.Button }
                        .clickable(role = Role.Button, onClickLabel = "Undo shape conversion") {
                        onUndo()
                        onDismiss()
                    }
                )
                Box {
                    Text(
                        text = "Change ▾",
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberStreak,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .semantics {
                                role = Role.Button
                                stateDescription = if (changeMenuExpanded) "Expanded" else "Collapsed"
                            }
                            .clickable(role = Role.Button, onClickLabel = "Change converted shape") { changeMenuExpanded = true }
                    )
                    DropdownMenu(
                        expanded = changeMenuExpanded,
                        onDismissRequest = { changeMenuExpanded = false },
                        properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
                    ) {
                        DropdownMenuItem(
                            text = { Text("Undo conversion") },
                            onClick = {
                                changeMenuExpanded = false
                                onUndo()
                                onDismiss()
                            }
                        )
                        toast.alternates.forEach { alt ->
                            DropdownMenuItem(
                                text = { Text("Switch to ${alt.replace('_', ' ').replaceFirstChar { it.uppercase() }}") },
                                onClick = {
                                    changeMenuExpanded = false
                                    onOverrideShape(toast.strokeId, alt)
                                    onDismiss()
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Keep as ink") },
                            onClick = {
                                changeMenuExpanded = false
                                onKeepAsInk()
                                onDismiss()
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * G2.3b/c — Compact floating action capsule for a single selected stroke (including converted shapes)
 * with Convert to Shape ▾, Style/Color, Duplicate, Delete, and Context menu (Revert to ink / Change shape).
 */
@Composable
internal fun SingleStrokeActionCapsule(
    strokeShape: String,
    paletteColors: List<Long>,
    currentColorArgb: Long,
    onChangeShape: (String) -> Unit,
    onRevertToInk: () -> Unit,
    onChangeColor: (Long) -> Unit,
    onDuplicate: () -> Unit,
    onLinkFlashcard: () -> Unit,
    onDelete: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    var shapeMenuOpen by remember { mutableStateOf(false) }
    var colorMenuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(palette.surface.copy(alpha = 0.96f))
            .border(1.dp, palette.primaryBright.copy(alpha = 0.55f), RoundedCornerShape(50))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box {
            Text(
                text = "Shape ▾",
                style = MaterialTheme.typography.labelSmall,
                color = palette.primaryBright,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(SlateElevated)
                    .semantics {
                        role = Role.Button
                        stateDescription = if (shapeMenuOpen) "Expanded" else "Collapsed"
                    }
                    .clickable(role = Role.Button, onClickLabel = "Change shape type") { shapeMenuOpen = true }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
            DropdownMenu(
                expanded = shapeMenuOpen,
                onDismissRequest = { shapeMenuOpen = false },
                properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
            ) {
                if (strokeShape != "freehand") {
                    DropdownMenuItem(
                        text = { Text("Revert to ink") },
                        onClick = { shapeMenuOpen = false; onRevertToInk() }
                    )
                    HorizontalDivider()
                }
                NotebookEditorChromeLogic.shapeAlternatesFor(strokeShape).forEach { target ->
                    DropdownMenuItem(
                        text = { Text(target.replace('_', ' ').replaceFirstChar { it.uppercase() }) },
                        onClick = { shapeMenuOpen = false; onChangeShape(target) }
                    )
                }
            }
        }
        Box {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(SlateElevated)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Change stroke color"
                        stateDescription = if (colorMenuOpen) "Expanded" else "Collapsed"
                    }
                    .clickable(role = Role.Button, onClickLabel = "Change color") { colorMenuOpen = true }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(currentColorArgb))
                        .border(1.dp, palette.border, CircleShape)
                )
                Text("Color", style = MaterialTheme.typography.labelSmall, color = palette.textPrimary)
            }
            DropdownMenu(
                expanded = colorMenuOpen,
                onDismissRequest = { colorMenuOpen = false },
                properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
            ) {
                Row(
                    modifier = Modifier.padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    paletteColors.distinct().forEach { argb ->
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    if (argb == currentColorArgb) 2.dp else 1.dp,
                                    if (argb == currentColorArgb) palette.primaryBright else palette.border,
                                    CircleShape
                                )
                                .semantics {
                                    role = Role.Button
                                    contentDescription = "Stroke color swatch"
                                    stateDescription = if (argb == currentColorArgb) "Selected" else "Not selected"
                                }
                                .clickable(role = Role.Button) {
                                    colorMenuOpen = false
                                    onChangeColor(argb)
                                }
                        )
                    }
                }
            }
        }
        Text(
            text = "Link",
            style = MaterialTheme.typography.labelSmall,
            color = EmeraldFocus,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(EmeraldFocus.copy(alpha = 0.14f))
                .semantics { role = Role.Button }
                .clickable(role = Role.Button, onClickLabel = "Link flashcard") { onLinkFlashcard() }
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
        Icon(
            Icons.Rounded.ContentCopy,
            contentDescription = "Duplicate",
            tint = palette.textPrimary,
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .semantics {
                    role = Role.Button
                    contentDescription = "Duplicate"
                }
                .clickable(role = Role.Button, onClickLabel = "Duplicate") { onDuplicate() }
                .padding(2.dp)
        )
        Icon(
            Icons.Rounded.Delete,
            contentDescription = "Delete",
            tint = CrimsonAlert,
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .semantics {
                    role = Role.Button
                    contentDescription = "Delete"
                }
                .clickable(role = Role.Button, onClickLabel = "Delete") { onDelete() }
                .padding(2.dp)
        )
        Icon(
            Icons.Rounded.Check,
            contentDescription = "Done",
            tint = palette.primaryBright,
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .semantics {
                    role = Role.Button
                    contentDescription = "Done"
                }
                .clickable(role = Role.Button, onClickLabel = "Done") { onDone() }
                .padding(2.dp)
        )
    }
}
