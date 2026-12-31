package app.omkar.lockedin.nativeui.ui.notebook

import androidx.annotation.Keep
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

/**
 * v3.6.3 G2: Offline Note Cover templates (zero AI dependency, zero minimum character limit).
 * Works cleanly even for blank/untitled notes using title + first ~100 chars of content.
 */
@Keep
enum class CoverTemplate(val id: String, val label: String) {
    AUTO("AUTO", "Auto"),
    BLANK("BLANK", "Blank"),
    RULED("RULED", "Ruled"),
    GRADIENT("GRADIENT", "Gradient"),
    IMAGE("IMAGE", "Image");

    companion object {
        fun fromId(id: String?): CoverTemplate =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: AUTO
    }
}

@Keep
data class NoteCoverSpec(
    val template: CoverTemplate,
    val title: String,
    val previewText: String,
    val accentArgb: Long,
    val imageUri: String = "",
    val isLocked: Boolean = false
)

@Keep
data class LockedArtifactStatus(
    val isLocked: Boolean,
    val thumbnailProtected: Boolean,
    val transcriptProtected: Boolean,
    val audioMetadataProtected: Boolean,
    val badgeLabel: String
)

@Keep
object LockedNoteArtifactPolicy {
    const val LOCKED_TITLE = "Locked note"
    const val ENCRYPTED_BADGE = "Encrypted"
    const val ENCRYPTED_AUDIO_LABEL = "Audio encrypted — unlock note to access"

    /** Never generate or cache plaintext thumbnail bitmaps for locked notes. */
    fun shouldGenerateThumbnail(deck: NoteDeck): Boolean = !deck.isLocked

    /** Masks plaintext note titles on library and shelf cards when locked. */
    fun displayTitle(deck: NoteDeck): String =
        if (deck.isLocked) LOCKED_TITLE else deck.title.ifBlank { "Untitled Note" }

    /** Explicit artifact protection status used by library/editor UI & tests. */
    fun artifactStatus(deck: NoteDeck): LockedArtifactStatus = LockedArtifactStatus(
        isLocked = deck.isLocked,
        thumbnailProtected = deck.isLocked,
        transcriptProtected = deck.isLocked,
        audioMetadataProtected = deck.isLocked,
        badgeLabel = if (deck.isLocked) ENCRYPTED_BADGE else ""
    )
}

@Keep
object NoteCoverEngine {
    const val PREVIEW_MAX_CHARS = 100

    /**
     * Builds an offline cover spec from [deck] title + first ~100 chars of content.
     * Locked notes suppress preview text so secrets never leak onto library thumbnails.
     */
    fun buildCoverSpec(deck: NoteDeck): NoteCoverSpec {
        val rawTemplate = CoverTemplate.fromId(deck.coverTemplate)
        if (deck.isLocked) {
            return NoteCoverSpec(
                template = rawTemplate,
                title = "Locked note",
                previewText = "",
                accentArgb = deck.coverAccentArgb,
                imageUri = "",
                isLocked = true
            )
        }
        val firstPage = deck.activePage
        val blockText = firstPage.extraBlocks
            .filterIsInstance<ExtraBlock.TextBlock>()
            .joinToString(" ") { it.content.trim() }
        val strokeText = firstPage.strokes
            .filter { it.shape == "text" && it.text.isNotBlank() }
            .joinToString(" ") { it.text.trim() }
        val candidate = listOf(blockText, firstPage.recognizedText.trim(), strokeText)
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(PREVIEW_MAX_CHARS)

        val resolvedTemplate = if (rawTemplate == CoverTemplate.AUTO) {
            when {
                deck.coverImageUri.isNotBlank() -> CoverTemplate.IMAGE
                candidate.isNotEmpty() -> CoverTemplate.RULED
                else -> CoverTemplate.GRADIENT
            }
        } else {
            rawTemplate
        }
        return NoteCoverSpec(
            template = resolvedTemplate,
            title = deck.title.ifBlank { "Untitled Note" },
            previewText = candidate,
            accentArgb = deck.coverAccentArgb,
            imageUri = deck.coverImageUri,
            isLocked = false
        )
    }
}

/**
 * GPU-isolated offline Note Cover thumbnail rendered strictly via
 * Modifier.drawWithCache, Modifier.graphicsLayer, and Modifier.offset.
 */
@Composable
fun NoteCoverCard(
    spec: NoteCoverSpec,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val accent = Color(spec.accentArgb)
    val surfaceColor = palette.surface2
    val borderColor = palette.border

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
            .offset { IntOffset.Zero }
            .graphicsLayer { clip = true }
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .border(1.dp, borderColor, RoundedCornerShape(Dimens.radiusSm))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .drawWithCache {
                val gradientBrush = Brush.linearGradient(
                    colors = listOf(accent.copy(alpha = 0.42f), surfaceColor)
                )
                val lineColor = borderColor.copy(alpha = 0.65f)
                onDrawBehind {
                    when (spec.template) {
                        CoverTemplate.BLANK -> {
                            drawRect(color = surfaceColor)
                        }
                        CoverTemplate.RULED -> {
                            drawRect(color = surfaceColor)
                            var y = 22f
                            while (y < size.height) {
                                drawLine(
                                    color = lineColor,
                                    start = Offset(10f, y),
                                    end = Offset(size.width - 10f, y),
                                    strokeWidth = 1f
                                )
                                y += 16f
                            }
                        }
                        CoverTemplate.GRADIENT, CoverTemplate.AUTO, CoverTemplate.IMAGE -> {
                            drawRect(brush = gradientBrush)
                        }
                    }
                }
            }
            .padding(10.dp)
            .semantics { contentDescription = "Note Cover ${spec.template.label}" }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = spec.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!spec.isLocked && spec.previewText.isNotBlank()) {
                Text(
                    text = spec.previewText,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (spec.isLocked) {
                Text(
                    text = "Protected • Encrypted",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }
        }
    }
}

@Composable
fun NoteCoverPickerRow(
    selected: CoverTemplate,
    onSelect: (CoverTemplate) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CoverTemplate.entries.forEach { tpl ->
            FilterChip(
                selected = selected == tpl,
                onClick = { onSelect(tpl) },
                label = { Text(tpl.label) }
            )
        }
    }
}
