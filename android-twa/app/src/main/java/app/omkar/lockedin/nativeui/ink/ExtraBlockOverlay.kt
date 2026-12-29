package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.haptics.hapticClickable

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.input.TextFieldValue
import kotlinx.coroutines.delay
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import coil.compose.AsyncImage
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * v3.4.1.2 G4: Downscales a picked image so max dimension <= 2048px, compresses to WebP quality 85,
 * and saves to `filesDir/images/<blockId>.webp`. Returns (absolutePath, aspectRatio) or null.
 */
fun savePickedImageToAppStorage(
    context: Context,
    sourceUri: Uri,
    blockId: String,
    maxDimensionPx: Int = 2048
): Pair<String, Float>? = runCatching {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(sourceUri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    val rawW = bounds.outWidth
    val rawH = bounds.outHeight
    if (rawW <= 0 || rawH <= 0) return null

    var sampleSize = 1
    while ((rawW / sampleSize) > maxDimensionPx * 2 || (rawH / sampleSize) > maxDimensionPx * 2) {
        sampleSize *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val decoded = resolver.openInputStream(sourceUri)?.use {
        BitmapFactory.decodeStream(it, null, decodeOpts)
    } ?: return null

    val maxSide = max(decoded.width, decoded.height)
    val scaled = if (maxSide > maxDimensionPx) {
        val ratio = maxDimensionPx.toFloat() / maxSide.toFloat()
        val dstW = (decoded.width * ratio).roundToInt().coerceAtLeast(1)
        val dstH = (decoded.height * ratio).roundToInt().coerceAtLeast(1)
        Bitmap.createScaledBitmap(decoded, dstW, dstH, true).also {
            if (it !== decoded) decoded.recycle()
        }
    } else {
        decoded
    }

    val aspect = (scaled.width.toFloat() / scaled.height.toFloat().coerceAtLeast(1f)).coerceIn(0.25f, 4f)
    val dir = File(context.filesDir, "images").apply { if (!exists()) mkdirs() }
    val outFile = File(dir, "$blockId.webp")
    @Suppress("DEPRECATION")
    val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Bitmap.CompressFormat.WEBP_LOSSY
    } else {
        Bitmap.CompressFormat.WEBP
    }
    FileOutputStream(outFile).use { fos ->
        scaled.compress(format, 85, fos)
        fos.flush()
    }
    scaled.recycle()
    outFile.absolutePath to aspect
}.getOrNull()

/**
 * v3.5.2 G2: Resolves [TextDecoration] for [ExtraBlock.TextBlock] in both selected
 * (`BasicTextField`) and unselected (`Text`) states.
 */
internal fun textBlockDecoration(
    isUnderlined: Boolean,
    isStruckThrough: Boolean
): TextDecoration = when {
    isUnderlined && isStruckThrough ->
        TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
    isUnderlined -> TextDecoration.Underline
    isStruckThrough -> TextDecoration.LineThrough
    else -> TextDecoration.None
}

/**
 * v3.4.1.2 G3/G4/G5: Sheet to insert a Text, Image, or Formula block onto the active page.
 */
@Composable
fun AddExtraBlockSheet(
    onAddText: () -> Unit,
    onAddImage: () -> Unit,
    onAddFormula: () -> Unit,
    onPhotoToText: (() -> Unit)? = null,
    onLinkCrossLink: ((CrossLinkPickerType) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.block_add_title),
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExtraBlockOptionChip(
                    icon = Icons.Rounded.TextFields,
                    label = stringResource(R.string.block_text),
                    onClick = {
                        onAddText()
                        onDismiss()
                    }
                )
                ExtraBlockOptionChip(
                    icon = Icons.Rounded.PhotoLibrary,
                    label = stringResource(R.string.block_image),
                    onClick = {
                        onAddImage()
                        onDismiss()
                    }
                )
                if (onPhotoToText != null) {
                    ExtraBlockOptionChip(
                        icon = Icons.Rounded.CameraAlt,
                        label = stringResource(R.string.block_photo_to_text),
                        onClick = {
                            onPhotoToText()
                            onDismiss()
                        }
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.surface1,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.hapticClickable {
                        onAddFormula()
                        onDismiss()
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Σ",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.primaryBright,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.block_formula),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            if (onLinkCrossLink != null) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExtraBlockOptionChip(
                        icon = Icons.Rounded.Bookmark,
                        label = stringResource(R.string.block_link_checkpoint),
                        onClick = {
                            onLinkCrossLink(CrossLinkPickerType.CHECKPOINT)
                            onDismiss()
                        }
                    )
                    ExtraBlockOptionChip(
                        icon = Icons.Rounded.Quiz,
                        label = stringResource(R.string.block_link_pyq),
                        onClick = {
                            onLinkCrossLink(CrossLinkPickerType.PYQ)
                            onDismiss()
                        }
                    )
                    ExtraBlockOptionChip(
                        icon = Icons.Rounded.Warning,
                        label = stringResource(R.string.block_link_error_tag),
                        onClick = {
                            onLinkCrossLink(CrossLinkPickerType.ERROR_TAG)
                            onDismiss()
                        }
                    )
                    ExtraBlockOptionChip(
                        icon = Icons.Rounded.History,
                        label = stringResource(R.string.block_link_retro),
                        onClick = {
                            onLinkCrossLink(CrossLinkPickerType.RETRO)
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExtraBlockOptionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = palette.surface1,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = palette.primaryBright, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textPrimary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * v3.4.1.2 G5: Dialog for creating or editing a [ExtraBlock.FormulaBlock].
 */
@Composable
fun FormulaEditorDialog(
    initialLatex: String = "",
    initialSubject: String = "",
    initialChapter: String = "",
    initialOnRevisionSheet: Boolean = false,
    isEditing: Boolean = false,
    onSave: (latex: String, subject: String?, chapter: String?, isOnRevisionSheet: Boolean) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    var latex by remember(initialLatex) { mutableStateOf(initialLatex) }
    var subject by remember(initialSubject) { mutableStateOf(initialSubject) }
    var chapter by remember(initialChapter) { mutableStateOf(initialChapter) }
    var onRevisionSheet by remember(initialOnRevisionSheet) { mutableStateOf(initialOnRevisionSheet) }
    val preview = remember(latex) { ExtraBlock.formatDisplayLatex(latex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(if (isEditing) R.string.block_formula else R.string.block_add_formula),
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = latex,
                    onValueChange = { latex = it },
                    label = { Text(stringResource(R.string.block_latex_label)) },
                    placeholder = { Text("v² = u² + 2as") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surface1)
                        .border(1.dp, palette.primary.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.block_preview_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                    Text(
                        text = preview.ifBlank { "—" },
                        style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                        color = palette.textPrimary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text(stringResource(R.string.block_subject_label)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = chapter,
                        onValueChange = { chapter = it },
                        label = { Text(stringResource(R.string.block_chapter_label)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .hapticClickable { onRevisionSheet = !onRevisionSheet },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Checkbox(
                        checked = onRevisionSheet,
                        onCheckedChange = { onRevisionSheet = it }
                    )
                    Text(
                        text = stringResource(R.string.cheat_sheet_add_toggle),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (latex.isNotBlank()) {
                        onSave(
                            latex.trim(),
                            subject.trim().ifBlank { null },
                            chapter.trim().ifBlank { null },
                            onRevisionSheet
                        )
                    }
                },
                enabled = latex.isNotBlank()
            ) {
                Text(stringResource(R.string.block_save))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (isEditing && onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.block_delete_formula), color = MaterialTheme.colorScheme.error)
                    }
                }
                OutlinedButton(onClick = onDismiss) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        }
    )
}

data class BlockScreenRect(
    val xPx: Float,
    val yPx: Float,
    val widthPx: Float,
    val heightPx: Float
)

/**
 * v3.4.1.3 G1: Maps normalized block coordinates `[0..1]` into viewport pixels using the exact
 * same transform order as [InkRenderer] (`translate(panOffset)` then `scale(zoom, pivot = center)`).
 */
fun computeBlockScreenRect(
    nx: Float,
    ny: Float,
    nw: Float,
    nh: Float,
    viewportW: Float,
    viewportH: Float,
    zoomScale: Float,
    panOffsetX: Float,
    panOffsetY: Float
): BlockScreenRect {
    val z = zoomScale.coerceAtLeast(0.1f)
    val cx = viewportW * 0.5f
    val cy = viewportH * 0.5f
    val xPx = (nx * viewportW - cx) * z + cx + panOffsetX
    val yPx = (ny * viewportH - cy) * z + cy + panOffsetY
    val widthPx = nw * viewportW * z
    val heightPx = nh * viewportH * z
    return BlockScreenRect(xPx = xPx, yPx = yPx, widthPx = widthPx, heightPx = heightPx)
}

/**
 * v3.5.12 G2: Result of fitting formula display text inside a [ExtraBlock.FormulaBlock].
 */
data class FormulaFitResult(
    val fontScale: Float,
    val fontSizeSp: Float,
    val lineHeightSp: Float,
    val estimatedLineCount: Int,
    val minRequiredHeightDp: Float,
    val effectiveHeightDp: Float
)

/**
 * v3.5.12 G2: Computes wrapped line count, font auto-scale (floor 0.75× base), and dynamic
 * minimum height so short landscape sheets never clip wrapped formula lines.
 */
object FormulaBlockLayoutLogic {
    const val MIN_FONT_SCALE = 0.75f
    const val BASE_FONT_SIZE_SP = 14f
    const val BASE_LINE_HEIGHT_SP = 20f
    const val VERTICAL_PADDING_DP = 24f // 12.dp top + 12.dp bottom
    const val HORIZONTAL_OVERHEAD_DP = 40f // 12.dp start + 12.dp end + 16.dp end badge clearance
    const val MIN_BLOCK_HEIGHT_DP = 44f
    const val MONO_CHAR_WIDTH_RATIO = 0.62f

    fun estimateWrappedLineCount(
        text: String,
        availableWidthDp: Float,
        fontSizeSp: Float
    ): Int {
        if (text.isBlank()) return 1
        val safeWidth = availableWidthDp.coerceAtLeast(16f)
        val charWidthDp = (fontSizeSp * MONO_CHAR_WIDTH_RATIO).coerceAtLeast(4f)
        val maxCharsPerLine = (safeWidth / charWidthDp).toInt().coerceAtLeast(1)
        var lines = 0
        for (rawLine in text.split('\n')) {
            val trimmed = rawLine.trimEnd()
            if (trimmed.isEmpty()) {
                lines += 1
                continue
            }
            val words = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) {
                lines += 1
                continue
            }
            var currentLen = 0
            lines += 1
            for (word in words) {
                when {
                    currentLen == 0 -> {
                        if (word.length > maxCharsPerLine) {
                            lines += (word.length - 1) / maxCharsPerLine
                            currentLen = ((word.length - 1) % maxCharsPerLine) + 1
                        } else {
                            currentLen = word.length
                        }
                    }
                    currentLen + 1 + word.length <= maxCharsPerLine -> {
                        currentLen += 1 + word.length
                    }
                    else -> {
                        lines += 1
                        if (word.length > maxCharsPerLine) {
                            lines += (word.length - 1) / maxCharsPerLine
                            currentLen = ((word.length - 1) % maxCharsPerLine) + 1
                        } else {
                            currentLen = word.length
                        }
                    }
                }
            }
        }
        return lines.coerceAtLeast(1)
    }

    fun computeFit(
        text: String,
        blockWidthDp: Float,
        blockHeightDp: Float,
        baseFontSizeSp: Float = BASE_FONT_SIZE_SP,
        baseLineHeightSp: Float = BASE_LINE_HEIGHT_SP,
        verticalPaddingDp: Float = VERTICAL_PADDING_DP,
        horizontalOverheadDp: Float = HORIZONTAL_OVERHEAD_DP,
        minFontScale: Float = MIN_FONT_SCALE,
        minBlockHeightDp: Float = MIN_BLOCK_HEIGHT_DP,
        maxHeightDp: Float? = null,
        measuredLineCountAtScale: ((Float) -> Int)? = null
    ): FormulaFitResult {
        val safeBlockH = blockHeightDp.coerceAtLeast(minBlockHeightDp)
        val innerWidth = (blockWidthDp - horizontalOverheadDp).coerceAtLeast(16f)
        val innerHeight = (safeBlockH - verticalPaddingDp).coerceAtLeast(1f)
        val heightCeiling = maxHeightDp?.coerceAtLeast(minBlockHeightDp)

        fun clampToPage(heightDp: Float): Float =
            if (heightCeiling != null) heightDp.coerceAtMost(heightCeiling) else heightDp

        fun lineCountFor(scale: Float): Int =
            measuredLineCountAtScale?.invoke(scale)?.coerceAtLeast(1)
                ?: estimateWrappedLineCount(text, innerWidth, baseFontSizeSp * scale)

        val baseLines = lineCountFor(1f)
        if (baseLines * baseLineHeightSp <= innerHeight) {
            val required = (baseLines * baseLineHeightSp) + verticalPaddingDp
            return FormulaFitResult(
                fontScale = 1f,
                fontSizeSp = baseFontSizeSp,
                lineHeightSp = baseLineHeightSp,
                estimatedLineCount = baseLines,
                minRequiredHeightDp = required.coerceAtLeast(minBlockHeightDp),
                effectiveHeightDp = clampToPage(max(safeBlockH, required))
            )
        }

        var chosenScale = minFontScale
        var foundFit = false
        var step = 95
        val floorStep = (minFontScale * 100f).roundToInt()
        while (step >= floorStep) {
            val candidate = step / 100f
            val lines = lineCountFor(candidate)
            if (lines * (baseLineHeightSp * candidate) <= innerHeight) {
                chosenScale = candidate
                foundFit = true
                break
            }
            step -= 5
        }

        val finalScale = if (foundFit) chosenScale else minFontScale
        val finalLines = lineCountFor(finalScale)
        val finalFontSp = baseFontSizeSp * finalScale
        val finalLineHeightSp = baseLineHeightSp * finalScale
        val minReqH = (finalLines * finalLineHeightSp) + verticalPaddingDp
        val effH = clampToPage(max(safeBlockH, minReqH).coerceAtLeast(minBlockHeightDp))

        return FormulaFitResult(
            fontScale = finalScale,
            fontSizeSp = finalFontSp,
            lineHeightSp = finalLineHeightSp,
            estimatedLineCount = finalLines,
            minRequiredHeightDp = minReqH.coerceAtLeast(minBlockHeightDp),
            effectiveHeightDp = effH
        )
    }
}

/**
 * v3.4.1.2 G2-G5 / v3.4.1.3 G1: Renders typed [ExtraBlock] overlays ABOVE the ink canvas using
 * normalized coordinates transformed by the active ink canvas zoom/pan matrix.
 */
/**
 * v3.4.1.4 G1: Actions exposed by the long-press popup menu on a masked [ExtraBlock.TextBlock].
 */
object MaskMenuLogic {
    enum class Action { UNMASK, EDIT, OPEN_CARD }

    fun availableActions(masks: List<ExtraBlock.MaskRange>): List<Action> =
        if (masks.isEmpty()) emptyList()
        else listOf(Action.UNMASK, Action.EDIT, Action.OPEN_CARD)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExtraBlocksOverlay(
    blocks: List<ExtraBlock>,
    selectedBlockId: String?,
    onSelectBlock: (String?) -> Unit,
    onUpdateBlock: (ExtraBlock, Boolean) -> Unit,
    onDeleteBlock: (String) -> Unit,
    onEditFormula: (ExtraBlock.FormulaBlock) -> Unit,
    onOpenCrossLink: (ExtraBlock) -> Unit = {},
    onCreateClozeCard: (ExtraBlock.TextBlock, ExtraBlock.MaskRange) -> Unit = { _, _ -> },
    onOpenClozeCard: (ExtraBlock.TextBlock, ExtraBlock.MaskRange) -> Unit = { _, _ -> },
    onHighlightSourceStrokes: (List<java.util.UUID>) -> Unit = {},
    zoomScale: Float = 1f,
    panOffsetX: Float = 0f,
    panOffsetY: Float = 0f,
    blockAuraStates: Map<String, app.omkar.lockedin.nativeui.ui.notebook.BlockAuraState> = emptyMap(),
    modifier: Modifier = Modifier
) {
    if (blocks.isEmpty()) return
    val palette = LocalLockedInPalette.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val textColorPresets = remember(palette.primary, palette.secondary, palette.textPrimary) {
        listOf(
            palette.textPrimary,
            palette.primary,
            palette.secondary,
            Color(0xFFEF4444),
            Color(0xFF10B981),
            Color(0xFFF59E0B),
            Color(0xFF3B82F6),
            Color(0xFFA855F7)
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        blocks.forEach { block ->
            val isSelected = selectedBlockId == block.id
            var dragX by remember(block.id, block.x) { mutableFloatStateOf(block.x) }
            var dragY by remember(block.id, block.y) { mutableFloatStateOf(block.y) }
            var dragW by remember(block.id, block.width) { mutableFloatStateOf(block.width) }
            var dragH by remember(block.id, block.height) { mutableFloatStateOf(block.height) }

            val safeZoom = zoomScale.coerceAtLeast(0.1f)
            val rect = computeBlockScreenRect(
                nx = dragX,
                ny = dragY,
                nw = dragW,
                nh = dragH,
                viewportW = containerW,
                viewportH = containerH,
                zoomScale = safeZoom,
                panOffsetX = panOffsetX,
                panOffsetY = panOffsetY
            )
            val widthDp = with(density) { rect.widthPx.coerceAtLeast(72f).toDp() }
            val rawHeightDp = with(density) { rect.heightPx.coerceAtLeast(44f).toDp() }
            val formulaTextStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
            val formulaFit = if (block is ExtraBlock.FormulaBlock) {
                val formulaText = block.displayLatex.ifBlank { block.latex }
                val baseFontSp = if (formulaTextStyle.fontSize.value > 0f && !formulaTextStyle.fontSize.value.isNaN()) {
                    formulaTextStyle.fontSize.value
                } else {
                    FormulaBlockLayoutLogic.BASE_FONT_SIZE_SP
                }
                val baseLineHSp = if (formulaTextStyle.lineHeight.value > 0f && !formulaTextStyle.lineHeight.value.isNaN()) {
                    formulaTextStyle.lineHeight.value
                } else {
                    FormulaBlockLayoutLogic.BASE_LINE_HEIGHT_SP
                }
                val innerWidthPx = with(density) {
                    (widthDp.value - FormulaBlockLayoutLogic.HORIZONTAL_OVERHEAD_DP).coerceAtLeast(16f).dp.roundToPx()
                }
                val maxPageHeightDp = with(density) {
                    ((1f - dragY).coerceAtLeast(0f) * containerH * safeZoom).toDp().value
                }
                remember(formulaText, widthDp.value, rawHeightDp.value, baseFontSp, baseLineHSp, innerWidthPx, maxPageHeightDp) {
                    FormulaBlockLayoutLogic.computeFit(
                        text = formulaText,
                        blockWidthDp = widthDp.value,
                        blockHeightDp = rawHeightDp.value,
                        baseFontSizeSp = baseFontSp,
                        baseLineHeightSp = baseLineHSp,
                        maxHeightDp = maxPageHeightDp,
                        measuredLineCountAtScale = { scale ->
                            textMeasurer.measure(
                                text = formulaText,
                                style = formulaTextStyle.copy(
                                    fontSize = (baseFontSp * scale).sp,
                                    lineHeight = (baseLineHSp * scale).sp
                                ),
                                constraints = Constraints(maxWidth = innerWidthPx),
                                softWrap = true
                            ).lineCount
                        }
                    )
                }
            } else null
            val heightDp = if (formulaFit != null) {
                formulaFit.effectiveHeightDp.dp
            } else {
                rawHeightDp
            }
            val offsetX = rect.xPx.roundToInt()
            val offsetY = rect.yPx.roundToInt()

            val updatedCoords: (Float, Float, Float, Float) -> ExtraBlock = { nx, ny, nw, nh ->
                when (block) {
                    is ExtraBlock.TextBlock -> block.copy(x = nx, y = ny, width = nw, height = nh)
                    is ExtraBlock.ImageBlock -> block.copy(x = nx, y = ny, width = nw, height = nh)
                    is ExtraBlock.FormulaBlock -> block.copy(x = nx, y = ny, width = nw, height = nh)
                    is ExtraBlock.CheckpointBlock -> block.copy(x = nx, y = ny, width = nw, height = nh)
                    is ExtraBlock.PyqBlock -> block.copy(x = nx, y = ny, width = nw, height = nh)
                    is ExtraBlock.ErrorTagBlock -> block.copy(x = nx, y = ny, width = nw, height = nh)
                    is ExtraBlock.RetroBlock -> block.copy(x = nx, y = ny, width = nw, height = nh)
                }
            }

            Box(
                modifier = Modifier
                    .offset { IntOffset(offsetX, offsetY) }
                    .width(widthDp)
                    .height(heightDp)
                    .pointerInput(block.id, safeZoom) {
                        detectDragGesturesAfterLongPress(
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragX = (dragX + dragAmount.x / (containerW * safeZoom)).coerceIn(0f, (1f - dragW).coerceAtLeast(0f))
                                dragY = (dragY + dragAmount.y / (containerH * safeZoom)).coerceIn(0f, (1f - dragH).coerceAtLeast(0f))
                            },
                            onDragEnd = {
                                onUpdateBlock(updatedCoords(dragX, dragY, dragW, dragH), true)
                            }
                        )
                    }
            ) {
                when (block) {
                    is ExtraBlock.TextBlock -> {
                        var draftValue by remember(block.id, block.content) {
                            mutableStateOf(TextFieldValue(block.content))
                        }
                        var draftMasks by remember(block.id, block.masks) { mutableStateOf(block.masks) }
                        var draftSize by remember(block.id, block.fontSizeSp) { mutableFloatStateOf(block.fontSizeSp) }
                        var draftColor by remember(block.id, block.colorHex) { mutableStateOf(block.colorHex) }
                        var maskRevealed by remember(block.id) { mutableStateOf(false) }
                        var showMaskMenu by remember(block.id) { mutableStateOf(false) }
                        LaunchedEffect(maskRevealed) {
                            if (maskRevealed) {
                                delay(3000L)
                                maskRevealed = false
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSelected) palette.surface.copy(alpha = 0.92f)
                                    else palette.surface.copy(alpha = 0.25f)
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 0.dp,
                                    color = if (isSelected) palette.primary else Color.Transparent,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .combinedClickable(
                                    onClick = {
                                        if (!isSelected && block.masks.isNotEmpty() && !maskRevealed) {
                                            maskRevealed = true
                                        } else {
                                            onSelectBlock(block.id)
                                        }
                                    },
                                    onLongClick = {
                                        if (!isSelected) {
                                            showMaskMenu = true
                                        }
                                    }
                                )
                                .padding(8.dp)
                        ) {
                            DropdownMenu(
                                expanded = showMaskMenu,
                                onDismissRequest = { showMaskMenu = false }
                            ) {
                                if (block.strokeIds.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("Show linked ink (${block.strokeIds.size})") },
                                        onClick = {
                                            showMaskMenu = false
                                            onHighlightSourceStrokes(block.strokeIds)
                                        }
                                    )
                                }
                                if (block.masks.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.block_unmask_action)) },
                                        onClick = {
                                            showMaskMenu = false
                                            onUpdateBlock(block.copy(masks = emptyList()), true)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.block_mask_open_card)) },
                                        onClick = {
                                            showMaskMenu = false
                                            val firstMask = block.masks.firstOrNull()
                                            if (firstMask != null) {
                                                onOpenClozeCard(block, firstMask)
                                            }
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.block_edit_text)) },
                                    onClick = {
                                        showMaskMenu = false
                                        onSelectBlock(block.id)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.block_delete), color = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        showMaskMenu = false
                                        onDeleteBlock(block.id)
                                    }
                                )
                            }
                            if (isSelected) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (block.strokeIds.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(palette.primaryDim.copy(alpha = 0.65f))
                                                .border(1.dp, palette.primaryBright.copy(alpha = 0.6f), RoundedCornerShape(50))
                                                .hapticClickable { onHighlightSourceStrokes(block.strokeIds) }
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = "Ink • ${block.strokeIds.size}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.primaryBright,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    BasicTextField(
                                        value = draftValue,
                                        onValueChange = { draftValue = it },
                                        textStyle = TextStyle(
                                            color = Color(draftColor),
                                            fontSize = draftSize.sp,
                                            textDecoration = textBlockDecoration(block.isUnderlined, block.isStruckThrough)
                                        ),
                                        cursorBrush = SolidColor(palette.primary),
                                        modifier = Modifier.fillMaxWidth().weight(1f, fill = false)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${draftSize.roundToInt()}sp",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary
                                        )
                                        val sel = draftValue.selection
                                        if (!sel.collapsed && sel.max <= draftValue.text.length) {
                                            TextButton(
                                                onClick = {
                                                    val nextMasks = ClozeMaskLogic.addMaskRange(
                                                        draftMasks, sel.min, sel.max, draftValue.text.length
                                                    )
                                                    val addedMask = ExtraBlock.MaskRange(sel.min, sel.max)
                                                    draftMasks = nextMasks
                                                    val updatedBlock = block.copy(
                                                        content = draftValue.text,
                                                        fontSizeSp = draftSize,
                                                        colorHex = draftColor,
                                                        masks = nextMasks
                                                    )
                                                    onUpdateBlock(updatedBlock, true)
                                                    onCreateClozeCard(updatedBlock, addedMask)
                                                }
                                            ) {
                                                Text(stringResource(R.string.block_mask_action), style = MaterialTheme.typography.labelSmall)
                                            }
                                        } else if (draftMasks.isNotEmpty()) {
                                            TextButton(onClick = { draftMasks = emptyList() }) {
                                                Text(stringResource(R.string.block_unmask_action), style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        TextButton(
                                            onClick = {
                                                onUpdateBlock(
                                                    block.copy(
                                                        content = draftValue.text,
                                                        fontSizeSp = draftSize,
                                                        colorHex = draftColor,
                                                        masks = draftMasks
                                                    ),
                                                    true
                                                )
                                                onSelectBlock(null)
                                            }
                                        ) {
                                            Text(stringResource(R.string.block_save), style = MaterialTheme.typography.labelSmall)
                                        }
                                        IconButton(
                                            onClick = { onDeleteBlock(block.id) },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = stringResource(R.string.block_delete),
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Slider(
                                        value = draftSize,
                                        onValueChange = { draftSize = it },
                                        valueRange = 12f..32f,
                                        modifier = Modifier.height(18.dp)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            textColorPresets.forEach { preset ->
                                                val argb = (preset.value shr 32).toLong()
                                                Box(
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clip(CircleShape)
                                                        .background(preset)
                                                        .border(
                                                            if (draftColor == argb) 2.dp else 1.dp,
                                                            if (draftColor == argb) palette.textPrimary else palette.border,
                                                            CircleShape
                                                        )
                                                        .hapticClickable { draftColor = argb }
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.hapticClickable {
                                                onUpdateBlock(
                                                    block.copy(
                                                        content = draftValue.text,
                                                        fontSizeSp = draftSize,
                                                        colorHex = draftColor,
                                                        masks = draftMasks,
                                                        isOnRevisionSheet = !block.isOnRevisionSheet
                                                    ),
                                                    true
                                                )
                                            },
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Star,
                                                contentDescription = stringResource(R.string.cheat_sheet_add_toggle),
                                                tint = if (block.isOnRevisionSheet) palette.secondary else palette.textSecondary.copy(alpha = 0.5f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.cheat_sheet_star_short),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (block.isOnRevisionSheet) palette.secondary else palette.textSecondary
                                            )
                                        }
                                    }
                                }
                            } else {
                                if (block.strokeIds.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .clip(RoundedCornerShape(50))
                                            .background(palette.primaryDim.copy(alpha = 0.8f))
                                            .border(1.dp, palette.primaryBright.copy(alpha = 0.65f), RoundedCornerShape(50))
                                            .hapticClickable { onHighlightSourceStrokes(block.strokeIds) }
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Ink",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.primaryBright,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (block.isOnRevisionSheet) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = stringResource(R.string.cheat_sheet_starred_cd),
                                        tint = palette.secondary,
                                        modifier = Modifier.align(Alignment.TopEnd).size(14.dp)
                                    )
                                }
                                val displayText = when {
                                    block.content.isBlank() -> stringResource(R.string.block_edit_text)
                                    block.masks.isNotEmpty() && !maskRevealed ->
                                        ClozeMaskLogic.formatMaskedDisplay(block.content, block.masks)
                                    else -> block.content
                                }
                                val decoration = textBlockDecoration(block.isUnderlined, block.isStruckThrough)
                                Text(
                                    text = displayText,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = block.fontSizeSp.sp,
                                        color = Color(block.colorHex),
                                        textDecoration = decoration
                                    ),
                                    modifier = if (block.strokeIds.isNotEmpty()) Modifier.padding(top = 14.dp) else Modifier
                                )
                            }
                        }
                    }

                    is ExtraBlock.ImageBlock -> {
                        var lockAspect by remember(block.id) { mutableStateOf(true) }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(8.dp))
                                .border(
                                    1.dp,
                                    if (isSelected) palette.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                                    RoundedCornerShape(8.dp)
                                )
                                .hapticClickable { onSelectBlock(if (isSelected) null else block.id) }
                        ) {
                            AsyncImage(
                                model = File(block.uri),
                                contentDescription = stringResource(R.string.block_image),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (block.isOnRevisionSheet && !isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = stringResource(R.string.cheat_sheet_starred_cd),
                                    tint = palette.secondary,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(16.dp)
                                )
                            }
                            if (isSelected) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(palette.surface.copy(alpha = 0.88f)),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            onUpdateBlock(block.copy(isOnRevisionSheet = !block.isOnRevisionSheet), true)
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Star,
                                            contentDescription = stringResource(R.string.cheat_sheet_add_toggle),
                                            tint = if (block.isOnRevisionSheet) palette.secondary else palette.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { lockAspect = !lockAspect },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            if (lockAspect) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                            contentDescription = stringResource(R.string.block_lock_aspect),
                                            tint = palette.textPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteBlock(block.id) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = stringResource(R.string.block_delete_image),
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                // Bottom-right resize handle (aspect-locked by default)
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(palette.primary)
                                        .pointerInput(block.id, lockAspect, safeZoom) {
                                            detectDragGestures(
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    val nextW = (dragW + dragAmount.x / (containerW * safeZoom)).coerceIn(0.12f, 1f - dragX)
                                                    val nextH = if (lockAspect) {
                                                        ((nextW * containerW) / block.aspectRatio.coerceAtLeast(0.1f) / containerH)
                                                            .coerceIn(0.08f, 1f - dragY)
                                                    } else {
                                                        (dragH + dragAmount.y / (containerH * safeZoom)).coerceIn(0.08f, 1f - dragY)
                                                    }
                                                    dragW = nextW
                                                    dragH = nextH
                                                },
                                                onDragEnd = {
                                                    onUpdateBlock(updatedCoords(dragX, dragY, dragW, dragH), true)
                                                }
                                            )
                                        }
                                )
                            }
                        }
                    }

                    is ExtraBlock.FormulaBlock -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(1.dp, palette.primary, RoundedCornerShape(8.dp))
                                .hapticClickable {
                                    onSelectBlock(block.id)
                                    onEditFormula(block)
                                }
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.align(Alignment.TopEnd),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (block.isOnRevisionSheet) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = stringResource(R.string.cheat_sheet_starred_cd),
                                        tint = palette.secondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = "Σ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = block.displayLatex.ifBlank { block.latex },
                                style = formulaTextStyle.copy(
                                    fontSize = (formulaFit?.fontSizeSp ?: FormulaBlockLayoutLogic.BASE_FONT_SIZE_SP).sp,
                                    lineHeight = (formulaFit?.lineHeightSp ?: FormulaBlockLayoutLogic.BASE_LINE_HEIGHT_SP).sp
                                ),
                                color = palette.textPrimary,
                                modifier = Modifier.align(Alignment.CenterStart).padding(end = 16.dp)
                            )
                        }
                    }

                    is ExtraBlock.CheckpointBlock,
                    is ExtraBlock.PyqBlock,
                    is ExtraBlock.ErrorTagBlock,
                    is ExtraBlock.RetroBlock -> {
                        val icon = when (block) {
                            is ExtraBlock.CheckpointBlock -> Icons.Rounded.Bookmark
                            is ExtraBlock.PyqBlock -> Icons.Rounded.Quiz
                            is ExtraBlock.ErrorTagBlock -> Icons.Rounded.Warning
                            is ExtraBlock.RetroBlock -> Icons.Rounded.History
                            else -> Icons.Rounded.Bookmark
                        }
                        val label = when (block) {
                            is ExtraBlock.CheckpointBlock -> block.label
                            is ExtraBlock.PyqBlock -> block.label
                            is ExtraBlock.ErrorTagBlock -> block.label
                            is ExtraBlock.RetroBlock -> block.label
                            else -> ""
                        }
                        val auraState = blockAuraStates[block.id]
                            ?: app.omkar.lockedin.nativeui.ui.notebook.BlockAuraState.NONE
                        app.omkar.lockedin.nativeui.ui.notebook.BlockAuraFrame(
                            auraState = auraState,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .then(
                                        if (auraState == app.omkar.lockedin.nativeui.ui.notebook.BlockAuraState.NONE) {
                                            Modifier.border(1.dp, palette.primary, RoundedCornerShape(8.dp))
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .hapticClickable {
                                        onSelectBlock(block.id)
                                        onOpenCrossLink(block)
                                    }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = palette.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onDeleteBlock(block.id) },
                                    modifier = Modifier.size(20.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.block_delete),
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Corner resize handle for selected text/formula blocks
                if (isSelected && block !is ExtraBlock.ImageBlock) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(palette.primary)
                            .pointerInput(block.id, safeZoom) {
                                detectDragGestures(
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragW = (dragW + dragAmount.x / (containerW * safeZoom)).coerceIn(0.16f, 1f - dragX)
                                        dragH = (dragH + dragAmount.y / (containerH * safeZoom)).coerceIn(0.08f, 1f - dragY)
                                    },
                                    onDragEnd = {
                                        onUpdateBlock(updatedCoords(dragX, dragY, dragW, dragH), true)
                                    }
                                )
                            }
                    )
                }
            }
        }
    }
}
