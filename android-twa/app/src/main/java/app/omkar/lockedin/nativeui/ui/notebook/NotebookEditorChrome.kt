package app.omkar.lockedin.nativeui.ui.notebook

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import app.omkar.lockedin.nativeui.haptics.Haptics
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
import app.omkar.lockedin.nativeui.haptics.hapticClickable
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
    onOcrExtract: () -> Unit,
    onPlotFunction: () -> Unit,
    onMindMap: () -> Unit,
    onToggleRecallView: () -> Unit,
    recallViewEnabled: Boolean,
    onFlashcards: () -> Unit,
    onAddTextBox: () -> Unit,
    onAttachPhoto: () -> Unit,
    onSnapShape: () -> Unit,
    onInkToText: () -> Unit,
    onOpenPaperGrid: () -> Unit,
    onClearPage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    var titleMenuExpanded by remember { mutableStateOf(false) }
    var overflowExpanded by remember { mutableStateOf(false) }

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
        IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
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
                    .hapticClickable { titleMenuExpanded = true }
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
                                if (isInfiniteBoard) "∞ Infinite Board • ${(zoomScale * 100).roundToInt()}%"
                                else "Page $pageNum of $pageCount • $syncStatusLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    },
                    onClick = { titleMenuExpanded = false }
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
                    .clickable(enabled = showResetZoom, onClick = onResetZoom)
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
                        .clickable(enabled = pageNum > 1, onClick = onPrevPage),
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
                        .hapticClickable { onOpenPageGrid() }
                        .padding(horizontal = 4.dp)
                )
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .clickable(enabled = pageNum < pageCount, onClick = onNextPage),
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
                    enabled = canUndo,
                    onClick = onUndo,
                    onLongClick = onUndoToLastSave
                )
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.Undo,
                contentDescription = "Undo",
                tint = if (canUndo) TextPrimary else TextMuted,
                modifier = Modifier.size(17.dp)
            )
        }
        IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.size(30.dp)) {
            Icon(
                Icons.AutoMirrored.Rounded.Redo,
                contentDescription = "Redo",
                tint = if (canRedo) TextPrimary else TextMuted,
                modifier = Modifier.size(17.dp)
            )
        }

        // Overflow menu (⋮)
        Box {
            IconButton(onClick = { overflowExpanded = true }, modifier = Modifier.size(30.dp)) {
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
                properties = PopupProperties(focusable = true, dismissOnBackPress = true, dismissOnClickOutside = true)
            ) {
                DropdownMenuItem(
                    text = { Text("Present") },
                    onClick = { overflowExpanded = false; onPresent() }
                )
                DropdownMenuItem(
                    text = { Text("History") },
                    onClick = { overflowExpanded = false; onVersionHistory() }
                )
                if (!isInfiniteBoard) {
                    DropdownMenuItem(
                        text = { Text("+ Page", color = EmeraldFocus, fontWeight = FontWeight.SemiBold) },
                        onClick = { overflowExpanded = false; onAddPage() }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Sync: $syncStatusLabel") },
                    onClick = { overflowExpanded = false; onMergeCloud() }
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Notebook Settings") },
                    onClick = { overflowExpanded = false; onOpenSettings() }
                )
                DropdownMenuItem(
                    text = { Text(if (palmGuardEnabled) "✓ Palm Guard ON" else "Palm Guard") },
                    onClick = { overflowExpanded = false; onTogglePalmGuard() }
                )
                DropdownMenuItem(
                    text = { Text("Paper Grid ($gridModeLabel)") },
                    onClick = { overflowExpanded = false; onOpenPaperGrid() }
                )
                DropdownMenuItem(
                    text = { Text("Rough Sheet (Scratchpad)") },
                    onClick = { overflowExpanded = false; onToggleRoughSheet() }
                )
                DropdownMenuItem(
                    text = { Text("Immersive Fullscreen") },
                    onClick = { overflowExpanded = false; onEnterFullscreen() }
                )
                DropdownMenuItem(
                    text = { Text("Audio Note") },
                    onClick = { overflowExpanded = false; onAudio() }
                )
                DropdownMenuItem(
                    text = { Text("Scan Document") },
                    onClick = { overflowExpanded = false; onScan() }
                )
                DropdownMenuItem(
                    text = { Text("Search Notes") },
                    onClick = { overflowExpanded = false; onSearchNotes() }
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Import PDF", color = AmberStreak) },
                    onClick = { overflowExpanded = false; onImportPdf() }
                )
                DropdownMenuItem(
                    text = { Text(if (isExportingPdf) "Exporting PDF…" else "Export PDF", color = EmeraldFocus) },
                    enabled = !isExportingPdf,
                    onClick = { overflowExpanded = false; onExportPdf() }
                )
                DropdownMenuItem(
                    text = { Text("Share PDF", color = EmeraldFocus) },
                    enabled = !isExportingPdf,
                    onClick = { overflowExpanded = false; onSharePdf() }
                )
                DropdownMenuItem(
                    text = { Text("Add to Sheet") },
                    onClick = { overflowExpanded = false; onAddToSheet() }
                )
                DropdownMenuItem(
                    text = { Text("Add to Sensei", color = palette.primaryBright) },
                    onClick = { overflowExpanded = false; onAddToSensei() }
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("OCR Extract") },
                    onClick = { overflowExpanded = false; onOcrExtract() }
                )
                DropdownMenuItem(
                    text = { Text("Plot Function") },
                    onClick = { overflowExpanded = false; onPlotFunction() }
                )
                DropdownMenuItem(
                    text = { Text("Mind Map") },
                    onClick = { overflowExpanded = false; onMindMap() }
                )
                DropdownMenuItem(
                    text = { Text(if (recallViewEnabled) "✓ Active Recall" else "Active Recall") },
                    onClick = { overflowExpanded = false; onToggleRecallView() }
                )
                DropdownMenuItem(
                    text = { Text("Flashcards", color = AmberStreak) },
                    onClick = { overflowExpanded = false; onFlashcards() }
                )
                DropdownMenuItem(
                    text = { Text("Add Text Box") },
                    onClick = { overflowExpanded = false; onAddTextBox() }
                )
                DropdownMenuItem(
                    text = { Text("Attach Photo") },
                    onClick = { overflowExpanded = false; onAttachPhoto() }
                )
                DropdownMenuItem(
                    text = { Text("Snap Shape") },
                    onClick = { overflowExpanded = false; onSnapShape() }
                )
                DropdownMenuItem(
                    text = { Text("Ink → Text") },
                    onClick = { overflowExpanded = false; onInkToText() }
                )
                if (!showTabStrip) {
                    DropdownMenuItem(
                        text = { Text("Show Notebook Tabs", color = palette.primaryBright) },
                        onClick = { overflowExpanded = false; onToggleTabs() }
                    )
                }
                if (showResetZoom) {
                    DropdownMenuItem(
                        text = { Text("Reset Zoom (100%)") },
                        onClick = { overflowExpanded = false; onResetZoom() }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Clear Page", color = CrimsonAlert) },
                    onClick = { overflowExpanded = false; onClearPage() }
                )
            }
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
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val isShapeActive = NotebookEditorChromeLogic.isShapeTool(activeTool)
    var penStyleDropdownOpen by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Active tool flyout directly ABOVE the dock
        AnimatedVisibility(
            visible = activeFlyout != EditorFlyout.NONE,
            enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)) +
                slideInVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { -it / 4 },
            exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                slideOutVertically { -it / 4 }
        ) {
            Surface(
                shape = RoundedCornerShape(Dimens.radiusSm),
                color = palette.surface.copy(alpha = 0.98f),
                border = BorderStroke(1.dp, palette.primaryBright.copy(alpha = 0.38f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                when (activeFlyout) {
                    EditorFlyout.PEN -> {
                        Column(
                            modifier = Modifier.padding(horizontal = Dimens.space2, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Color swatches row (horizontally scrollable — zero overflow)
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
                                            .hapticClickable { onSelectColor(argb) }
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(SlateElevated)
                                        .border(1.dp, palette.primaryBright.copy(alpha = 0.7f), CircleShape)
                                        .hapticClickable { onOpenCustomColor() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Palette, contentDescription = "Custom color", tint = palette.primaryBright, modifier = Modifier.size(13.dp))
                                }
                            }
                            // Style dropdown + Size stepper + Smart Ink toggle
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                // Pen style dropdown (keeps all PenStyle entries)
                                Box {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(SlateElevated)
                                            .border(1.dp, palette.border, RoundedCornerShape(50))
                                            .hapticClickable { penStyleDropdownOpen = true }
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

                                // Size stepper: - 4px +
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

                                // Smart Ink toggle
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
                                        .hapticClickable { onSelectColor(argb) }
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
                                        .hapticClickable { onSelectEraserMode(mode) }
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
                                                .hapticClickable {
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
                            "∑ Formula" to onInsertFormula,
                            "Text block" to onInsertText,
                            "Image / OCR" to onInsertImageOrOcr,
                            "Audio clip" to onInsertAudio,
                            "PDF page" to onInsertPdf,
                            "Scratchpad" to onInsertScratchpad,
                            "Diagram" to onInsertDiagram,
                            "Plot f(x)" to onInsertPlot,
                            "Mind Map" to onInsertMindMap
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
                                                .hapticClickable {
                                                    onSetFlyout(EditorFlyout.NONE)
                                                    action()
                                                }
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
                                }
                            }
                        }
                    }
                    EditorFlyout.NONE -> Unit
                }
            }
        }

        // Primary icon-first row — fits comfortably inside 360dp with zero clipping
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.radiusSm))
                .background(palette.surface)
                .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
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
                onClick = {
                    onSelectTool(WhiteboardTool.LASSO)
                    onSetFlyout(EditorFlyout.NONE)
                }
            )
            DockIconButton(
                label = "Shapes ▾",
                glyph = "△",
                icon = null,
                active = isShapeActive || activeFlyout == EditorFlyout.SHAPES,
                onClick = {
                    onSetFlyout(NotebookEditorChromeLogic.toggleDockToolFlyout(activeTool, EditorDockTool.SHAPES, activeFlyout))
                }
            )
            DockIconButton(
                label = gridMode.label.take(5),
                glyph = null,
                icon = Icons.Rounded.GridOn,
                active = false,
                swatchColor = paperBgColor,
                onClick = {
                    onSetFlyout(EditorFlyout.NONE)
                    onOpenPaperDialog()
                }
            )
            DockIconButton(
                label = "Insert",
                glyph = null,
                icon = Icons.Rounded.Add,
                active = activeFlyout == EditorFlyout.INSERT,
                onClick = {
                    onSetFlyout(NotebookEditorChromeLogic.toggleDockToolFlyout(activeTool, EditorDockTool.INSERT, activeFlyout))
                }
            )
        }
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
    onClick: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    val resolvedAccent = accentColor ?: palette.primaryBright
    Column(
        modifier = Modifier
            .widthIn(min = 42.dp)
            .clip(RoundedCornerShape(Dimens.radiusXs))
            .background(if (active) resolvedAccent.copy(alpha = 0.16f) else Color.Transparent)
            .border(
                width = if (active) 1.2.dp else 0.dp,
                color = if (active) resolvedAccent else Color.Transparent,
                shape = RoundedCornerShape(Dimens.radiusXs)
            )
            .hapticClickable { onClick() }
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
                .hapticClickable { onToggleExpanded() }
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
                    .hapticClickable { onEdit() }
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
                            .hapticClickable { onEdit() }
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
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val lecMin = lectureElapsedSec / 60
    val lecSec = lectureElapsedSec % 60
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
            modifier = Modifier.hapticClickable { onToggleLectureTimer() }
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
                    .hapticClickable { onSelectCategory(cat) }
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

    AnimatedVisibility(
        visible = toast != null,
        enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)) +
            slideInVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) { it / 2 },
        exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
            slideOutVertically { it / 2 },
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
                    modifier = Modifier.hapticClickable {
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
                        modifier = Modifier.hapticClickable { changeMenuExpanded = true }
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
                    .hapticClickable { shapeMenuOpen = true }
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
                    .hapticClickable { colorMenuOpen = true }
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
                                .hapticClickable {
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
                .hapticClickable { onLinkFlashcard() }
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
        Icon(
            Icons.Rounded.ContentCopy,
            contentDescription = "Duplicate",
            tint = palette.textPrimary,
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .hapticClickable { onDuplicate() }
                .padding(2.dp)
        )
        Icon(
            Icons.Rounded.Delete,
            contentDescription = "Delete",
            tint = CrimsonAlert,
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .hapticClickable { onDelete() }
                .padding(2.dp)
        )
        Icon(
            Icons.Rounded.Check,
            contentDescription = "Done",
            tint = palette.primaryBright,
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .hapticClickable { onDone() }
                .padding(2.dp)
        )
    }
}
